package app.screenporch.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.core.content.ContextCompat
import app.screenporch.tv.data.AppRepo
import app.screenporch.tv.data.Diag
import app.screenporch.tv.data.Family
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.Person
import app.screenporch.tv.data.Plan
import app.screenporch.tv.data.ScreenTime
import app.screenporch.tv.data.SessionStore
import app.screenporch.tv.data.TvApp
import app.screenporch.tv.data.Week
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
import app.screenporch.tv.ui.PersonAppsStep
import app.screenporch.tv.ui.PickPerson
import app.screenporch.tv.ui.PinStep
import app.screenporch.tv.ui.StartSession
import app.screenporch.tv.ui.SupportScreen
import app.screenporch.tv.ui.TimeUpScreen
import app.screenporch.tv.ui.caretakerPinTitle
import app.screenporch.tv.ui.UnlockPerson
import app.screenporch.tv.ui.WelcomeScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime

sealed interface Screen {
    // first run (and Settings later)
    data object Welcome : Screen
    data object People : Screen
    data class EditPerson(val draft: Person, val isNew: Boolean) : Screen
    data class SetPin(val index: Int) : Screen
    data object Layout : Screen
    data object Folders : Screen
    data class PersonApps(val index: Int) : Screen
    data object Finish : Screen
    // every day
    data object Pick : Screen
    data class Unlock(val id: String) : Screen
    data class Start(val id: String, val extending: Boolean = false) : Screen
    data class Home(val id: String) : Screen
    data class FolderOpen(val id: String, val folder: Folder) : Screen
    data class TimeUp(val id: String) : Screen
    /** Free days over: get the Household Key or keep one profile, then carry on to [next]. */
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
    /** On-device diagnostics summary and offline QR code for support. */
    data object Support : Screen
}

private val Screen.isSetup get() = this is Screen.Welcome || this is Screen.People || this is Screen.EditPerson ||
    this is Screen.SetPin || this is Screen.Layout || this is Screen.Folders || this is Screen.PersonApps || this is Screen.Finish

class MainActivity : ComponentActivity() {
    private lateinit var family: Family
    private lateinit var session: SessionStore
    private lateinit var plan: Plan
    private lateinit var recovery: RecoveryFlow
    private var screen by mutableStateOf<Screen>(Screen.Pick)
    private var note by mutableStateOf<String?>(null)
    private var resumeTick by mutableIntStateOf(0)
    private var debugHour by mutableFloatStateOf(-1f)
    private var lastInput by mutableLongStateOf(SystemClock.elapsedRealtime())
    private var resumed by mutableStateOf(false)

