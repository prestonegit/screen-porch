package app.screenporch.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import app.screenporch.tv.ui.u
import app.screenporch.tv.ui.SettingsScreen
import app.screenporch.tv.ui.PersonSettingsScreen
import app.screenporch.tv.ui.PersonPinScreen
import app.screenporch.tv.ui.keyStatus
import android.content.pm.PackageManager
import app.screenporch.tv.ui.Themes
import app.screenporch.tv.ui.Headline
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import app.screenporch.tv.ui.Pill
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.LocalContext
import app.screenporch.tv.ui.Words
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.core.content.ContextCompat
import app.screenporch.tv.data.AppRepo
import app.screenporch.tv.data.Diag
import app.screenporch.tv.data.Family
import app.screenporch.tv.data.limitsHold
import app.screenporch.tv.data.possessive
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.Person
import app.screenporch.tv.data.Plan
import app.screenporch.tv.data.ScreenTime
import app.screenporch.tv.data.SessionStore
import app.screenporch.tv.data.Standing
import app.screenporch.tv.data.Tally
import app.screenporch.tv.data.TvApp
import app.screenporch.tv.data.Vpn
import app.screenporch.tv.data.Week
import app.screenporch.tv.data.Rest
import app.screenporch.tv.data.restAt
import app.screenporch.tv.data.untilNextRest
import app.screenporch.tv.ui.RestScreen
import androidx.compose.animation.AnimatedVisibility
import app.screenporch.tv.sky.LocalScene
import app.screenporch.tv.sky.LocalSky
import app.screenporch.tv.sky.NeonSky
import app.screenporch.tv.sky.Palettes
import app.screenporch.tv.sky.SceneLook
import app.screenporch.tv.sky.SkyClock
import app.screenporch.tv.sky.SkyEnv
import app.screenporch.tv.sky.Skies
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.remember
import app.screenporch.tv.sky.rememberAmbientTick
import app.screenporch.tv.ui.EditPersonScreen
import app.screenporch.tv.ui.FinishStep
import app.screenporch.tv.ui.FolderScreen
import app.screenporch.tv.ui.FoldersStep
import app.screenporch.tv.ui.HomeScreen
import app.screenporch.tv.ui.LayoutStep
import app.screenporch.tv.ui.LocalForgotPin
import app.screenporch.tv.ui.PinMode
import app.screenporch.tv.ui.PinPad
import app.screenporch.tv.ui.RecoverScreen
import app.screenporch.tv.ui.RecoveryCodeScreen
import app.screenporch.tv.ui.Scrim
import app.screenporch.tv.ui.LocalU
import app.screenporch.tv.ui.KeepHousehold
import app.screenporch.tv.ui.PeopleStep
import app.screenporch.tv.ui.PersonSetupStep
import app.screenporch.tv.data.PersonPage
import app.screenporch.tv.data.PersonWizard
import app.screenporch.tv.data.SetupSpot
import app.screenporch.tv.ui.PickPerson
import app.screenporch.tv.ui.StartSession
import app.screenporch.tv.ui.SupportScreen
import app.screenporch.tv.ui.TimeUpScreen
import app.screenporch.tv.ui.caretakerPinTitle
import app.screenporch.tv.ui.UnlockPerson
import app.screenporch.tv.ui.VpnAppsScreen
import app.screenporch.tv.ui.WelcomeScreen
import app.screenporch.tv.ui.LocalSetupSteps
import app.screenporch.tv.ui.welcomeHouseholdNote
import app.screenporch.tv.ui.freeMonthNote
import app.screenporch.tv.ui.keepWords
import app.screenporch.tv.ui.recapLine
import app.screenporch.tv.ui.setupNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The Household Key screen never stands in front of a PIN: its switch to the free home screen clears every
 * PIN, so whoever holds the remote could take it. On the way to [Screen.Unlock] or [Screen.Start] it waits
 * until the PIN is in.
 */
internal fun keyScreenMayCover(next: Screen) = next !is Screen.Unlock && next !is Screen.Start

sealed interface Screen {
    // first run (and Settings later)
    data object Welcome : Screen
    data object People : Screen
    data class EditPerson(val draft: Person, val isNew: Boolean, val inSetup: Boolean = true) : Screen
    /** One person's setup, a page at a time (caretaker or kid, apps, how they start, PINs, how long). */
    data class PersonSetup(val index: Int, val page: PersonPage = PersonPage.KIND) : Screen
    data object Layout : Screen
    data object Folders : Screen
    /** The TV's own switches. [back] set: opened from Settings (or a repair), so it returns there instead of finishing setup. */
    data class Finish(val back: Screen? = null) : Screen
    // Settings: one page, then one page per person
    data object Settings : Screen
    data class PersonSettings(val id: String) : Screen
    data class PersonPin(val id: String) : Screen
    data object SettingsFolders : Screen
    data object PinFree : Screen
    // every day
    data object Pick : Screen
    data class Unlock(val id: String) : Screen
    data class Start(val id: String, val extending: Boolean = false) : Screen
    data class Home(val id: String) : Screen
    data class FolderOpen(val id: String, val folder: Folder) : Screen
    data class TimeUp(val id: String) : Screen
    /** More than one VPN app: which to open. */
    data class VpnApps(val id: String) : Screen
    /** The Household Key: get it, go down to the free home screen, or (while there's time) later; then carry on to [next]. */
    data class Keep(val next: Screen, val keepId: String?) : Screen
    /** Forgot PIN: the recovery code, then a new PIN for [id] (a caretaker), then back to [back]. */
    data class Recover(val id: String?, val back: Screen) : Screen
    data class NewPin(val id: String, val back: Screen) : Screen
    /**
     * The household's recovery code for caretaker [by], then on to [next]. It starts hidden ([code] null)
     * behind a "look away" prompt; the code is made only when they choose to see it (see [RecoveryFlow]).
     */
    data class ShowCode(val by: String, val next: Screen, val code: String? = null) : Screen {
        override fun toString() = "ShowCode(by=$by, next=$next, shown=${code != null})"
    }
    /** Someone opened Android Settings while a kid is watching (or nobody's picked): a caretaker PIN lets them in. */
    data class SettingsPin(val pkg: String, val cls: String?, val back: Screen) : Screen
    /** Caretaker PIN guard before Support info. */
    data object SupportPin : Screen
    data class Manage(val home: Home) : Screen
    data class ConfirmFree(val offer: Keep) : Screen
    data class ConfirmShow(val offer: ShowCode) : Screen
    /** On-device diagnostics summary and offline QR code for support. */
    data object Support : Screen
}

