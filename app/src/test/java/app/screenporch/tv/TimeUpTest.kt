package app.screenporch.tv

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import app.screenporch.tv.ui.TimeUpScreen
import app.screenporch.tv.ui.LocalU
import app.screenporch.tv.sky.LocalSky
import app.screenporch.tv.sky.SkyEnv
import app.screenporch.tv.sky.Skies
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The time's-up drawing has no buttons: Back takes a caretaker to "More time for …?", OK ends the session. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-television-mdpi-notouch-dpad")
class TimeUpTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun backAsksForMoreTimeAndOkEndsTheSession() {
        var addTime = 0
        var done = 0
        rule.setContent {
            val tick = remember { mutableLongStateOf(0L) }
            CompositionLocalProvider(LocalU provides .5f, LocalSky provides remember { SkyEnv(Skies.day, tick, animate = false) }) {
                TimeUpScreen(show = 1f, onAddTime = { addTime++ }, onDone = { done++ })
            }
        }
        rule.onAllNodesWithText("Add more time").assertCountEquals(0)

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(1, addTime)
        assertEquals(0, done)

        rule.onNodeWithText("Time for a break", useUnmergedTree = true).assertExists()
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Time for a break. Press OK to choose a profile.")).performClick()
        assertEquals(1, done)
    }
}
