package app.screenporch.tv

import app.screenporch.tv.data.PinStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoveryFlowTest {
    /** Sam is a caretaker (every app, PIN). Leo is a restricted kid with his own PIN. */
    private class House : RecoveryHousehold {
        val pins = PinStore(FakePrefs()) { 0L }
        val caretakers = mutableSetOf("sam")
        var issued = 0
        override fun isCaretaker(id: String) = id in caretakers && pins.isSet(id)
        override val needsRecovery get() = caretakers.any { pins.isSet(it) } && !pins.isSet(PinStore.RECOVERY)
        override fun spendRecovery() = pins.clear(PinStore.RECOVERY)
        override fun newRecovery(): String { issued++; return PinStore.newRecoveryCode().also { pins.set(PinStore.RECOVERY, it) } }
        init { pins.set("sam", "1234"); pins.set("leo", "5678") }
    }

    private val home = Screen.Home("leo")

    @Test fun aRestrictedSignInNeverIssuesOrShowsARecoveryCode() {
        val house = House()
        val flow = RecoveryFlow(house)
        assertTrue(house.needsRecovery)

        // Leo unlocks with his own PIN, or a caretaker starts his session: straight to his home screen.
        assertEquals(home, flow.afterSignIn("leo", home))
        // Even a hand-made offer for Leo makes nothing and moves on.
        assertEquals(home, flow.reveal(Screen.ShowCode("leo", home)))

        assertEquals(0, house.issued)
        assertFalse(house.pins.isSet(PinStore.RECOVERY))
        assertTrue("the missing code waits for the next caretaker", house.needsRecovery)
        assertTrue(flow.afterSignIn("sam", Screen.Home("sam")) is Screen.ShowCode)
    }

    @Test fun aCaretakerIsOfferedTheCodeHiddenAndNothingIsMadeUntilTheyAsk() {
        val house = House()
        val offer = RecoveryFlow(house).afterSignIn("sam", Screen.Home("sam"))
        assertTrue(offer is Screen.ShowCode)
        assertNull((offer as Screen.ShowCode).code)
        assertEquals(0, house.issued)
    }

    @Test fun openingThenLeavingThePromptCreatesNoCode() {
        val house = House()
        val flow = RecoveryFlow(house)
        val offer = flow.afterSignIn("sam", Screen.Home("sam")) as Screen.ShowCode
        assertEquals(Screen.Home("sam"), flow.leave(offer))
        assertEquals(0, house.issued)
        assertFalse(house.pins.isSet(PinStore.RECOVERY))
    }

    @Test fun aUsedCodeStopsWorkingEvenIfTheNewOneIsNotShown() {
        val house = House()
        val old = house.newRecovery()
        house.issued = 0
        val flow = RecoveryFlow(house)
        // Sam used the old code to set a new PIN: a fresh code is offered, hidden.
        house.pins.set("sam", "4321")
        val offer = flow.afterRecovered("sam", Screen.Pick) as Screen.ShowCode
        assertNull(offer.code)
        assertEquals(Screen.Pick, flow.leave(offer))
        assertEquals(0, house.issued)
        assertFalse("the used code is dead", house.pins.check(PinStore.RECOVERY, old))
        assertTrue("the next caretaker sign-in offers a new one", flow.afterSignIn("sam", Screen.Pick) is Screen.ShowCode)
    }

    @Test fun aCaretakerCanRevealAndSaveTheCode() {
        val house = House()
        val flow = RecoveryFlow(house)
        val offer = flow.afterSignIn("sam", Screen.Home("sam")) as Screen.ShowCode
        val shown = flow.reveal(offer) as Screen.ShowCode
        val code = shown.code
        assertNotNull(code)
        assertEquals(1, house.issued)
        assertTrue(house.pins.check(PinStore.RECOVERY, code!!))
        assertFalse("the code isn't in the screen's log line", shown.toString().contains(code))
        // Pressing Show again doesn't replace the code they're reading.
        assertEquals(shown, flow.reveal(shown))
        assertEquals(1, house.issued)
        // "I've saved it": on to home, and the code goes with the screen.
        assertEquals(Screen.Home("sam"), flow.leave(shown))
        assertFalse(house.needsRecovery)
        assertEquals(Screen.Home("sam"), flow.afterSignIn("sam", Screen.Home("sam")))
    }

    @Test fun goingToTheBackgroundPutsTheShownCodeAway() {
        val house = House()
        val flow = RecoveryFlow(house)
        val shown = flow.reveal(flow.afterSignIn("sam", Screen.Home("sam")) as Screen.ShowCode) as Screen.ShowCode
        val hidden = flow.hide(shown) as Screen.ShowCode
        assertNull(hidden.code)
        assertEquals("sam", hidden.by)
    }

    @Test fun aCaretakerWhoLostTheirRoleCannotReveal() {
        val house = House()
        val flow = RecoveryFlow(house)
        val offer = flow.afterSignIn("sam", Screen.Home("sam")) as Screen.ShowCode
        house.caretakers.clear()
        assertEquals(Screen.Home("sam"), flow.reveal(offer))
        assertEquals(0, house.issued)
    }
}
