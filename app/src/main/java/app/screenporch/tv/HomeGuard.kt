package app.screenporch.tv

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import app.screenporch.tv.data.AppRepo
import app.screenporch.tv.data.Diag
import app.screenporch.tv.data.Family
import app.screenporch.tv.data.SessionStore
import app.screenporch.tv.data.Verdict
import app.screenporch.tv.data.headsUpMark
import app.screenporch.tv.data.isForegroundChange
import app.screenporch.tv.data.verdict

/**
 * Keeps the house rules. It only listens for "which app's window is showing"; it can't read
 * anything on screen.
 *
 * - Google TV won't hand the Home button to another launcher, so when the stock home screen comes
 *   up it opens Screen Porch instead (the same trick Projectivy uses).
 * - When someone opens an app their profile doesn't include, or their session runs out, it brings
 *   Screen Porch back.
 *
 * It stays out of the way while the screen is off and of the stock launcher's other screens, in
 * particular the sleep/wake handler, so the box still sleeps and turns the TV off.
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

    override fun onServiceConnected() {
        Diag.init(this)
        running = true
        Diag.event("guard.connected")
        badge = HeadsUp(this)
        handler.post(tick)
        if (BuildConfig.DEBUG) androidx.core.content.ContextCompat.registerReceiver(
            this, debugEndIn, android.content.IntentFilter("app.screenporch.tv.DEBUG_ENDIN"), androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
        )
    }

    override fun onDestroy() {
        running = false
        if (BuildConfig.DEBUG) runCatching { unregisterReceiver(debugEndIn) }
        handler.removeCallbacksAndMessages(null)
        badge?.hide()
        super.onDestroy()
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
        if (pkg in STOCK_HOMES) {
            if (event.className?.toString() in HOME_ACTIVITIES) bring(null)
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

    private fun check() {
        val pkg = current ?: return
        if (pkg == packageName || !awake()) return
        val family = Family.get(this)
        if (!family.setupDone) return
        val session = SessionStore.get(this)
        val v = verdict(family.setupDone, family.people.any { it.restricted }, family.person(session.active), session.expired(), pkg)
        if (pkg in GUARDED_SYSTEM && v != Verdict.ALLOW) {
            // Settings isn't on anyone's list, but caretakers need it (Wi-Fi drops, and so on): ask for a caretaker PIN.
            // With no caretaker PIN in the household there's nothing to ask for, so it stays open.
            if (asksForSettingsPin(pkg, v, SettingsPass.valid(), family.grownUpPinExists)) bringSettings(pkg, currentClass)
            return
        }
        when (v) {
            Verdict.ALLOW -> Unit
            Verdict.ASK_WHO -> bring(null)
            Verdict.TIME_UP -> bring(REASON_TIME_UP)
            Verdict.BLOCKED -> bring(REASON_BLOCKED)
        }
    }

    private fun bring(reason: String?) {
        badge?.hide() // never leave "1 minute left" floating over Screen Porch's own screens
        current = packageName
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                .apply { if (reason != null) putExtra(EXTRA_REASON, reason) }
        )
    }

    private fun bringSettings(pkg: String, cls: String?) {
        badge?.hide()
        current = packageName
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                .putExtra(EXTRA_REASON, REASON_SETTINGS).putExtra(EXTRA_PKG, pkg).putExtra(EXTRA_CLASS, cls)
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
        /** Enabled in Android and connected in this process; permission alone is not protection. */
        fun ready(ctx: android.content.Context): Boolean {
            val enabled = android.provider.Settings.Secure.getString(
                ctx.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty().split(':').mapNotNull { android.content.ComponentName.unflattenFromString(it) }
            return running && android.content.ComponentName(ctx, HomeGuard::class.java) in enabled
        }

        const val EXTRA_REASON = "reason"
        const val REASON_TIME_UP = "time_up"
        const val REASON_BLOCKED = "blocked"
        const val REASON_SETTINGS = "settings"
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