/** Household settings: reached only through a caretaker PIN, when there is one. */
private val Screen.caretakerOnly get() = this is Screen.Settings || this is Screen.PersonSettings || this is Screen.PersonPin ||
    this is Screen.SettingsFolders || this is Screen.PinFree || this is Screen.Support || this is Screen.SupportPin ||
    (this is Screen.EditPerson && !inSetup)

/**
 * Where this screen goes once the caretaker who opened it may have walked away: household settings close
 * to [home], and nothing left open can lead back into them without the PIN.
 */
internal fun Screen.lockedUp(home: () -> Screen): Screen = when {
    caretakerOnly -> home()
    this is Screen.Finish -> if (back == null) this else copy(back = back.lockedUp(home))
    this is Screen.Keep -> copy(next = next.lockedUp(home))
    this is Screen.ShowCode -> copy(next = next.lockedUp(home))
    this is Screen.ConfirmShow -> offer.lockedUp(home)
    this is Screen.ConfirmFree -> offer.lockedUp(home)
    this is Screen.SettingsPin -> copy(back = back.lockedUp(home))
    this is Screen.Recover -> copy(back = back.lockedUp(home))
    // The recovery code was typed for this visit only.
    this is Screen.NewPin -> back.lockedUp(home)
    else -> this
}

/** Screens full of rows and app tiles: the sky goes plain behind them (no town, moon or clouds to read through). */
private val Screen.busy get() = this is Screen.Settings || this is Screen.PersonSettings || this is Screen.SettingsFolders || this is Screen.PinFree ||
    this is Screen.Folders || (this is Screen.PersonSetup && page == PersonPage.APPS) || this is Screen.FolderOpen || this is Screen.VpnApps || this is Screen.Keep

class MainActivity : ComponentActivity() {
    private lateinit var family: Family
    private lateinit var session: SessionStore
    private lateinit var plan: Plan
    private lateinit var tally: Tally
    private lateinit var recovery: RecoveryFlow
    private var screen by mutableStateOf<Screen>(Screen.Pick)
    private var note by mutableStateOf<String?>(null)
    private var resumeTick by mutableIntStateOf(0)
    private var debugHour by mutableFloatStateOf(-1f)
    private var lastInput by mutableLongStateOf(SystemClock.elapsedRealtime())
    private var resumed by mutableStateOf(false)
    /** Five minutes without a press puts up the calm drawing; fifteen more turn the box off. */
    private var rest by mutableStateOf(Rest.AWAKE)
    /** The press that ended the calm drawing: its key-up is swallowed too. */
    private var waking: Int? = null
    private var debugIdleMs = 0L