    /** The box went to sleep: whoever was watching is done. */
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!family.setupDone) return
            session.end()
            screen = entry()
        }
    }

    /** Where to land when nothing else says so. */
    private fun entry(): Screen {
        if (!family.setupDone) return Screen.Welcome
        val p = family.person(session.active)
        return when {
            p != null && session.expired() -> Screen.TimeUp(p.id)
            p != null -> Screen.Home(p.id)
            family.people.size == 1 -> pick(family.people.first())
            else -> Screen.Pick
        }
    }

    /** Someone chose themselves on "who's watching?". */
    private fun pick(p: Person): Screen = when {
        p.needsGrownUp -> Screen.Start(p.id)
        family.hasPin(p.id) -> Screen.Unlock(p.id)
        else -> { session.start(p.id, null); Screen.Home(p.id) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Diag.init(this)
        app.screenporch.tv.ui.Themes.load(this)
        family = Family.get(this)
        session = SessionStore.get(this)
        plan = Plan.get(this)
        recovery = RecoveryFlow(family)
        screen = entry()
        readIntent(intent)
        ContextCompat.registerReceiver(this, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)

        val repo = AppRepo(applicationContext)
        val screenTime = ScreenTime(applicationContext)
        val reduced = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

        setContent {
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
                lastInput = lastInput,
                debugHour = debugHour,
                reducedMotion = reduced,
            )
        }
    }

    /** Once the free days are over, a household stops at the Household Key screen on the way to [next]. */
    private fun gate(next: Screen, keepId: String?): Screen =
        if (plan.mustUnlock(family.people.size)) Screen.Keep(next, keepId ?: firstGrownUp()?.id ?: family.people.firstOrNull()?.id) else next

    /** Who stays if the household goes down to one profile: a caretaker with a PIN, else any every-app person. */
    private fun firstGrownUp() = family.people.firstOrNull { it.allApps && family.hasPin(it.id) } ?: family.people.firstOrNull { it.allApps }

    /** What screens can ask the activity to do. */
    inner class Actions {
        // The key screen comes up right after a caretaker's PIN. A household with no caretaker PIN sees it on "who's watching?".
        fun pick(p: Person) {
            val next = this@MainActivity.pick(p)
            screen = if (family.grownUpPinExists) next else gate(next, p.id.takeIf { p.allApps })
        }
        fun unlocked(id: String) {
            session.start(id, null)
            screen = recovery.afterSignIn(id, gate(Screen.Home(id), id.takeIf { family.person(id)?.allApps == true }))
        }
        fun started(id: String, minutes: Int, extending: Boolean) {
            if (extending && session.active == id) session.extend(minutes) else session.start(id, minutes)
            screen = recovery.afterSignIn(id, gate(Screen.Home(id), null))
        }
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
        /** [id] created their PIN in setup: a caretaker is offered a missing recovery code before [next]. */
        fun pinCreated(id: String, next: Screen) { screen = recovery.afterSignIn(id, next) }
        fun revealCode(s: Screen.ShowCode) { screen = recovery.reveal(s) }
        fun leaveCode(s: Screen.ShowCode) { screen = recovery.leave(s) }
        /** Whose PIN the recovery code resets: the caretaker who forgot it, else the first caretaker. */
        fun recoverFor(id: String?) = id?.takeIf { family.person(it)?.allApps == true } ?: firstGrownUp()?.id
        /** A new caretaker PIN after the recovery code: that code is used up, so a fresh one is offered. */
        fun newPin(id: String, pin: String, back: Screen) {
            family.setPin(id, pin)
            Diag.event("pin.recover")
            screen = recovery.afterRecovered(id, back)
        }
        fun keepOnly(id: String) {
            family.keepOnly(id)
            session.end(); session.start(id, null)
            screen = Screen.Home(id)
        }
        fun getKey() {
            val play = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${Plan.KEY_PACKAGE}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { startActivity(play) }.onFailure {
                Diag.fail("launch.market", it)
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${Plan.KEY_PACKAGE}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { webErr -> Diag.fail("launch.market_web", webErr) }
            }
        }
        /** Adding a second profile after the free days needs the key; this asks for it first. */
        fun addPerson(add: () -> Unit) {
            if (plan.mayAddPerson(family.people.size)) add() else screen = Screen.Keep(Screen.People, null)
        }
        fun openSupport() {
            screen = if (family.grownUpPinExists) Screen.SupportPin else Screen.Support
        }
        fun switchPerson() { session.end(); screen = Screen.Pick }
        fun finishSetup() {
            if (!app.screenporch.tv.data.canFinishSetup(family.people.any { it.restricted }, HomeGuard.ready(this@MainActivity))) return
            family.finishSetup(); Diag.event("setup.done"); screen = entry()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        when (intent?.getStringExtra(HomeGuard.EXTRA_REASON)) {
            HomeGuard.REASON_TIME_UP -> session.active?.let { screen = Screen.TimeUp(it) }
            HomeGuard.REASON_SETTINGS -> {
                val back = screen.takeIf { it !is Screen.SettingsPin } ?: entry()
                screen = Screen.SettingsPin(intent.getStringExtra(HomeGuard.EXTRA_PKG) ?: "", intent.getStringExtra(HomeGuard.EXTRA_CLASS), back)
            }
            HomeGuard.REASON_BLOCKED -> {
                val p = family.person(session.active)
                if (p != null) { screen = Screen.Home(p.id); note = "That app isn't on ${p.name}'s list" }
            }
            null -> when (val s = screen) {
                is Screen.FolderOpen -> screen = entry() // Home pressed inside a folder
                // Home on the time's-up drawing: the caretaker's way to "More time for …?" (Back does the same).
                is Screen.TimeUp -> screen = Screen.Start(s.id, extending = true)
                else -> Unit
            }
        }
        if (BuildConfig.DEBUG && intent != null) {
            if (intent.hasExtra("sp_hour")) debugHour = intent.getFloatExtra("sp_hour", -1f)
            when (intent.getStringExtra("sp_screen")) {
                "welcome" -> screen = Screen.Welcome
                "pick" -> screen = Screen.Pick
                "people" -> screen = Screen.People
                "folders" -> screen = Screen.Folders
                "finish" -> screen = Screen.Finish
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
            when (intent.getStringExtra("sp_week")) {
                "demo" -> DemoWeeks.on = true
                "real" -> DemoWeeks.on = false
            }
        }
    }

    override fun onStart() { super.onStart(); plan.refresh(); resumeTick++ }
    override fun onResume() { super.onResume(); lastInput = SystemClock.elapsedRealtime(); resumed = true }
    override fun onPause() { resumed = false; super.onPause() }
    override fun onStop() {
        super.onStop()
        note = null
        (screen as? Screen.ShowCode)?.let { screen = recovery.hide(it) }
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
    lastInput: Long,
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

    val awake by produceState(true, lastInput, resumed) {
        value = resumed
        if (resumed) {
            delay((SETTLE_MS - (SystemClock.elapsedRealtime() - lastInput)).coerceAtLeast(0))
            value = false
        }
    }
    val ctx = LocalContext.current
    val guardReady by produceState(HomeGuard.ready(ctx), resumed) {
        while (resumed) { value = HomeGuard.ready(ctx); delay(1000) }
    }

    val animate = !reducedMotion && awake
    val tick = rememberAmbientTick(animate)

    // Shown at once from the last load, refreshed in the background each time the launcher returns.
    val apps by produceState(appCache, resumeTick) { value = withContext(Dispatchers.IO) { repo.everything() }.also { appCache = it } }
    val activeId = session.active
    val week by produceState<Week?>(null, resumeTick, activeId, clockNow.hour, DemoWeeks.on) {
        value = when {
            activeId == null -> null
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
    val windDown = remember { Animatable(0f) }
    LaunchedEffect(screen is Screen.TimeUp) {
        if (screen is Screen.TimeUp) {
            windDown.snapTo(0f)
            windDown.animateTo(1f, tween(if (reducedMotion) 0 else 16_000, easing = LinearEasing))
        } else windDown.snapTo(0f)
    }
    // Whatever the time of day, the city empties out: most windows switch off, one by one, as everyone heads outside.
    val skyLook = if (screen is Screen.TimeUp) look.copy(lightsOut = .85f * windDown.value) else look
    // Paper and ink by day; once the sky behind the words is dark, plum cards and cream ink.
    val skyDark = look.stops[1].luminance() < .3f
    SideEffect { app.screenporch.tv.ui.Themes.dark = skyDark }

    val sceneLook = SceneLook(Palettes.adultNight, Offset(0f, 0f), 1f - look.night, reducedMotion)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val u = maxWidth.value / 1920f
        CompositionLocalProvider(LocalScene provides sceneLook, LocalSky provides SkyEnv(skyLook, tick, animate), LocalU provides u) {
            val home = screen is Screen.Home || screen is Screen.FolderOpen || screen is Screen.TimeUp
            NeonSky(skyLook, tick, animate, introKey = home, sunRight = !home, plain = screen is Screen.FolderOpen || (screen is Screen.Home && family.layout == "grid"))
            AnimatedContent(targetState = screen, transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(160)) }, label = "screen") { s ->
                fun person(id: String) = family.person(id)
                when (s) {
                    Screen.Welcome -> WelcomeScreen { go(Screen.People) }
                    Screen.People -> PeopleStep(
                        family,
                        onEdit = { go(Screen.EditPerson(it, isNew = false)) },
                        onAdd = { act.addPerson { go(Screen.EditPerson(family.newPerson(), isNew = true)) } },
                        onNext = { go(Screen.SetPin(0)) },
                        onTvSettings = if (family.setupDone) ({ repo.openSettings(Settings.ACTION_SETTINGS) }) else null,
                        onSupport = if (family.setupDone) ({ act.openSupport() }) else null,
                        onBack = if (family.setupDone) ({ act.leaveSettings() }) else null,
                    )
                    is Screen.EditPerson -> EditPersonScreen(family, s.draft, s.isNew) { go(Screen.People) }
                    is Screen.SetPin -> PinStep(
                        family, s.index,
                        onNext = { go(if (s.index + 1 < family.people.size) Screen.SetPin(s.index + 1) else Screen.Layout) },
                        onCreated = { id -> act.pinCreated(id, if (s.index + 1 < family.people.size) Screen.SetPin(s.index + 1) else Screen.Layout) },
                        onBack = { go(if (s.index > 0) Screen.SetPin(s.index - 1) else Screen.People) },
                    )
                    Screen.Layout -> LayoutStep(family, onBack = { go(Screen.People) }) { go(if (it == "folders") Screen.Folders else Screen.PersonApps(0)) }
                    Screen.Folders -> FoldersStep(family, apps, onNext = { go(Screen.PersonApps(0)) }, onGrid = { family.chooseLayout("grid"); go(Screen.PersonApps(0)) }, onBack = { go(Screen.Layout) })
                    is Screen.PersonApps -> PersonAppsStep(
                        family, s.index, apps,
                        onNext = { go(if (s.index + 1 < family.people.size) Screen.PersonApps(s.index + 1) else Screen.Finish) },
                        onBack = { go(if (s.index > 0) Screen.PersonApps(s.index - 1) else Screen.Layout) },
                    )
                    Screen.Finish -> FinishStep(repo, screenTime, resumeTick, onBack = { if (family.setupDone) act.leaveSettings() else go(Screen.PersonApps((family.people.size - 1).coerceAtLeast(0))) }) { act.finishSetup() }

                    Screen.Pick -> PickPerson(family, clockNow) { act.pick(it) }
                    is Screen.Unlock -> person(s.id)?.let { p ->
                        CompositionLocalProvider(LocalForgotPin provides { go(Screen.Recover(p.id, s)) }) {
                            UnlockPerson(p, family, { act.unlocked(p.id) }, { go(Screen.Pick) })
                        }
                    }
                    is Screen.Start -> person(s.id)?.let { p ->
                        CompositionLocalProvider(LocalForgotPin provides { go(Screen.Recover(null, s)) }) {
                            StartSession(p, family, s.extending, onStart = { act.started(p.id, it, s.extending) }, onCancel = {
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
                            Box(Modifier.align(Alignment.Center)) {
                                PinPad("New PIN for ${p.name}", Color(p.neon), PinMode.Create { act.newPin(p.id, it, s.back) }, {}, { go(s.back) }, titleSize = 72)
                            }
                        }
                    }
                    is Screen.ShowCode -> RecoveryCodeScreen(s.code, onShow = { act.revealCode(s) }, onLeave = { act.leaveCode(s) })
                    is Screen.SettingsPin -> Box(Modifier.fillMaxSize()) {
                        Scrim()
                        Column(Modifier.align(Alignment.TopCenter).padding(top = 120.u), horizontalAlignment = Alignment.CenterHorizontally) {
                            CompositionLocalProvider(LocalForgotPin provides { go(Screen.Recover(null, s)) }) {
                                PinPad(caretakerPinTitle(family), Themes.current.grownUp, PinMode.Enter { family.checkGrownUpPin(it) }, { act.openSettings(s) }, { go(s.back) }, titleSize = 72)
                            }
                        }
                    }
                    Screen.SupportPin -> Box(Modifier.fillMaxSize()) {
                        Scrim()
                        Column(Modifier.align(Alignment.TopCenter).padding(top = 120.u), horizontalAlignment = Alignment.CenterHorizontally) {
                            CompositionLocalProvider(LocalForgotPin provides { go(Screen.Recover(null, Screen.SupportPin)) }) {
                                PinPad(caretakerPinTitle(family), Themes.current.grownUp, PinMode.Enter { family.checkGrownUpPin(it) }, { go(Screen.Support) }, { go(Screen.People) }, titleSize = 72)
                            }
                        }
                    }
                    Screen.Support -> SupportScreen(onFixLimits = { go(Screen.Finish) }, onBack = { go(Screen.People) })
                    is Screen.Home -> person(s.id)?.let { p ->
                        val left = if (p.restricted && session.endsAt > 0) ((session.endsAt - System.currentTimeMillis()) / 60_000).coerceAtLeast(0) else null
                        HomeScreen(
                            family, p, apps, repo, clockNow, week, left, note,
                            onFolder = { go(Screen.FolderOpen(p.id, it)) },
                            onSwitch = { act.switchPerson() },
                            onSettings = { go(Screen.People) },
                        )
                    }
                    is Screen.FolderOpen -> person(s.id)?.let { p -> FolderScreen(family, p, s.folder, apps, repo) { go(Screen.Home(p.id)) } }
                    is Screen.Keep -> {
                        // Installation can complete while this screen remains visible (no onStart).
                        LaunchedEffect(resumed) {
                            while (resumed) { plan.refresh(); delay(1000) }
                        }
                        // Back from Google Play with the key: carry straight on.
                        LaunchedEffect(plan.hasKey) { if (plan.hasKey) go(s.next) }
                        val household = family.people.size > 1
                        KeepHousehold(
                            keepName = family.person(s.keepId)?.name,
                            household = household,
                            onGetKey = { act.getKey() },
                            onKeepOnly = { s.keepId?.let { act.keepOnly(it) } },
                            onNotNow = if (household) null else ({ go(s.next) }),
                        )
                    }
                    is Screen.TimeUp -> person(s.id)?.let { p ->
                        TimeUpScreen(windDown.value, onAddTime = { go(Screen.Start(p.id, extending = true)) }, onDone = { act.switchPerson() })
                    }
                }
            }
            if (family.setupDone && family.people.any { it.restricted } && !guardReady &&
                (screen is Screen.Home || screen is Screen.FolderOpen || screen is Screen.Pick)) {
                Row(Modifier.align(Alignment.BottomCenter).padding(24.u)
                    .background(Themes.current.panel).padding(horizontal = 32.u, vertical = 16.u),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.u)) {
                    Column(Modifier.widthIn(max = 1000.u)) {
                        Words("App limits aren't working", 30, Themes.current.ink, bold = true)
                        Words("Apps can stay open after time runs out.", 28, Themes.current.quiet, lines = 2)
                    }
                    Pill("Fix app limits", onClick = { go(Screen.Finish) })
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
