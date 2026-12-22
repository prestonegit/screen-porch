package app.screenporch.tv

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import app.screenporch.tv.data.AppRepo
import app.screenporch.tv.data.Diag
import app.screenporch.tv.data.Family
import app.screenporch.tv.data.ScreenTime
import app.screenporch.tv.data.SessionStore
import app.screenporch.tv.data.SettingsTrip
import app.screenporch.tv.data.isDefaultHome
import app.screenporch.tv.data.Verdict
import app.screenporch.tv.data.headsUpMark
import app.screenporch.tv.data.isForegroundChange
import app.screenporch.tv.data.locksOnWake
import app.screenporch.tv.data.verdict
import androidx.core.content.ContextCompat

/**
 * Keeps the house rules. It only listens for "which app's window is showing"; it can't read
 * anything on screen.
 *
 * - Google TV won't hand the Home button to another launcher, so when the stock home screen comes
 *   up it opens Screen Porch instead (the same trick Projectivy uses).
 * - When someone opens an app their profile doesn't include, or their session runs out, it brings
 *   Screen Porch back.
 *
 * - When the box goes to sleep, whoever was watching is done. When it wakes, Screen Porch asks
 *   who's watching before the app that was playing comes back.
 *
 * It never acts while the box is asleep and never touches power: Android and the TV decide what
 * "off" sends over HDMI, and Screen Porch keeps out of that.
 */