    /** The box went to sleep: whoever was watching is done. */
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!family.setupDone) return
            session.end()
            screen = entry()
        }
    }

    /** Left alone, sent to the background, or Home pressed: household settings ask for the PIN again. */
    private fun lockUp() {
        if (family.setupDone && family.grownUpPinExists) screen = screen.lockedUp(::entry)
    }

    /** Where to land when nothing else says so. */
    private fun entry(): Screen {
        if (!family.setupDone) return family.setupSpot?.let(::resumeAt) ?: Screen.Welcome
        val p = family.person(session.active)
        return when {
            p != null && session.expired() -> Screen.TimeUp(p.id)
            p != null -> Screen.Home(p.id)
            // A single person can still be a household (a PIN, or chosen apps): after its days to choose, that's the moment to ask.
            family.people.size == 1 -> family.people.first().let { only -> gate(pick(only), only.id, calm = false) }
            else -> Screen.Pick
        }
    }

    /** Back where first-run setup had got to, if that place still exists. */
    private fun resumeAt(spot: SetupSpot): Screen? = when (spot) {
        SetupSpot.People -> Screen.People
        is SetupSpot.Person -> Screen.PersonSetup(spot.index, spot.page).takeIf { spot.index < family.people.size }
        SetupSpot.Layout -> Screen.Layout
        SetupSpot.Folders -> Screen.Folders
        SetupSpot.Finish -> Screen.Finish()
    }

    /** Someone chose themselves on "who's watching?". */
    private fun pick(p: Person): Screen = when {
        p.needsGrownUp -> Screen.Start(p.id)
        family.hasPin(p.id) && !family.pinsResting() -> Screen.Unlock(p.id)
        else -> { session.start(p.id, null); Screen.Home(p.id) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Diag.init(this)
        app.screenporch.tv.ui.Themes.load(this)
        family = Family.get(this)
        session = SessionStore.get(this)
        plan = Plan.get(this)
        tally = Tally.get(this)
        recovery = RecoveryFlow(family)
        screen = entry()
        readIntent(intent)
        ContextCompat.registerReceiver(this, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)

        val repo = AppRepo(applicationContext)
        val screenTime = ScreenTime(applicationContext)
        val reduced = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

        window.setBackgroundDrawable(null) // the sky covers it all: painting a colour under it costs every frame
        setContent {
            // Remember where setup is, so a trip to Android Settings (or a restart) comes back here.
            LaunchedEffect(screen) { spotOf(screen)?.let(family::saveSetupSpot) }
            // Button presses are followed here, not read while composing: that rebuilt the whole screen on every press.
            LaunchedEffect(resumed) { snapshotFlow { lastInput }.collectLatest {
                rest = Rest.AWAKE
                if (!resumed || !family.setupDone) return@collectLatest
                while (true) {
                    val idle = SystemClock.elapsedRealtime() - lastInput
                    rest = restAt(idle)
                    if (rest != Rest.AWAKE) lockUp()
                    if (rest == Rest.OFF) {
                        // Off the way the power button does it; with no guard, the box's own timer is next.
                        Diag.event(if (HomeGuard.turnOff()) "rest.off" else "rest.off.unavailable")
                        break
                    }
                    delay(untilNextRest(idle))
                }
            } }
            PorchApp(
                screen = screen,
                go = { screen = it },
                act = Actions(),
                family = family,
                plan = plan,
                session = session,
                repo = repo,
                screenTime = screenTime,
                note = note,
                resumeTick = resumeTick,
                resumed = resumed,
                lastInput = { lastInput },
                rest = rest,
                debugHour = debugHour,
                reducedMotion = reduced,
            )
        }
    }

    /**
     * Once the free month is over, a household stops at the Household Key screen on the way to [next].
     * In the week to choose that's only at a [calm] moment: a caretaker on their own time, never a kid
     * waiting for the session a caretaker just started. Never before a PIN ([keyScreenMayCover]): unlocked()
     * and started() ask once it's in.
     */
    private fun gate(next: Screen, keepId: String?, calm: Boolean): Screen =
        if (keyScreenMayCover(next) && plan.shouldAsk(family.usesHousehold, calm)) keep(next, keepId) else next

    private fun keep(next: Screen, keepId: String?) =
        Screen.Keep(next, keepId ?: firstGrownUp()?.id ?: family.people.firstOrNull()?.id)

    /**
     * A caretaker just set or proved their PIN (in setup or Settings) and the household has no recovery
     * code yet: offer it, hidden until they ask, before [next]. A kid's profile is never offered one.
     */
    private fun withCode(next: Screen): Screen =
        family.caretakers.firstOrNull()?.let { recovery.afterSignIn(it.id, next) } ?: next

    /** Whose settings stay if the household goes down to the free home screen: a caretaker with a PIN, else any every-app person. */
    private fun firstGrownUp() = family.people.firstOrNull { it.allApps && family.hasPin(it.id) } ?: family.people.firstOrNull { it.allApps }

    /** What screens can ask the activity to do. */
    inner class Actions {
        // The key screen comes up right after a caretaker's PIN. A household with no caretaker PIN sees it on "who's watching?".
        fun pick(p: Person) {
            val next = this@MainActivity.pick(p)
            screen = if (family.grownUpPinExists) next else gate(next, p.id.takeIf { p.allApps }, calm = p.allApps)
        }
        fun unlocked(id: String) {
            session.start(id, null)
            val caretaker = family.person(id)?.allApps == true
            screen = recovery.afterSignIn(id, gate(Screen.Home(id), id.takeIf { caretaker }, calm = caretaker))
        }
        fun started(id: String, minutes: Int, extending: Boolean) {
            if (extending && session.active == id) session.extend(minutes)
            else { session.start(id, minutes); if (minutes > 0) tally.sessionStarted(id) }
            screen = recovery.afterSignIn(id, gate(Screen.Home(id), null, calm = false))
        }
        /** A caretaker opening Settings is on their own time: in the week to choose, a good moment to ask. */
        fun settings(p: Person) {
            if (family.grownUpPinExists) screen = Screen.Manage(Screen.Home(p.id))
            else enterSettings(p.id)
        }
        private fun enterSettings(id: String) {
            screen = if (plan.standing() == Standing.GRACE) gate(Screen.Settings, id, calm = true) else Screen.Settings
        }
        /** Settings' "Household Key": buy early, before anyone has to choose. */
        fun householdKey() { screen = keep(Screen.Settings, null) }
        /** "Remind me tomorrow" (in the week to choose) or "Not now". */
        fun later(next: Screen) {
            if (family.usesHousehold && plan.standing() == Standing.GRACE) plan.remindTomorrow()
            screen = next
        }
        fun timeUp() = tally.timeUp()
        fun leaveSettings() { screen = entry() }
        /** A caretaker PIN opened Settings: back to the screen they were heading for if it can be opened directly, else Settings' front page. The kid's session carries on. */
        fun openSettings(s: Screen.SettingsPin) {
            SettingsPass.grant()
            screen = s.back
            val direct = s.cls?.let { Intent().setClassName(s.pkg, it).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            val openedDirect = direct != null && runCatching { startActivity(direct) }
                .onFailure { Diag.fail("launch.direct", it) }
                .isSuccess
            if (!openedDirect) {
                runCatching { startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { Diag.fail("launch.settings", it) }
            }
        }
        fun withCode(next: Screen) = this@MainActivity.withCode(next)
        fun requestFree(s: Screen.Keep) {
            if (family.grownUpPinExists) screen = Screen.ConfirmFree(s)
            else s.keepId?.let(::goFree)
        }

        // Reject delayed PIN callbacks after Back, sleep, or a change of screen.
        fun authorized(challenge: Screen) {
            if (screen !== challenge || !resumed) return
            when (challenge) {
                is Screen.Manage -> enterSettings(challenge.home.id)
                is Screen.ConfirmFree -> challenge.offer.keepId?.let(::goFree)
                is Screen.ConfirmShow -> screen = recovery.reveal(challenge.offer)
                else -> return
            }
        }
        fun leaveCode(s: Screen.ShowCode) { screen = recovery.leave(s) }
        /** Whose PIN the recovery code resets: the caretaker who forgot it, else the first caretaker. */
        fun recoverFor(id: String?) = id?.takeIf { family.person(it)?.allApps == true } ?: firstGrownUp()?.id
        /** A new caretaker PIN after the recovery code: that code stops working, and a fresh one is offered. */
        fun newPin(id: String, pin: String, back: Screen) {
            family.setPin(id, pin)
            Diag.event("pin.recover")
            screen = recovery.afterRecovered(id, back)
        }
        /** Down to the free home screen. */
        private fun goFree(id: String) {
            family.goFree(id)
            session.end(); session.start(id, null)
            screen = Screen.Home(id)
        }
        fun getKey() {
            val play = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${Plan.KEY_PACKAGE}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { startActivity(play) }.onFailure {
                Diag.fail("launch.market", it)
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Plan.KEY_WEB_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { webErr -> Diag.fail("launch.market_web", webErr) }
            }
        }
        /** Adding a person after the free month needs the key; this asks for it first. */
        fun addPerson(back: Screen, add: () -> Unit) {
            if (plan.mayStart()) add() else screen = keep(back, null)
        }
        /** "Set up a household" on the first screen: people next, or the key first once the free month is over. */
        fun setUpHousehold() {
            if (plan.mayStart()) { family.chooseHomeOnly(false); screen = Screen.People }
            else screen = keep(Screen.Welcome, null)
        }
        /** "Just a home screen": one person who can open every app, nothing else; straight to the layout. */
        fun setUpHomeOnly() {
            family.chooseHomeOnly(true)
            family.people.firstOrNull()?.let { family.goFree(it.id) } ?: family.upsert(family.newPerson().copy(name = "Person 1"))
            screen = Screen.Layout
        }
        /** PINs and app lists on a free home screen: the key first. */
        fun needKey(back: Screen) { screen = keep(back, null) }
        fun openSupport() {
            screen = if (family.grownUpPinExists) Screen.SupportPin else Screen.Support
        }
        fun switchPerson() { session.end(); screen = Screen.Pick }
        fun finishSetup() {
            val restricted = family.people.any { it.restricted }
            if (!limitsHold(family.people, family::hasPin)) {
                val caretaker = family.people.indexOfFirst { it.allApps }
                screen = if (caretaker >= 0) Screen.PersonSetup(caretaker, PersonPage.PIN) else Screen.People
                return
            }
            if (!app.screenporch.tv.data.canFinishSetup(restricted, HomeGuard.ready(this@MainActivity))) return
            family.finishSetup(); Diag.event("setup.done"); screen = entry()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        // This activity is exported, so any app can start it: only the guard's own messages count.
        when (intent?.takeIf(HomeGuard::sent)?.getStringExtra(HomeGuard.EXTRA_REASON)) {
            HomeGuard.REASON_TIME_UP -> session.active?.let { screen = Screen.TimeUp(it) }
            HomeGuard.REASON_WAKE -> screen = entry() // the box just woke: start from "who's watching?"
            HomeGuard.REASON_SETTINGS -> {
                val back = screen.takeIf { it !is Screen.SettingsPin } ?: entry()
                screen = Screen.SettingsPin(intent.getStringExtra(HomeGuard.EXTRA_PKG) ?: "", intent.getStringExtra(HomeGuard.EXTRA_CLASS), back)
            }
            HomeGuard.REASON_BLOCKED -> {
                val p = family.person(session.active)
                if (p != null) { screen = Screen.Home(p.id); note = "That app isn't on ${p.name.possessive} list"; tally.blockedApp() }
            }
            null -> when (val s = screen) {
                is Screen.FolderOpen, is Screen.VpnApps -> screen = entry() // Home pressed inside a folder
                // Home on the time's-up drawing: the caretaker's way to "More time for …?" (Back does the same).
                is Screen.TimeUp -> screen = Screen.Start(s.id, extending = true)
                else -> lockUp()
            }
        }
        if (BuildConfig.DEBUG && intent != null) {
            if (intent.hasExtra("sp_hour")) debugHour = intent.getFloatExtra("sp_hour", -1f)
            when (intent.getStringExtra("sp_screen")) {
                "welcome" -> screen = Screen.Welcome
                "pick" -> screen = Screen.Pick
                "people" -> screen = Screen.People
                "settings" -> screen = Screen.Settings
                "folders" -> screen = Screen.Folders
                "finish" -> screen = Screen.Finish()
                "support" -> screen = Screen.Support
                "home" -> session.active?.let { screen = Screen.Home(it) }
                "expire" -> session.active?.let { session.expireNow(); screen = Screen.TimeUp(it) }
                "five" -> session.endIn(5 * 60_000L - 5_000L)
                "solo" -> { family.seedSolo(); session.end(); DemoWeeks.on = false; screen = entry() }
                "demo" -> {
                    val kid = setOf("org.pbskids.video", "com.google.android.youtube.tvkids", "com.vectorunit.purple.googleplay", "com.spotify.tv.android")
                    family.seedDemo(AppRepo(this).launchable().filter { it in kid }.toSet())
                    session.end(); DemoWeeks.on = true; screen = Screen.Pick
                }
            }
            intent.getStringExtra("sp_layout")?.let { family.chooseLayout(it) }
            if (intent.getBooleanExtra("sp_all_folders", false)) family.showAllFolders()
            intent.getStringExtra("sp_move")?.split(",")?.forEach { m -> m.split(":").takeIf { it.size == 2 }?.let { (pkg, f) -> family.move(pkg, f) } }
            intent.getStringExtra("sp_look")?.let { k -> app.screenporch.tv.ui.Themes.all.firstOrNull { it.key == k }?.let { app.screenporch.tv.ui.Themes.choose(this, it) } }
            if (intent.hasExtra("sp_trial")) plan.debugTrial(intent.getFloatExtra("sp_trial", 0f))
            if (intent.getBooleanExtra("sp_trial_off", false)) plan.debugTrial(null)
            if (intent.hasExtra("sp_endin")) session.endIn(intent.getIntExtra("sp_endin", 60) * 1000L)
            // Pretend nobody has pressed anything for this many seconds: `--ei sp_idle 295` shows the calm drawing in 5 s.
            if (intent.hasExtra("sp_idle")) debugIdleMs = intent.getIntExtra("sp_idle", 0) * 1000L
            when (intent.getStringExtra("sp_week")) {
                "demo" -> DemoWeeks.on = true
                "real" -> DemoWeeks.on = false
            }
        }
    }

    override fun onStart() { super.onStart(); plan.refresh(); resumeTick++ }
    override fun onResume() {
        super.onResume()
        // Coming back counts as a press. (Debug builds can pretend otherwise: see `sp_idle`.)
        lastInput = SystemClock.elapsedRealtime() - debugIdleMs
        debugIdleMs = 0L
        resumed = true
    }
    override fun onPause() { resumed = false; super.onPause() }
    override fun onStop() {
        super.onStop()
        note = null
        (screen as? Screen.ShowCode)?.let { screen = recovery.hide(it) }
        lockUp()
    }

    /** While the calm drawing is up, a press only brings the screen back: it doesn't open anything. */
    // Activity.dispatchKeyEvent is public API; lint trips on ComponentActivity's @RestrictTo override of it.
    @android.annotation.SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && rest != Rest.AWAKE) {
            waking = event.keyCode
            lastInput = SystemClock.elapsedRealtime()
            return true
        }
        if (waking == event.keyCode) {
            if (event.action == KeyEvent.ACTION_UP) waking = null
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        lastInput = SystemClock.elapsedRealtime()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenOff) }
        super.onDestroy()
    }
}

