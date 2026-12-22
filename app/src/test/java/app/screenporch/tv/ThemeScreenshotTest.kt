package app.screenporch.tv

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.screenporch.tv.data.AppRepo
import app.screenporch.tv.data.Family
import app.screenporch.tv.data.Person
import app.screenporch.tv.data.PersonPage
import app.screenporch.tv.ui.PersonSetupStep
import app.screenporch.tv.data.TvApp
import app.screenporch.tv.data.Week
import app.screenporch.tv.sky.LocalSky
import app.screenporch.tv.sky.NeonSky
import app.screenporch.tv.sky.Palettes
import app.screenporch.tv.sky.SceneLook
import app.screenporch.tv.sky.Skies
import app.screenporch.tv.sky.SkyEnv
import app.screenporch.tv.ui.Avatar
import app.screenporch.tv.ui.CalmScene
import app.screenporch.tv.ui.DrawnScene
import app.screenporch.tv.sky.LocalScene
import app.screenporch.tv.ui.FocusBox
import app.screenporch.tv.ui.HomeScreen
import app.screenporch.tv.ui.INK
import app.screenporch.tv.ui.LocalU
import app.screenporch.tv.ui.PINK
import app.screenporch.tv.ui.Pill
import app.screenporch.tv.ui.PinMode
import app.screenporch.tv.ui.PinPad
import app.screenporch.tv.ui.RequestInitialFocus
import app.screenporch.tv.ui.ScreenTimePanel
import app.screenporch.tv.ui.Scrim
import app.screenporch.tv.ui.Theme
import app.screenporch.tv.ui.Themes
import app.screenporch.tv.ui.Words
import app.screenporch.tv.ui.FolderScreen
import app.screenporch.tv.ui.LocalForgotPin
import app.screenporch.tv.ui.PickPerson
import app.screenporch.tv.ui.KeepHousehold
import app.screenporch.tv.ui.keepWords
import app.screenporch.tv.data.Standing
import app.screenporch.tv.ui.PeopleStep
import app.screenporch.tv.ui.VpnAppsScreen
import app.screenporch.tv.ui.WelcomeScreen
import app.screenporch.tv.ui.LayoutStep
import app.screenporch.tv.ui.LocalSetupSteps
import app.screenporch.tv.ui.SettingsScreen
import app.screenporch.tv.ui.PersonSettingsScreen
import app.screenporch.tv.ui.RecoveryCodeScreen
import app.screenporch.tv.ui.StartSession
import app.screenporch.tv.ui.TimeUpScreen
import app.screenporch.tv.ui.RestScreen
import app.screenporch.tv.ui.caretakerPinTitle
import app.screenporch.tv.data.Folder
import androidx.compose.runtime.CompositionLocalProvider
import app.screenporch.tv.ui.u
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-television-mdpi-notouch-dpad")
class ThemeScreenshotTest(
    private val variant: String,
    private val baseTheme: Theme,
    private val dark: Boolean,
    private val isNightScene: Boolean,
) {
    @get:Rule
    val composeRule = createComposeRule()

    private val fixedNow = ZonedDateTime.of(2026, 6, 10, 19, 30, 0, 0, ZoneId.of("UTC"))
    private val trialEnd = ZonedDateTime.of(2027, 1, 4, 12, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
    private val samplePerson = Person(id = "maya", name = "Maya", avatar = 0, color = 0, allApps = true)
    private val sampleApps = listOf(
        TvApp("com.netflix.ninja", "Netflix", null, null, ApplicationInfo.CATEGORY_VIDEO, false),
        TvApp("com.spotify.tv.android", "Spotify", null, null, ApplicationInfo.CATEGORY_AUDIO, false),
        TvApp("com.example.game", "Blocks", null, null, ApplicationInfo.CATEGORY_GAME, true),
        TvApp("com.example.tools", "Files", null, null, ApplicationInfo.CATEGORY_PRODUCTIVITY, false),
    )
    private val sampleWeek = Week(
        total = (4 * 60 + 25) * 60_000L,
        byApp = mapOf(
            "com.netflix.ninja" to 150 * 60_000L,
            "com.spotify.tv.android" to 75 * 60_000L,
            "com.example.game" to 40 * 60_000L,
        ),
        byDay = listOf(45L, 60L, 35L, 80L, 25L, 20L, 0L).map { it * 60_000L },
    )

    @Before
    fun setUp() {
        Themes.dark = dark
        Themes.select(baseTheme)
    }

    @After
    fun tearDown() {
        Themes.dark = false
        Themes.select(Themes.porchDay)
    }

    private fun snapshot(name: String) {
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/${variant}_${name}.png")
    }

    @Composable
    private fun ThemedStage(
        sunRight: Boolean = false,
        withSky: Boolean = true,
        plain: Boolean = false,
        content: @Composable BoxScope.() -> Unit,
    ) {
        val look = if (isNightScene) Skies.night else Skies.day
        val tick = remember { mutableLongStateOf(0L) }
        val skyEnv = remember(look) { SkyEnv(look, tick, animate = false) }
        val sceneLook = remember(isNightScene) {
            SceneLook(
                palette = if (isNightScene) Palettes.adultNight else Palettes.adultDay,
                lightPx = Offset(150f, 90f),
                daylight = if (isNightScene) 0f else 1f,
                reducedMotion = true,
            )
        }
        CompositionLocalProvider(
            LocalU provides 0.5f,
            LocalSky provides skyEnv,
            LocalScene provides sceneLook,
        ) {
            Box(Modifier.fillMaxSize()) {
                if (withSky) {
                    NeonSky(look, tick, animate = false, introKey = null, sunRight = sunRight, plain = plain)
                }
                content()
            }
        }
    }

    @Test
    fun homeWithFolders() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { Family.get(ctx) }
            val repo = remember { AppRepo(ctx) }
            ThemedStage {
                HomeScreen(
                    family = family,
                    p = samplePerson,
                    apps = sampleApps,
                    repo = repo,
                    now = fixedNow,
                    week = sampleWeek,
                    minutesLeft = 15L,
                    note = null,
                    onFolder = {},
                    onSwitch = {},
                    onSettings = {},
                )
            }
        }
        snapshot("home_folders")
    }

    @Test
    fun homeScreenTimePanel() {
        composeRule.setContent {
            ThemedStage {
                val rank = Themes.current.renderer.screenTimeRankColors(samplePerson)
                val groups = listOf(
                    Triple("Netflix", 150 * 60_000L, rank[0]),
                    Triple("Spotify", 75 * 60_000L, rank[1]),
                    Triple("Blocks", 40 * 60_000L, rank[2]),
                )
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ScreenTimePanel(samplePerson, sampleWeek, groups, fixedNow)
                }
            }
        }
        snapshot("home_screentime")
    }

    private fun focusAndSettle(fr: FocusRequester, inputMode: InputModeManager, focusedText: String) {
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            inputMode.requestInputMode(InputMode.Keyboard)
            fr.requestFocus()
        }
        composeRule.mainClock.advanceTimeBy(600)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(focusedText, ignoreCase = true).assertIsFocused()
    }

    @Test
    fun focusBoxFocusedAndUnfocused() {
        lateinit var fr: FocusRequester
        lateinit var inputMode: InputModeManager
        composeRule.setContent {
            fr = remember { FocusRequester() }
            inputMode = LocalInputModeManager.current
            ThemedStage {
                Scrim()
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(72.u),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FocusBox(Color(samplePerson.neon), Modifier.size(300.u, 340.u), fr = fr, onClick = {}) { f ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.u)) {
                            Avatar(samplePerson, 160.u, if (f) 1f else .65f)
                            Words("Focused", 36, INK, neonFace = true)
                        }
                    }
                    FocusBox(Color(samplePerson.neon), Modifier.size(300.u, 340.u), onClick = {}) { f ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.u)) {
                            Avatar(samplePerson, 160.u, if (f) 1f else .65f)
                            Words("Unfocused", 36, INK, neonFace = true)
                        }
                    }
                }
            }
        }
        focusAndSettle(fr, inputMode, "Focused")
        snapshot("focusbox")
    }

    @Test
    fun pillFocusedAndUnfocused() {
        lateinit var fr: FocusRequester
        lateinit var inputMode: InputModeManager
        composeRule.setContent {
            fr = remember { FocusRequester() }
            inputMode = LocalInputModeManager.current
            ThemedStage {
                Scrim()
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(48.u),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Pill("Focused", color = PINK, fr = fr, strong = true, onClick = {})
                    Pill("Unfocused", color = PINK, strong = true, onClick = {})
                    Pill("Secondary", color = PINK, strong = false, onClick = {})
                }
            }
        }
        focusAndSettle(fr, inputMode, "Focused")
        snapshot("pill")
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun pinPad() {
        composeRule.setContent {
            ThemedStage(sunRight = true) {
                Scrim()
                Box(Modifier.fillMaxSize()) {
                    PinPad(
                        title = "Enter PIN",
                        color = Color(samplePerson.neon),
                        mode = PinMode.Enter { false },
                        onSuccess = {},
                        onCancel = {},
                        takeFocus = true,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        // Enter 2 digits so both filled and hollow dots show in the snapshot.
        composeRule.onRoot().performKeyInput {
            pressKey(Key.One)
            pressKey(Key.Two)
        }
        snapshot("pin_pad")
    }

    @Test
    fun timeUpScene() {
        composeRule.setContent {
            ThemedStage(withSky = false) {
                // ThemedStage sets reduced motion, so the scene holds its still first frame.
                DrawnScene(show = 1f, scene = if (isNightScene) CalmScene.NIGHT else CalmScene.DAY)
            }
        }
        snapshot("time_up")
    }

    @Test
    fun timeUpSunsetScene() {
        composeRule.setContent {
            ThemedStage(withSky = false) {
                DrawnScene(show = 1f, scene = CalmScene.SUNSET)
            }
        }
        snapshot("time_up_sunset")
    }

    /** Sam is a caretaker (every app, PIN), Jo has every app but no PIN, Leo is a kid. */
    private fun demoFamily(ctx: android.content.Context) = Family.get(ctx).apply { seedDemo(emptySet()) }

    @Test
    fun whoIsWatching() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { demoFamily(ctx) }
            ThemedStage(sunRight = true) { PickPerson(family, fixedNow) {} }
        }
        snapshot("who_watching")
    }

    @Test
    fun caretakerPin() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { demoFamily(ctx) }
            ThemedStage(sunRight = true) {
                Scrim()
                Box(Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalForgotPin provides {}) {
                        PinPad(caretakerPinTitle(family), Themes.current.grownUp, PinMode.Enter { false }, {}, {})
                    }
                }
            }
        }
        snapshot("pin_caretaker")
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun caretakerPinAfterWrongTries() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { demoFamily(ctx).also { it.passed("pin") } }
            ThemedStage(sunRight = true) {
                Scrim()
                                    CompositionLocalProvider(LocalForgotPin provides {}) {
                        PinPad(caretakerPinTitle(family), Themes.current.grownUp, PinMode.Enter { false }, {}, {})
                    }
            }
        }
        composeRule.waitForIdle()
        repeat(3) {
            composeRule.onRoot().performKeyInput { repeat(4) { pressKey(Key.Nine) } }
            composeRule.mainClock.advanceTimeBy(1_000)
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText("Forgot PIN?").assertExists()
        snapshot("pin_forgot")
    }

    @Test
    fun startSession() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { demoFamily(ctx) }
            ThemedStage(sunRight = true) { StartSession(family.people.last(), family, extending = false, onStart = {}, onCancel = {}) }
        }
        snapshot("start_session")
    }

    /** The recovery code starts hidden behind a "look away" prompt. */
    @Test
    fun recoveryCodePrompt() {
        composeRule.setContent {
            ThemedStage(sunRight = true) { RecoveryCodeScreen(code = null, onShow = {}, onLeave = {}) }
        }
        snapshot("recovery_prompt")
    }

    /** After "Show recovery code": the code and "I've saved it". */
    @Test
    fun recoveryCodeShown() {
        composeRule.setContent {
            ThemedStage(sunRight = true) { RecoveryCodeScreen(code = "12345678", onShow = {}, onLeave = {}) }
        }
        snapshot("recovery_shown")
    }

    @Test
    fun folderPage() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { Family.get(ctx) }
            val repo = remember { AppRepo(ctx) }
            ThemedStage(plain = true) { FolderScreen(family, samplePerson, Folder.WATCH, sampleApps, repo) {} }
        }
        snapshot("folder")
    }

    @Test
    fun timeUpScreen() {
        composeRule.setContent {
            ThemedStage(withSky = false) { TimeUpScreen(show = 1f, onAddTime = {}, onDone = {}) }
        }
        snapshot("time_up_screen")
    }

    @Test
    fun restScreen() {
        composeRule.setContent {
            ThemedStage { RestScreen() }
        }
        snapshot("rest")
    }

    @Test
    fun householdKey() {
        composeRule.setContent {
            ThemedStage(plain = true) {
                KeepHousehold(
                    words = keepWords(Standing.GRACE, household = true, trialEndsAt = trialEnd, chooseBy = trialEnd + 7 * 86_400_000L, zone = ZoneId.of("UTC")),
                    recap = "So far, Screen Porch has timed 74 sessions for Leo and Maya, ended 61 on time and stopped 9 apps that weren't on someone's list.",
                    onGetKey = {},
                    onGoFree = {},
                    laterLabel = "Remind me tomorrow",
                    onLater = {},
                )
            }
        }
        snapshot("household_key")
    }

    @Test
    fun freeHomeScreen() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { Family.get(ctx).apply { seedSolo() } }
            val repo = remember { AppRepo(ctx) }
            ThemedStage {
                HomeScreen(family, family.people.first(), sampleApps, repo, fixedNow, week = null, minutesLeft = null, note = null,
                    onFolder = {}, onSwitch = {}, onSettings = {}, showPerson = false)
            }
        }
        snapshot("home_free")
    }

    private fun vpnHome(on: Boolean, name: String) {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { demoFamily(ctx) }
            val repo = remember { AppRepo(ctx) }
            ThemedStage {
                HomeScreen(family, family.people.first(), sampleApps, repo, fixedNow, week = null, minutesLeft = null, note = null,
                    onFolder = {}, onSwitch = {}, onSettings = {}, vpnOn = on)
            }
        }
        snapshot(name)
    }

    @Test fun homeWithVpnOn() = vpnHome(true, "home_vpn_on")

    @Test fun choosingAVpn() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val repo = remember { AppRepo(ctx) }
            ThemedStage {
                VpnAppsScreen(listOf("Proton VPN", "WireGuard").map { TvApp("vpn.$it", it, null, null, ApplicationInfo.CATEGORY_UNDEFINED, false) }, repo) {}
            }
        }
        snapshot("vpn_apps")
    }

    @Test fun homeWithVpnOff() = vpnHome(false, "home_vpn_off")

    /** One page of a kid's setup, on the demo family's first kid. */
    private fun wizardPage(page: PersonPage, name: String, plain: Boolean = false, noPins: Boolean = false) {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { demoFamily(ctx).also { f -> if (noPins) f.people.forEach { f.clearPin(it.id) } } }
            val kid = family.people.indexOfFirst { it.restricted }
            ThemedStage(sunRight = true, plain = plain) {
                CompositionLocalProvider(LocalSetupSteps provides listOf(1, 2, 3, 4, 6)) {
                    PersonSetupStep(family, kid, page, sampleApps, onPage = {}, onNext = {}, onBack = {})
                }
            }
        }
        snapshot(name)
    }

    @Test fun wizardKind() = wizardPage(PersonPage.KIND, "wizard_kind")
    @Test fun wizardApps() = wizardPage(PersonPage.APPS, "wizard_apps", plain = true)
    @Test fun wizardStart() = wizardPage(PersonPage.START, "wizard_start")
    @Test fun wizardLength() = wizardPage(PersonPage.LENGTH, "wizard_length")
    @Test fun wizardPin() = wizardPage(PersonPage.PIN, "wizard_pin", noPins = true)
    @Test fun wizardCaretakerPin() = wizardPage(PersonPage.CARETAKER_PIN, "wizard_caretaker_pin", noPins = true)

    @Test
    fun welcomeChoice() {
        composeRule.setContent {
            ThemedStage(sunRight = true) { WelcomeScreen("Free until January 4", onHousehold = {}, onHomeOnly = {}) }
        }
        snapshot("welcome")
    }

    @Test
    fun homeOnlyLayoutStep() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { Family.get(ctx) }
            ThemedStage(sunRight = true) {
                CompositionLocalProvider(LocalSetupSteps provides listOf(3, 4, 6)) { LayoutStep(family) {} }
            }
        }
        snapshot("layout_home_only")
    }

    @Test
    fun whoIsWatchingFreeMonth() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { demoFamily(ctx) }
            ThemedStage(sunRight = true) { PickPerson(family, fixedNow, "Your household is free for 5 more days.") {} }
        }
        snapshot("who_watching_free_month")
    }

    @Test
    fun settingsFreeMonth() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { demoFamily(ctx) }
            ThemedStage(sunRight = true, plain = true) {
                SettingsScreen(family, tvReady = true, keyStatus = "Free until January 4", onPerson = {}, onAdd = {}, onFolders = {},
                    onTv = {}, onSupport = {}, onHouseholdKey = {}, onBack = {})
            }
        }
        snapshot("settings_free_month")
    }

    @Test
    fun pinFreeHours() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { demoFamily(ctx).also { it.savePinFree(app.screenporch.tv.data.PinFree(21 * 60, 6 * 60)) } }
            ThemedStage(sunRight = true, plain = true) { app.screenporch.tv.ui.PinFreeScreen(family, onBack = {}) }
        }
        snapshot("pin_free_hours")
    }

    @Test
    fun personSettings() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { demoFamily(ctx) }
            val leo = family.people.first { it.restricted }.copy(apps = setOf("com.netflix.ninja", "com.example.game")).also { family.upsert(it) }
            ThemedStage(sunRight = true, plain = true) {
                PersonSettingsScreen(family, leo, sampleApps, householdOpen = true, onEdit = {}, onPin = {}, onRemove = {}, onNeedKey = {}, onBack = {})
            }
        }
        snapshot("person_settings")
    }

    @Test
    fun setupFreeMonth() {
        composeRule.setContent {
            val ctx = LocalContext.current
            val family = remember { demoFamily(ctx) }
            ThemedStage(sunRight = true) {
                PeopleStep(family, onEdit = {}, onAdd = {}, onNext = {},
                    freeNote = "Profiles for everyone are free until January 4. After that, one profile stays free, or the Household Key keeps everyone: one purchase, no subscription.")
            }
        }
        snapshot("setup_free_month")
    }

    @Test
    fun headsUpBadge() {
        composeRule.setContent {
            val theme = Themes.current
            Box(
                Modifier.fillMaxSize().background(Color(0xFF20242C)),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { ctx -> createHeadsUpBadge(ctx, "5 minutes left", theme) },
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
        snapshot("headsup_badge")
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants(): List<Array<Any>> = listOf(
            arrayOf("porch_day", Themes.porchDay, false, false),
            arrayOf("porch_night", Themes.porchDay, true, true),
            arrayOf("city", Themes.city, false, true),
            arrayOf("pixel", Themes.pixel, false, true),
        )
    }
}
