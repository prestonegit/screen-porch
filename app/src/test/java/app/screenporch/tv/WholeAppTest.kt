package app.screenporch.tv

import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.screenporch.tv.data.Family
import app.screenporch.tv.data.SessionStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real app, driven only by the remote, on the demo family (its PIN is the demo's, not anyone's). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-television-mdpi-notouch-dpad")
class WholeAppTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val family = Family.get(ctx)
    private val session = SessionStore.get(ctx)
    private lateinit var app: ActivityScenario<MainActivity>

    @Before fun open() {
        family.seedDemo(emptySet()); session.end()
        rule.mainClock.autoAdvance = false // the sky never stops moving
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false) // a remote, not a finger
        app = ActivityScenario.launch(MainActivity::class.java)
        settle()
    }

    @After fun close() { app.close(); session.end() }

    private fun settle() { repeat(4) { rule.mainClock.advanceTimeBy(300); org.robolectric.shadows.ShadowLooper.idleMainLooper() } }

    private fun press(vararg keys: Int) = keys.forEach { k ->
        app.onActivity { it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, k)); it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, k)) }
        settle()
    }

    private fun home() { app.onActivity { it.startActivity(Intent(it, MainActivity::class.java)) }
        app.onActivity { a -> MainActivity::class.java.getDeclaredMethod("onNewIntent", Intent::class.java).apply { isAccessible = true }.invoke(a, Intent(Intent.ACTION_MAIN)) }
        settle() }

    private fun pin() = press(KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_4)
    private fun shows(text: String) = rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun focusedOn(what: String) = rule.onAllNodes(isFocused()).fetchSemanticsNodes().let { _ ->
        rule.onAllNodes(isFocused().and(hasText(what, substring = true).or(hasContentDescription(what, substring = true)).or(hasAnyDescendant(hasText(what, substring = true)))))
            .fetchSemanticsNodes().isNotEmpty()
    }

    private val ok = KeyEvent.KEYCODE_DPAD_CENTER
    private val right = KeyEvent.KEYCODE_DPAD_RIGHT
    private val back = KeyEvent.KEYCODE_BACK
    private fun id(name: String) = family.people.first { it.name == name }.id

    private fun signInSam() { press(ok); assertTrue(shows("Enter your PIN")); pin(); if (shows("recovery code")) press(back) }

    @Test fun backingOutKeepsTheHighlight() {
        assertTrue(focusedOn("Sam"))
        press(right, right, ok)
        assertTrue(shows("How long for Leo?"))
        press(back)
        assertTrue("still on Leo", focusedOn("Leo"))
        assertNull(session.active)
    }

    @Test fun aWrongPinOpensNothing() {
        press(ok, KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_9)
        assertNull(session.active)
        assertTrue(shows("PIN"))
    }

    @Test fun aKidsTimeNeedsTheCaretakersPin() {
        press(right, right, ok, ok)
        assertTrue(shows("Enter Sam's PIN"))
        assertNull(session.active)
        pin()
        assertEquals(id("Leo"), session.active)
        assertTrue("45 minutes", session.endsAt - System.currentTimeMillis() in 1..45 * 60_000L)
        assertFalse("no Settings gear for a kid", rule.onAllNodes(hasContentDescription("Settings")).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun settingsCloseOnHomeAndAskAgain() {
        signInSam()
        assertEquals(id("Sam"), session.active)
        fun openSettings() { repeat(6) { if (!focusedOn("Settings")) press(KeyEvent.KEYCODE_DPAD_UP, right) }; assertTrue("gear reachable by remote", focusedOn("Settings")); press(ok) }
        openSettings()
        assertTrue(shows("Enter Sam's PIN"))
        pin()
        assertTrue("in Settings", shows("Household Key") || shows("PIN-free"))
        home()
        assertFalse("Settings closed", shows("PIN-free"))
        openSettings()
        assertTrue("asks again", shows("Enter Sam's PIN"))
    }
}