/** The installed apps from the last load, so the home screen never waits for icons. */
private var appCache: List<TvApp>? = null

/** After this long without a button press the city holds still (no idle animation at all). */
private const val SETTLE_MS = 3 * 60 * 1000L

@Composable
private fun PorchApp(
    screen: Screen,
    go: (Screen) -> Unit,
    act: MainActivity.Actions,
    family: Family,
    plan: Plan,
    session: SessionStore,
    repo: AppRepo,
    screenTime: ScreenTime,
    note: String?,
    resumeTick: Int,
    resumed: Boolean,
    lastInput: () -> Long,
    rest: Rest,
    debugHour: Float,
    reducedMotion: Boolean,
) {
    val now by produceState(ZonedDateTime.now()) {
        while (true) { value = ZonedDateTime.now(); delay(15_000) }
    }
    val clockNow = if (debugHour >= 0f) {
        now.withHour(debugHour.toInt().coerceIn(0, 23)).withMinute(((debugHour - debugHour.toInt()) * 60).toInt().coerceIn(0, 59))
    } else now
    val look = SkyClock.look(clockNow, BuildConfig.SKY_LAT, BuildConfig.SKY_LON)

    val awake by produceState(true, resumed) {
        snapshotFlow { lastInput() }.collectLatest { pressed ->
            value = resumed
            if (resumed) {
                delay((SETTLE_MS - (SystemClock.elapsedRealtime() - pressed)).coerceAtLeast(0))
                value = false
            }
        }
    }
    val ctx = LocalContext.current
    val guardReady by produceState(HomeGuard.ready(ctx), resumed) {
        while (resumed) { value = HomeGuard.ready(ctx); delay(1000) }
    }

    val vpn = remember { Vpn(ctx) }
    val vpnApps by produceState(emptySet<String>(), resumeTick) { value = withContext(Dispatchers.IO) { vpn.apps(repo.launchable()) } }
    val vpnOn by produceState(false, resumed, vpnApps) {
        while (resumed && vpnApps.isNotEmpty()) { value = withContext(Dispatchers.IO) { vpn.connected() }; delay(3000) }
    }

    /** Backed out of this person's PIN or "how long?": "who's watching?" keeps the highlight on them. */
    var pickedLast by remember { mutableStateOf<String?>(null) }

    val animate = !reducedMotion && awake
    val tick = rememberAmbientTick(animate, lastInput)
    val haze = remember { app.screenporch.tv.sky.Haze() }

    // Shown at once from the last load, refreshed in the background each time the launcher returns.
    val apps by produceState(appCache, resumeTick) { value = withContext(Dispatchers.IO) { repo.everything() }.also { appCache = it } }
    val activeId = session.active
    val nowMs = now.toInstant().toEpochMilli()
    val standing = plan.shownStanding(nowMs)
    val household = family.usesHousehold
    // PINs and app lists can be set: free in the free month, then for a household that kept them.
    val householdOpen = Plan.mayStart(standing) || household
    // Chose "Just a home screen" and hasn't added a person or PIN since: setup skips people, and there's no screen time.
    val homeScreenOnly = family.homeOnly && !household
    // Screen time is the household's: a free home screen doesn't show it (or ask for usage access).
    val screenTimeOn = Plan.householdOn(standing, household) && !homeScreenOnly
    val week by produceState<Week?>(null, resumeTick, activeId, clockNow.hour, DemoWeeks.on, screenTimeOn) {
        value = when {
            activeId == null || !screenTimeOn -> null
            BuildConfig.DEBUG && DemoWeeks.on -> DemoWeeks.forPerson(family.person(activeId))
            else -> withContext(Dispatchers.IO) {
                runCatching { screenTime.thisWeek(activeId) }
                    .onFailure { Diag.fail("screentime.query", it) }
                    .getOrNull()
            }
        }
    }

    // A session that runs out while the home screen is showing.
    LaunchedEffect(screen, now) {
        if (screen is Screen.Home && session.expired()) go(Screen.TimeUp(screen.id))
    }

    // Session over: over sixteen seconds the city heads outside.
    // Keep the finished drawing when a caretaker opens "More time for …?" and cancels back.
    val windDown = remember { Animatable(0f) }
    val inTimeUpFlow = screen is Screen.TimeUp ||
        (screen is Screen.Start && screen.extending) ||
        (screen is Screen.Recover && (screen.back as? Screen.Start)?.extending == true) ||
        (screen is Screen.NewPin && (screen.back as? Screen.Start)?.extending == true)
    LaunchedEffect(screen is Screen.TimeUp, inTimeUpFlow) {
        if (screen is Screen.TimeUp) {
            if (windDown.value < 1f) {
                val remainingMs = ((1f - windDown.value) * 16_000).toInt()
                windDown.animateTo(1f, tween(if (reducedMotion) 0 else remainingMs, easing = LinearEasing))
            }
        } else if (!inTimeUpFlow) {
            windDown.snapTo(0f)
        }
    }
    // Whatever the time of day, the city empties out: most windows switch off, one by one, as everyone heads outside.
    val skyLook = if (screen is Screen.TimeUp) look.copy(lightsOut = .85f * windDown.value) else look
    // Paper and ink by day; once the sky behind the words is dark, plum cards and cream ink.
    val skyDark = look.stops[1].luminance() < .3f
    SideEffect { app.screenporch.tv.ui.Themes.dark = skyDark }

    val sceneLook = SceneLook(Palettes.adultNight, Offset(0f, 0f), 1f - look.night, reducedMotion)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val u = maxWidth.value / 1920f
        CompositionLocalProvider(
            LocalScene provides sceneLook, LocalSky provides SkyEnv(skyLook, tick, animate, haze), LocalU provides u,
            // "Just a home screen" sets up only the layout, folders and TV settings.
            LocalSetupSteps provides when {
                family.setupDone -> null
                homeScreenOnly -> listOf(3, 4, 6)
                else -> listOf(1, 2, 3, 4, 6)
            },
        ) {
            val home = screen is Screen.Home || screen is Screen.FolderOpen || screen is Screen.TimeUp
            NeonSky(skyLook, tick, animate, introKey = home, sunRight = !home, plain = screen.busy || (screen is Screen.Home && family.layout == "grid"))
            AnimatedContent(targetState = screen, transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(160)) }, label = "screen") { s ->
                fun person(id: String) = family.person(id)
                val zone = ZoneId.systemDefault()
                /** Where the free month stands: on "who's watching?" only near its end, in Settings always. */
                fun freeNote(settings: Boolean) = freeMonthNote(standing, household, plan.trialEndsAt, plan.chooseBy, nowMs, zone, settings)
                /** Per-person app lists, unless this is (or has become) a free home screen. */
                val appsOrFinish: Screen = Screen.Finish()
                val withPeople = householdOpen && !homeScreenOnly
                when (s) {
                    Screen.Welcome -> WelcomeScreen(
                        welcomeHouseholdNote(standing, plan.trialEndsAt, zone),
                        onHousehold = { act.setUpHousehold() },
                        onHomeOnly = { act.setUpHomeOnly() },
                    )
                    Screen.People -> PeopleStep(
                        family,
                        onEdit = { go(Screen.EditPerson(it, isNew = false)) },
                        onAdd = { act.addPerson(Screen.People) { go(Screen.EditPerson(family.newPerson(), isNew = true)) } },
                        onNext = { go(if (householdOpen) Screen.PersonSetup(0) else Screen.Layout) },
                        // Setting up: say how long profiles for everyone are free, before anyone adds them.
                        freeNote = if (family.people.isNotEmpty() && family.people.all { it.restricted }) "Someone needs to be a caretaker, with a PIN, before setup can finish."
                        else if (Plan.mayStart(standing) && standing != Standing.KEY) setupNote(plan.trialEndsAt, zone) else freeNote(settings = true),
                    )
                    is Screen.EditPerson -> EditPersonScreen(family, s.draft, s.isNew, inSetup = s.inSetup) {
                        // From Settings: back to their page once they exist (a new person left unsaved goes back to Settings).
                        go(if (s.inSetup) Screen.People else if (family.person(s.draft.id) != null) Screen.PersonSettings(s.draft.id) else Screen.Settings)
                    }
                    Screen.Settings -> {
                        val usage = remember(resumeTick) { screenTime.allowed() }
                        val isHome = remember(resumeTick) {
                            ctx.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
                                ?.activityInfo?.packageName == ctx.packageName
                        }
                        val tvReady = (guardReady || family.people.none { it.restricted }) && (usage || !screenTimeOn) && (isHome || guardReady)
                        SettingsScreen(
                            family,
                            tvReady = tvReady,
                            keyStatus = keyStatus(standing, household, plan.trialEndsAt, plan.chooseBy, nowMs, zone),
                            onPerson = { go(Screen.PersonSettings(it.id)) },
                            onAdd = { act.addPerson(Screen.Settings) { go(Screen.EditPerson(family.newPerson(), isNew = true, inSetup = false)) } },
                            onFolders = { go(Screen.SettingsFolders) },
                            onTv = { go(Screen.Finish(back = Screen.Settings)) },
                            onSupport = { act.openSupport() },
                            onHouseholdKey = if (standing != Standing.KEY) ({ act.householdKey() }) else null,
                            onPinFree = { go(Screen.PinFree) },
                            onBack = { act.leaveSettings() },
                        )
                    }
                    is Screen.PersonSettings -> person(s.id)?.let { p ->
                        PersonSettingsScreen(
                            family, p, apps, householdOpen,
                            onEdit = { go(Screen.EditPerson(p, isNew = false, inSetup = false)) },
                            onPin = { go(Screen.PersonPin(p.id)) },
                            onRemove = if (family.people.size > 1) ({ family.remove(p.id); go(Screen.Settings) }) else null,
                            onNeedKey = { act.needKey(s) },
                            onBack = { go(Screen.Settings) },
                        )
                    }
                    is Screen.PersonPin -> person(s.id)?.let { p ->
                        PersonPinScreen(family, p, onSet = { go(act.withCode(Screen.PersonSettings(p.id))) }, onBack = { go(Screen.PersonSettings(p.id)) })
                    }
                    Screen.PinFree -> app.screenporch.tv.ui.PinFreeScreen(family, onBack = { go(Screen.Settings) })
                    Screen.SettingsFolders -> FoldersStep(family, apps, onNext = { go(Screen.Settings) }, onGrid = null, onBack = { go(Screen.Settings) }, inSetup = false)
                    is Screen.PersonSetup -> PersonSetupStep(
                        family, s.index, s.page, apps,
                        onPage = { go(act.withCode(Screen.PersonSetup(s.index, it))) },
                        onNext = { go(act.withCode(if (s.index + 1 < family.people.size) Screen.PersonSetup(s.index + 1) else Screen.Layout)) },
                        onBack = {
                            val prev = family.people.getOrNull(s.index - 1)
                            go(if (prev != null) Screen.PersonSetup(s.index - 1, PersonWizard.last(prev)) else Screen.People)
                        },
                    )
                    Screen.Layout -> LayoutStep(family, onBack = {
                        val last = family.people.lastOrNull()
                        go(when {
                            homeScreenOnly -> Screen.Welcome
                            withPeople && last != null -> Screen.PersonSetup(family.people.size - 1, PersonWizard.last(last))
                            else -> Screen.People
                        })
                    }) { go(if (it == "folders") Screen.Folders else appsOrFinish) }
                    Screen.Folders -> FoldersStep(family, apps, onNext = { go(appsOrFinish) }, onGrid = { family.chooseLayout("grid"); go(appsOrFinish) }, onBack = { go(Screen.Layout) })
                    is Screen.Finish -> if (s.back != null) FinishStep(repo, screenTime, resumeTick, askScreenTime = screenTimeOn, doneLabel = "Done", onBack = { go(s.back) }) { go(s.back) }
                    else FinishStep(repo, screenTime, resumeTick, askScreenTime = screenTimeOn, onBack = {
                        if (family.setupDone) act.leaveSettings()
                        else go(if (family.layout == "folders") Screen.Folders else Screen.Layout)
                    }) { act.finishSetup() }

                    Screen.Pick -> PickPerson(family, clockNow, freeNote(settings = false), from = pickedLast) { pickedLast = null; act.pick(it) }
                    is Screen.Unlock -> person(s.id)?.let { p ->
                        CompositionLocalProvider(LocalForgotPin provides { go(Screen.Recover(p.id, s)) }) {
                            UnlockPerson(p, family, { act.unlocked(p.id) }, { pickedLast = p.id; go(Screen.Pick) })
                        }
                    }
                    is Screen.Start -> person(s.id)?.let { p ->
                        CompositionLocalProvider(LocalForgotPin provides { go(Screen.Recover(null, s)) }) {
                            StartSession(p, family, s.extending, onStart = { act.started(p.id, it, s.extending) }, onCancel = {
                                pickedLast = p.id
                                go(if (s.extending) Screen.TimeUp(p.id) else Screen.Pick)
                            })
                        }
                    }
                    is Screen.Recover -> RecoverScreen(family, onOk = {
                        val id = act.recoverFor(s.id)
                        go(if (id != null) Screen.NewPin(id, s.back) else s.back)
                    }, onCancel = { go(s.back) })
                    is Screen.NewPin -> person(s.id)?.let { p ->
                        Box(Modifier.fillMaxSize()) {
                            Scrim()
                            PinPad("A new PIN", Color(p.neon), PinMode.Create { act.newPin(p.id, it, s.back) }, {}, { go(s.back) }, who = p)
                        }
                    }
                    is Screen.ShowCode -> RecoveryCodeScreen(s.code, onShow = { go(Screen.ConfirmShow(s)) }, onLeave = { act.leaveCode(s) })
                    is Screen.Manage, is Screen.ConfirmFree, is Screen.ConfirmShow -> Box(Modifier.fillMaxSize()) {
                        Scrim()
                        val back = when (s) {
                            is Screen.Manage -> s.home
                            is Screen.ConfirmFree -> s.offer
                            is Screen.ConfirmShow -> s.offer
                            else -> error("Unexpected caretaker challenge")
                        }
                        // A recovery reset already offers a new code. Avoid nesting another reveal.
                        CompositionLocalProvider(LocalForgotPin provides if (s is Screen.ConfirmShow) null else ({ go(Screen.Recover(null, s)) })) {
                            PinPad(caretakerPinTitle(family), Themes.current.grownUp,
                                PinMode.Enter(allowRest = false) { family.checkGrownUpPin(it) },
                                { act.authorized(s) }, { go(back) })
                        }
                    }
                    is Screen.SettingsPin -> Box(Modifier.fillMaxSize()) {
                        Scrim()
                        CompositionLocalProvider(LocalForgotPin provides { go(Screen.Recover(null, s)) }) {
                            PinPad(caretakerPinTitle(family), Themes.current.grownUp, PinMode.Enter { family.checkGrownUpPin(it) }, { act.openSettings(s) }, { go(s.back) })
                        }
                    }
                    Screen.SupportPin -> Box(Modifier.fillMaxSize()) {
                        Scrim()
                        CompositionLocalProvider(LocalForgotPin provides { go(Screen.Recover(null, Screen.SupportPin)) }) {
                            PinPad(caretakerPinTitle(family), Themes.current.grownUp, PinMode.Enter { family.checkGrownUpPin(it) }, { go(Screen.Support) }, { go(Screen.Settings) })
                        }
                    }
                    Screen.Support -> SupportScreen(onFixLimits = { go(Screen.Finish(back = Screen.Settings)) }, onBack = { go(Screen.Settings) })
                    is Screen.Home -> person(s.id)?.let { p ->
                        val left = if (p.restricted && session.endsAt > 0) ((session.endsAt - System.currentTimeMillis()) / 60_000).coerceAtLeast(0) else null
                        HomeScreen(
                            family, p, apps, repo, clockNow, week, left, note,
                            // The free home screen has no one to name and no one to switch to.
                            showPerson = household,
                            onFolder = { go(Screen.FolderOpen(p.id, it)) },
                            onSwitch = { act.switchPerson() },
                            onSettings = { act.settings(p) },
                            vpnOn = vpnOn.takeIf { vpnApps.isNotEmpty() },
                            onVpn = { vpnApps.singleOrNull()?.let(repo::launch) ?: go(Screen.VpnApps(p.id)) },
                        )
                    }
                    is Screen.FolderOpen -> person(s.id)?.let { p -> FolderScreen(family, p, s.folder, apps, repo) { go(Screen.Home(p.id)) } }
                    is Screen.VpnApps -> person(s.id)?.let { p -> VpnAppsScreen(apps.orEmpty().filter { it.pkg in vpnApps }, repo) { go(Screen.Home(p.id)) } }
                    is Screen.Keep -> {
                        // Installation can complete while this screen remains visible (no onStart).
                        LaunchedEffect(resumed) {
                            while (resumed) { plan.refresh(); delay(1000) }
                        }
                        // Back from Google Play with the key: carry straight on.
                        LaunchedEffect(plan.hasKey) { if (plan.hasKey) go(s.next) }
                        val tally = remember { Tally.get(ctx) }
                        val names = tally.timed.mapNotNull { family.person(it)?.name }.sorted()
                        val choosing = household && standing >= Standing.GRACE
                        KeepHousehold(
                            words = keepWords(standing, household, plan.trialEndsAt, plan.chooseBy, zone),
                            recap = if (household) recapLine(names, tally.sessions, tally.onTime, tally.blocked) else null,
                            onGetKey = { act.getKey() },
                            onGoFree = if (choosing) ({ act.requestFree(s) }) else null,
                            laterLabel = when {
                                household && standing == Standing.OVER -> null
                                household && standing == Standing.GRACE -> "Remind me tomorrow"
                                else -> "Not now"
                            },
                            onLater = if (household && standing == Standing.OVER) null else ({ act.later(s.next) }),
                        )
                    }
                    is Screen.TimeUp -> person(s.id)?.let { p ->
                        LaunchedEffect(Unit) { act.timeUp() }
                        TimeUpScreen(windDown.value, onAddTime = { go(Screen.Start(p.id, extending = true)) }, onDone = { act.switchPerson() })
                    }
                }
            }
            // Time's up is already the calm drawing: it stays as it is until the box turns off.
            AnimatedVisibility(rest != Rest.AWAKE && screen !is Screen.TimeUp, enter = fadeIn(tween(1200)), exit = fadeOut(tween(160))) {
                RestScreen()
            }
            if (family.setupDone && family.people.any { it.restricted } && !guardReady &&
                (screen is Screen.Home || screen is Screen.FolderOpen || screen is Screen.Pick)) {
                Row(Modifier.align(Alignment.BottomCenter).padding(bottom = app.screenporch.tv.ui.Gap.L.u)
                    .clip(app.screenporch.tv.ui.themedCorners(28)).background(Themes.current.panel)
                    .padding(start = app.screenporch.tv.ui.Gap.L.u, end = app.screenporch.tv.ui.Gap.S.u, top = app.screenporch.tv.ui.Gap.S.u, bottom = app.screenporch.tv.ui.Gap.S.u),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(app.screenporch.tv.ui.Gap.L.u)) {
                    Column(Modifier.widthIn(max = 1000.u)) {
                        Words("App limits aren't working", app.screenporch.tv.ui.Size.BODY, Themes.current.ink, bold = true)
                        Words("Apps can stay open after time runs out.", app.screenporch.tv.ui.Size.CAPTION, Themes.current.quiet, lines = 2)
                    }
                    Pill("Fix app limits", onClick = { go(Screen.Finish()) })
                }
            }
        }
    }
}

