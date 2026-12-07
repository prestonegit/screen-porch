package app.screenporch.tv

import app.screenporch.tv.data.Family
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The free tier is a plain home screen: anything more is the household, which the key keeps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FreeTierTest {
    private val family get() = Family.get(RuntimeEnvironment.getApplication())
    private val only get() = family.people.single()

    @Before fun plainHomeScreen() { family.seedSolo(); family.chooseHomeOnly(false) }

    @Test fun justAHomeScreenIsRemembered() {
        family.chooseHomeOnly(true)
        assertTrue(Family.get(RuntimeEnvironment.getApplication()).homeOnly)
        assertFalse(family.usesHousehold)
    }

    @Test fun addingSomeoneLaterMakesAHomeScreenAHousehold() {
        family.chooseHomeOnly(true)
        family.upsert(family.newPerson())
        assertTrue(family.usesHousehold)
    }

    @Test fun aPlainHomeScreenIsNotAHousehold() = assertFalse(family.usesHousehold)

    @Test fun aSecondPersonIsAHousehold() {
        family.upsert(family.newPerson())
        assertTrue(family.usesHousehold)
    }

    @Test fun aPinIsAHousehold() {
        family.setPin(only.id, "2468")
        assertTrue(family.usesHousehold)
    }

    @Test fun chosenAppsAreAHousehold() {
        family.upsert(only.copy(allApps = false))
        assertTrue(family.usesHousehold)
    }

    @Test fun goingFreeLeavesAPlainHomeScreen() {
        family.seedDemo(emptySet())
        val caretaker = family.caretakers.first()
        family.newRecovery()
        family.goFree(caretaker.id)
        assertEquals(listOf(caretaker.id), family.people.map { it.id })
        assertTrue(only.allApps)
        assertFalse(only.needsGrownUp)
        assertFalse(family.hasPin(caretaker.id))
        assertFalse(family.hasRecovery)
        assertFalse(family.usesHousehold)
    }

    @Test fun theFreeSwitchNeverComesBeforeAPin() {
        assertFalse(keyScreenMayCover(Screen.Unlock(only.id)))
        assertFalse(keyScreenMayCover(Screen.Start(only.id)))
        assertTrue(keyScreenMayCover(Screen.Home(only.id)))
        assertTrue(keyScreenMayCover(Screen.Settings))
    }
}
