package app.screenporch.tv

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import app.screenporch.tv.data.Person
import app.screenporch.tv.data.SessionStore
import app.screenporch.tv.data.Verdict
import app.screenporch.tv.data.limitsHold
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What a caretaker opened doesn't stay open for the next person, and limits always have a PIN behind them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CaretakerLockTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val home = Screen.Home("sam")
    private val sam = Person("sam", "Sam")
    private val leo = Person("leo", "Leo", allApps = false)
    private fun locked(s: Screen) = s.lockedUp { home }

    @Test fun householdSettingsCloseWhenLeft() {
        listOf(
            Screen.Settings, Screen.PersonSettings("leo"), Screen.PersonPin("sam"), Screen.SettingsFolders,
            Screen.PinFree, Screen.Support, Screen.EditPerson(leo, isNew = false, inSetup = false),
        ).forEach { assertEquals("$it", home, locked(it)) }
    }

    @Test fun nothingLeftOpenLeadsBackIntoSettings() {
        assertEquals(Screen.Finish(back = home), locked(Screen.Finish(back = Screen.Settings)))
        assertEquals(Screen.Keep(home, "sam"), locked(Screen.Keep(Screen.Settings, "sam")))
        assertEquals(Screen.ShowCode("sam", home), locked(Screen.ShowCode("sam", Screen.PersonSettings("sam"))))
        assertEquals(Screen.SettingsPin("p", null, home), locked(Screen.SettingsPin("p", null, Screen.PinFree)))
        assertEquals(Screen.Unlock("sam"), locked(Screen.NewPin("sam", Screen.Unlock("sam"))))
    }

    @Test fun everydayAndSetupScreensStay() {
        listOf(Screen.Pick, home, Screen.Start("leo"), Screen.Unlock("sam"), Screen.Finish(), Screen.EditPerson(leo, isNew = true), Screen.TimeUp("leo"))
            .forEach { assertEquals(it, locked(it)) }
    }

    @Test fun aSessionEndsWhenTheBoxRestarts() {
        fun boot(n: Int) = Settings.Global.putInt(ctx.contentResolver, Settings.Global.BOOT_COUNT, n)
        boot(7)
        SessionStore(ctx).start("sam", null)
        assertEquals("the app restarting changes nothing", "sam", SessionStore(ctx).active)
        boot(8)
        assertNull(SessionStore(ctx).active)
        assertNull("and it stays ended", SessionStore(ctx).active)
    }

    @Test fun limitsNeedACaretakerPin() {
        assertTrue(limitsHold(listOf(sam)) { false })
        assertFalse(limitsHold(listOf(sam, leo)) { false })
        assertFalse("a kid's own PIN isn't enough", limitsHold(listOf(sam, leo)) { it == "leo" })
        assertTrue(limitsHold(listOf(sam, leo)) { it == "sam" })
        assertFalse("nobody to be the caretaker", limitsHold(listOf(leo)) { true })
    }

    @Test fun quickPanelFollowsTheSettingsRule() {
        assertTrue(HomeGuard.isQuickPanel("com.google.android.apps.tv.launcherx.dashboard.DashboardHandler"))
        assertTrue(HomeGuard.isQuickPanel("com.google.android.apps.tv.launcherx.dashboard.DashboardActivity"))
        assertFalse(HomeGuard.isQuickPanel("com.google.android.apps.tv.launcherx.coreservices.bootmode.DispatchActivity"))
        assertFalse(HomeGuard.isQuickPanel(null))
        for (v in listOf(Verdict.ASK_WHO, Verdict.BLOCKED, Verdict.TIME_UP)) assertTrue(HomeGuard.asksForPanelPin(v, passValid = false, grownUpPinExists = true))
        assertFalse("caretakers keep it", HomeGuard.asksForPanelPin(Verdict.ALLOW, false, true))
        assertFalse("a PIN was just typed", HomeGuard.asksForPanelPin(Verdict.BLOCKED, passValid = true, grownUpPinExists = true))
        assertFalse("PIN-free hours, or nobody to ask", HomeGuard.asksForPanelPin(Verdict.BLOCKED, false, grownUpPinExists = false))
    }

    @Test fun googlesAppsPageIsOnlyForPeopleWithEveryApp() {
        val apps = "com.google.android.apps.tv.launcherx.guide.home.moreapps.ui.FullscreenAppsActivity"
        assertTrue(HomeGuard.browsesStockHome(apps, Verdict.ASK_WHO))
        assertTrue(HomeGuard.browsesStockHome(apps, Verdict.BLOCKED))
        assertFalse(HomeGuard.browsesStockHome(apps, Verdict.ALLOW))
        assertFalse("the quick panel has its own rule", HomeGuard.browsesStockHome("com.google.android.apps.tv.launcherx.dashboard.DashboardHandler", Verdict.ASK_WHO))
        assertFalse(HomeGuard.browsesStockHome(null, Verdict.ASK_WHO))
    }

    @Test fun onlyTheGuardCanSendTheGuardsMessages() {
        val forged = Intent().putExtra(HomeGuard.EXTRA_REASON, HomeGuard.REASON_SETTINGS)
        assertFalse(HomeGuard.sent(forged))
        assertFalse(HomeGuard.sent(forged.putExtra("sender", "guess")))
    }
}