/** Debug builds only: sample screen time for demo videos, so no real viewing history is shown. */
object DemoWeeks {
    var on by mutableStateOf(false)
    private fun h(hours: Double) = (hours * 3600_000).toLong()
    fun forPerson(p: app.screenporch.tv.data.Person?): Week {
        val byApp = if (p?.restricted == true) mapOf(
            "org.pbskids.video" to h(3.2), "com.google.android.youtube.tvkids" to h(2.1), "com.vectorunit.purple.googleplay" to h(.7),
        ) else mapOf("com.netflix.ninja" to h(4.3), "com.spotify.tv.android" to h(2.0), "com.plexapp.android" to h(1.5))
        val total = byApp.values.sum()
        val shape = listOf(.12, .1, .14, .09, .15, .22, .18)
        return Week(total, byApp, shape.map { (total * it).toLong() })
    }
}

/** The setup screens worth coming back to after a restart (null for everything else). */
private fun spotOf(s: Screen): SetupSpot? = when (s) {
    Screen.People -> SetupSpot.People
    is Screen.PersonSetup -> SetupSpot.Person(s.index, s.page)
    Screen.Layout -> SetupSpot.Layout
    Screen.Folders -> SetupSpot.Folders
    is Screen.Finish -> if (s.back == null) SetupSpot.Finish else null
    else -> null
}