class HomeGuard : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var current: String? = null
    private var currentClass: String? = null
    private var launchable: Set<String> = emptySet()
    private var launchableAt = 0L

    private val tick = object : Runnable {
        override fun run() {
            check()
            headsUp()
            handler.postDelayed(this, 10_000)
        }
    }

    /** While setup's trip to Android Settings lasts: a switch flipped there fires no window change, so look every second. */
    private val tripWatch = object : Runnable {
        override fun run() {
            if (SettingsTrip.current() == null || backFromSettings()) return
            handler.postDelayed(this, 1_000)
        }
    }

    private var badge: HeadsUp? = null
    /** Which session end we've already warned about, and at which mark (5 or 1 minutes). */
    private var warnedFor = 0L
    private var warnedAt = Int.MAX_VALUE

    /** Debug builds only: `adb shell am broadcast -a app.screenporch.tv.DEBUG_ENDIN --ei s 30` for demo videos. */
    private val debugEndIn = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: android.content.Context, i: Intent) {
            app.screenporch.tv.data.SessionStore.get(c).endIn(i.getIntExtra("s", 60) * 1000L)
            handler.removeCallbacks(tick); handler.post(tick)
        }
    }

    /**
     * Lives here rather than in the main screen, which Android may have closed by the time the box
     * sleeps. Both only fire when the screen really goes off or on, not for the screensaver.
     */
    private val power = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> slept()
                Intent.ACTION_SCREEN_ON -> woke()
            }
        }
    }

    override fun onServiceConnected() {
        Diag.init(this)
        running = true
        self = java.lang.ref.WeakReference(this)
        Diag.event("guard.connected")
        badge = HeadsUp(this)
        handler.post(tick)
        ContextCompat.registerReceiver(
            this, power,
            IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON) },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (BuildConfig.DEBUG) androidx.core.content.ContextCompat.registerReceiver(
            this, debugEndIn, android.content.IntentFilter("app.screenporch.tv.DEBUG_ENDIN"), androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
        )
        // Switched on from setup: back to setup, no Home button needed. Reconnected mid-trip: keep watching.
        if (!backFromSettings() && SettingsTrip.current() != null) handler.postDelayed(tripWatch, 1_000)
    }

    /** Setup sent someone to Android Settings and the thing it was for is now on: bring them back. */
    private fun backFromSettings(): Boolean {
        if (!SettingsTrip.arrived({ tripDone(it) })) return false
        Diag.event("guard.trip.back")
        bring(null)
        return true
    }

    private fun tripDone(t: SettingsTrip.For) = when (t) {
        SettingsTrip.For.ACCESSIBILITY -> true // we're running
        SettingsTrip.For.USAGE -> ScreenTime(this).allowed()
        SettingsTrip.For.HOME -> isDefaultHome(this)
    }

    override fun onDestroy() {
        running = false
        self = null
        runCatching { unregisterReceiver(power) }
        if (BuildConfig.DEBUG) runCatching { unregisterReceiver(debugEndIn) }
        handler.removeCallbacksAndMessages(null)
        badge?.hide()
        super.onDestroy()
    }

    /** Off: the session ends, and so does a caretaker's Settings pass. Nothing is opened. */
    private fun slept() {
        badge?.hide()
        SettingsPass.end()
        if (!Family.get(this).setupDone) return
        SessionStore.get(this).end()
        Diag.event("guard.slept")
    }

    /** On: ask who's watching right away, over Google's wake screen, so the old app never shows. */
    private fun woke() {
        if (!awake()) return
        val family = Family.get(this)
        if (!locksOnWake(family.setupDone, family.people.any { it.restricted })) return
        Diag.event("guard.woke")
        bring(REASON_WAKE)
    }

    /** A quiet "5 minutes left", then "1 minute left", over whatever's playing. */
    private fun headsUp() {
        val pkg = current ?: return
        if (pkg == packageName || !awake()) return
        val family = Family.get(this)
        if (!family.setupDone) return
        val session = SessionStore.get(this)
        val person = family.person(session.active) ?: return
        val ends = session.endsAt
        if (!person.restricted || ends <= 0) return
        if (ends != warnedFor) { warnedFor = ends; warnedAt = Int.MAX_VALUE }
        val mark = headsUpMark(ends - System.currentTimeMillis()) ?: return
        if (mark < warnedAt) {
            warnedAt = mark
            badge?.show(if (mark == 1) "1 minute left" else "5 minutes left")
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (!awake()) return
        if (pkg != packageName && SettingsTrip.current() != null) {
            if (backFromSettings()) return
            handler.removeCallbacks(tripWatch); handler.postDelayed(tripWatch, 1_000)
        }
        if (pkg in STOCK_HOMES) {
            val cls = event.className?.toString()
            val v = verdictOn(pkg)
            if (cls in HOME_ACTIVITIES || browsesStockHome(cls, v)) bring(null)
            else if (isQuickPanel(cls)) {
                val family = Family.get(this)
                if (asksForPanelPin(v, SettingsPass.valid(), family.grownUpPinExists && !family.pinsResting())) closePanel(v)
            }
            return
        }
        if (!isApp(pkg)) return // system overlays, keyboards, screensavers: not ours to judge
        if (!isForegroundChange(pkg, event.className?.toString(), packageName, MainActivity::class.java.name)) return
        current = pkg
        currentClass = event.className?.toString()
        // A Settings pass lasts only while the caretaker stays in Settings.
        if (leavesSettings(pkg)) SettingsPass.end()
        check()
    }

    private fun verdictOn(pkg: String): Verdict {
        val family = Family.get(this)
        val session = SessionStore.get(this)
        return verdict(family.setupDone, family.people.any { it.restricted }, family.person(session.active), session.expired(), pkg)
    }

    private fun check() {
        val pkg = current ?: return
        if (pkg == packageName || !awake()) return
        val family = Family.get(this)
        if (!family.setupDone) return
        val v = verdictOn(pkg)
        if (pkg in GUARDED_SYSTEM && v != Verdict.ALLOW) {
            // Settings isn't on anyone's list, but caretakers need it (Wi-Fi drops, and so on): ask for a caretaker PIN.
            // With no caretaker PIN in the household there's nothing to ask for, so it stays open.
            if (asksForSettingsPin(pkg, v, SettingsPass.valid(), family.grownUpPinExists && !family.pinsResting())) bringSettings(pkg, currentClass)
            return
        }
        when (v) {
            Verdict.ALLOW -> Unit
            Verdict.ASK_WHO -> bring(null)
            Verdict.TIME_UP -> bring(REASON_TIME_UP)
            Verdict.BLOCKED -> bring(REASON_BLOCKED)
        }
    }

    private var panelClosedAt = 0L

    /**
     * Google's quick panel, opened by someone it isn't for. Over a kid's show, Back closes just the panel
     * so the show carries on; with nobody watching, Screen Porch comes back.
     */
    private fun closePanel(v: Verdict) {
        // The panel can announce itself more than once: a second Back would land on the show.
        val now = SystemClock.elapsedRealtime()
        if (now - panelClosedAt < 1_000) return
        panelClosedAt = now
        Diag.event("guard.panel.closed")
        if (v == Verdict.BLOCKED && current != null && current != packageName) performGlobalAction(GLOBAL_ACTION_BACK) else bring(null)
        badge?.show("Quick settings need a caretaker signed in", 4_000)
    }

    private fun bring(reason: String?) {
        badge?.hide() // never leave "1 minute left" floating over Screen Porch's own screens
        current = packageName
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                .apply { if (reason != null) putExtra(EXTRA_REASON, reason).putExtra(EXTRA_SENDER, sender) }
        )
    }

    private fun bringSettings(pkg: String, cls: String?) {
        badge?.hide()
        current = packageName
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                .putExtra(EXTRA_REASON, REASON_SETTINGS).putExtra(EXTRA_SENDER, sender).putExtra(EXTRA_PKG, pkg).putExtra(EXTRA_CLASS, cls)
        )
    }

    private fun awake() = (getSystemService(POWER_SERVICE) as PowerManager).isInteractive

    private fun isApp(pkg: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - launchableAt > 60_000 || pkg !in launchable && now - launchableAt > 5_000) {
            launchable = AppRepo(this).launchable()
            launchableAt = now
        }
        return pkg in launchable || pkg in GUARDED_SYSTEM || pkg == packageName
    }

    override fun onInterrupt() = Unit

    companion object {
        @Volatile var running: Boolean = false
            private set
        @Volatile private var self: java.lang.ref.WeakReference<HomeGuard>? = null

        /**
         * Turns the box off through Android's own lock action, which is the power button's path: the
         * box sleeps and tells the TV and soundbar to switch off as its HDMI settings say. False when
         * the guard isn't running or the box is already asleep; then the box's own timer does it.
         */
        fun turnOff(): Boolean {
            val guard = self?.get() ?: return false
            if (!guard.awake()) return false
            return guard.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }
        /** Enabled in Android and connected in this process; permission alone is not protection. */
        fun ready(ctx: android.content.Context): Boolean {
            val enabled = android.provider.Settings.Secure.getString(
                ctx.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty().split(':').mapNotNull { android.content.ComponentName.unflattenFromString(it) }
            return running && android.content.ComponentName(ctx, HomeGuard::class.java) in enabled
        }

        /** New each time the app starts and never leaves it: proves an intent came from the guard. */
        private val sender = java.util.UUID.randomUUID().toString()
        private const val EXTRA_SENDER = "sender"
        fun sent(intent: Intent) = intent.getStringExtra(EXTRA_SENDER) == sender

        const val EXTRA_REASON = "reason"
        const val REASON_TIME_UP = "time_up"
        const val REASON_BLOCKED = "blocked"
        const val REASON_SETTINGS = "settings"
        const val REASON_WAKE = "wake"
        const val EXTRA_PKG = "pkg"
        const val EXTRA_CLASS = "cls"
        /**
         * Android's settings and installer often have no app icon, so they'd slip past the "is this an
         * app?" check. From there a kid could switch Screen Porch off or clear it, so they're judged like
         * any other app: fine for every-app people, not on a kid's list.
         */
        val GUARDED_SYSTEM = setOf(
            "com.android.tv.settings", "com.google.android.tv.settings", "com.android.settings",
            "com.android.packageinstaller", "com.google.android.packageinstaller",
        )

        /**
         * Settings or the installer, opened by someone it isn't allowed for: ask for a caretaker PIN.
         * Not while a caretaker's pass is open, and not when no caretaker has a PIN (nothing to ask for).
         */
        fun asksForSettingsPin(pkg: String, v: Verdict, passValid: Boolean, grownUpPinExists: Boolean) =
            pkg in GUARDED_SYSTEM && v != Verdict.ALLOW && !passValid && grownUpPinExists

        /** Any app outside Settings ends a caretaker's Settings pass. */
        fun leavesSettings(pkg: String) = pkg !in GUARDED_SYSTEM

        val STOCK_HOMES = setOf("com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher")
        /** Only the stock home screens themselves, never their boot/sleep/setup flows. */
        val HOME_ACTIVITIES = setOf(
            "com.google.android.apps.tv.launcherx.home.HomeActivity",
            "com.google.android.tvlauncher.MainActivity",
        )
        /**
         * Google TV's own browsing pages (the remote's All Apps button opens "Your apps"): every app and
         * its adverts, so only for people who may open everything. Its sleep and setup screens live
         * elsewhere and are left alone; the quick panel has its own rule ([asksForPanelPin]).
         */
        fun browsesStockHome(cls: String?, v: Verdict) =
            v != Verdict.ALLOW && cls?.startsWith("com.google.android.apps.tv.launcherx.guide.") == true

        /** Google TV's quick panel, from the remote's settings button: Wi-Fi, Bluetooth, accessibility, accounts. */
        fun isQuickPanel(cls: String?) = cls?.startsWith("com.google.android.apps.tv.launcherx.dashboard.") == true

        /** The panel holds the same switches as Android's settings, so it follows the same rule. */
        fun asksForPanelPin(v: Verdict, passValid: Boolean, grownUpPinExists: Boolean) =
            v != Verdict.ALLOW && !passValid && grownUpPinExists
    }
}

/**
 * A caretaker typed their PIN to open Settings. It holds while they stay in Settings, for at most
 * ten minutes, then the next visit asks again. Leaving Settings ends it.
 */
object SettingsPass {
    private const val MAX_MS = 10 * 60_000L
    @Volatile private var until = 0L
    fun grant(now: Long = SystemClock.elapsedRealtime()) { until = now + MAX_MS }
    fun valid(now: Long = SystemClock.elapsedRealtime()) = now < until
    fun end() { until = 0L }
}
