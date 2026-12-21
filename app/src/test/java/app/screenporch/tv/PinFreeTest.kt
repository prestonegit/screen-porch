package app.screenporch.tv

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import app.screenporch.tv.data.Family
import app.screenporch.tv.data.PinFree
import app.screenporch.tv.sky.LocalSky
import app.screenporch.tv.sky.Skies
import app.screenporch.tv.sky.SkyEnv
import app.screenporch.tv.ui.LocalU
import app.screenporch.tv.ui.PinMode
import app.screenporch.tv.ui.PinPad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** PIN-free hours: viewing may skip a PIN, caretaker approval may not. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-television-mdpi-notouch-dpad")
class PinFreeTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    // Family is one per process: leave PINs asked for, or later tests' PIN screens would open by themselves.
    @After fun pinsBack() = Family.get(ApplicationProvider.getApplicationContext()).savePinFree(PinFree.STARTING)

    private fun at(h: Int, m: Int = 0) = h * 60 + m
    private val night = PinFree(at(21), at(6))

    @Test fun aWindowAcrossMidnightCoversTheNightOnly() {
        assertTrue(night.covers(at(21)))
        assertTrue(night.covers(at(23, 30)))
        assertTrue(night.covers(at(0)))
        assertTrue(night.covers(at(5, 59)))
        assertFalse(night.covers(at(6)))
        assertFalse(night.covers(at(12)))
        assertFalse(night.covers(at(20, 59)))
    }

    @Test fun aDaytimeWindowCoversTheDayOnly() {
        val day = PinFree(at(9), at(18))
        assertTrue(day.covers(at(9)))
        assertTrue(day.covers(at(17, 59)))
        assertFalse(day.covers(at(18)))
        assertFalse(day.covers(at(3)))
    }

    @Test fun switchedOffOrEmptyCoversNothing() {
        assertFalse(night.copy(on = false).covers(at(23)))
        assertFalse(PinFree(at(9), at(9)).covers(at(9)))
    }

    @Test fun itStartsSwitchedOff() = assertFalse(PinFree.STARTING.on)

    @Test fun timesStepByHalfHoursAndWrapAroundMidnight() {
        assertEquals(at(21, 30), PinFree.nudge(at(21), 1))
        assertEquals(at(0), PinFree.nudge(at(23, 30), 1))
        assertEquals(at(23, 30), PinFree.nudge(at(0), -1))
    }

    @Test fun clockReadsLikeAClock() {
        assertEquals("9:00 pm", PinFree.clock(at(21), h24 = false))
        assertEquals("12:30 am", PinFree.clock(at(0, 30), h24 = false))
        assertEquals("12:00 pm", PinFree.clock(at(12), h24 = false))
        assertEquals("21:00", PinFree.clock(at(21), h24 = true))
    }

    @Test fun itSurvivesBeingSavedAndReadBack() {
        assertEquals(night, PinFree.decode(night.encode()))
        assertEquals(night.copy(on = false), PinFree.decode(night.copy(on = false).encode()))
        assertNull(PinFree.decode("garbage"))
        assertNull(PinFree.decode("1500:10:1"))
    }

    @Test fun theHouseholdRestsItsPinsOnlyInsideTheWindow() {
        val family = Family.get(ApplicationProvider.getApplicationContext())
        family.savePinFree(night)
        assertTrue(family.pinsResting(at(22)))
        assertFalse(family.pinsResting(at(15)))
        family.savePinFree(night.copy(on = false))
        assertFalse(family.pinsResting(at(22)))
    }

    private fun pad(mode: PinMode, onSuccess: () -> Unit) = rule.setContent {
        val tick = remember { mutableLongStateOf(0L) }
        CompositionLocalProvider(LocalU provides .5f, LocalSky provides remember { SkyEnv(Skies.night, tick, animate = false) }) {
            PinPad("Enter PIN", androidx.compose.ui.graphics.Color.White, mode, onSuccess, onCancel = {})
        }
    }

    @Test fun duringTheWindowAPinScreenLetsYouStraightIn() {
        val family = Family.get(ApplicationProvider.getApplicationContext())
        family.savePinFree(PinFree(0, PinFree.DAY - PinFree.STEP)) // all day but the last half hour
        val always = PinFree.nowMinute() < PinFree.DAY - PinFree.STEP
        var passed = 0
        pad(PinMode.Enter { false }) { passed++ }
        rule.waitForIdle()
        assertEquals(if (always) 1 else 0, passed)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun caretakerApprovalIsNeverSkipped() {
        val family = Family.get(ApplicationProvider.getApplicationContext())
        val now = PinFree.nowMinute()
        family.savePinFree(PinFree((now + PinFree.DAY - 60) % PinFree.DAY, (now + 60) % PinFree.DAY))
        assertTrue(family.pinsResting())
        var passed = 0
        family.passed("pin")
        pad(PinMode.Enter(allowRest = false) { it == "1236" }) { passed++ }
        rule.waitForIdle()
        assertEquals(0, passed)
        rule.onRoot().performKeyInput { repeat(4) { pressKey(Key.DirectionLeft) } }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("That didn’t match. Try again.").assertExists()
        assertEquals(0, passed)
        rule.onRoot().performKeyInput {
            pressKey(Key.DirectionLeft)
            pressKey(Key.DirectionCenter)
            pressKey(Key.DirectionRight)
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionRight)
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        assertEquals(1, passed)
    }

    @Test fun theRecoveryCodeIsNeverSkipped() {
        val family = Family.get(ApplicationProvider.getApplicationContext())
        family.savePinFree(PinFree(0, PinFree.DAY - PinFree.STEP))
        var passed = 0
        pad(PinMode.Enter("recovery") { false }) { passed++ }
        rule.waitForIdle()
        assertEquals(0, passed)
    }
}
