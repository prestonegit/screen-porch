package app.screenporch.tv

import app.screenporch.tv.data.Family
import app.screenporch.tv.data.Person
import app.screenporch.tv.data.PersonPage
import app.screenporch.tv.data.PersonWizard
import app.screenporch.tv.data.SettingsTrip
import app.screenporch.tv.data.SetupSpot
import app.screenporch.tv.data.possessive
import app.screenporch.tv.ui.finishSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Setting up each person a page at a time, picking setup back up after a restart, and the TV settings it asks for. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WizardTest {
    private val caretaker = Person("a", "Big Kids", allApps = true)
    private val kid = Person("b", "Little Kids", allApps = false, needsGrownUp = true)
    private val freeKid = kid.copy(needsGrownUp = false)

    private fun walk(p: Person, caretakerPin: Boolean): List<PersonPage> {
        val pages = mutableListOf(PersonPage.KIND)
        while (true) pages += PersonWizard.next(p, pages.last(), caretakerPin) ?: return pages
    }

    @Test fun aCaretakerChoosesAKindThenAPin() =
        assertEquals(listOf(PersonPage.KIND, PersonPage.PIN), walk(caretaker, caretakerPin = false))

    @Test fun aKidACaretakerStartsAsksForTheCaretakerPinOnlyWhenNoneExists() {
        assertEquals(listOf(PersonPage.KIND, PersonPage.APPS, PersonPage.START, PersonPage.CARETAKER_PIN, PersonPage.LENGTH), walk(kid, caretakerPin = false))
        assertEquals(listOf(PersonPage.KIND, PersonPage.APPS, PersonPage.START, PersonPage.LENGTH), walk(kid, caretakerPin = true))
    }

    @Test fun aKidWhoStartsAloneStillNeedsACaretakerPinFirst() =
        assertEquals(listOf(PersonPage.KIND, PersonPage.APPS, PersonPage.START, PersonPage.CARETAKER_PIN, PersonPage.PIN), walk(freeKid, caretakerPin = false))

    @Test fun aKidWhoStartsAloneGetsAnOptionalOwnPinAndNoLength() =
        assertEquals(listOf(PersonPage.KIND, PersonPage.APPS, PersonPage.START, PersonPage.PIN), walk(freeKid, caretakerPin = true))

    @Test fun backingUpSkipsTheCaretakerPinAndLeavesAtTheFirstPage() {
        assertEquals(PersonPage.START, PersonWizard.back(kid, PersonPage.LENGTH))
        assertEquals(PersonPage.START, PersonWizard.back(freeKid, PersonPage.PIN))
        assertEquals(PersonPage.KIND, PersonWizard.back(caretaker, PersonPage.PIN))
        assertNull(PersonWizard.back(kid, PersonPage.KIND))
    }

    @Test fun steppingBackIntoAPersonLandsOnTheirLastPage() {
        assertEquals(PersonPage.PIN, PersonWizard.last(caretaker))
        assertEquals(PersonPage.LENGTH, PersonWizard.last(kid))
        assertEquals(PersonPage.PIN, PersonWizard.last(freeKid))
    }

    @Test fun setupSpotsSurviveARoundTrip() {
        listOf(SetupSpot.People, SetupSpot.Person(1, PersonPage.START), SetupSpot.Layout, SetupSpot.Folders, SetupSpot.Finish)
            .forEach { assertEquals(it, SetupSpot.decode(it.encode())) }
        assertNull(SetupSpot.decode("person:x:KIND"))
        assertNull(SetupSpot.decode("person:1:NOPE"))
        assertNull(SetupSpot.decode(null))
    }

    @Test fun setupPicksUpWhereItLeftOffUntilItsDone() {
        val family = Family.get(RuntimeEnvironment.getApplication())
        if (!family.setupDone) {
            family.saveSetupSpot(SetupSpot.Finish)
            assertEquals(SetupSpot.Finish, family.setupSpot)
        }
        family.finishSetup()
        assertNull(family.setupSpot)
    }

    @Test fun theFirstTwoPeopleAreBigKidsThenLittleKids() {
        val family = Family.get(RuntimeEnvironment.getApplication())
        family.seedSolo()
        family.remove(family.people.single().id)
        val first = family.newPerson().also(family::upsert)
        assertTrue("limits wait for a caretaker PIN once setup is done", family.newPerson().allApps)
        family.setPin(first.id, "1111")
        val second = family.newPerson().also(family::upsert)
        val third = family.newPerson()
        assertEquals("Big Kids", first.name)
        assertTrue(first.allApps); assertFalse(first.needsGrownUp)
        assertEquals("Little Kids", second.name)
        assertFalse(second.allApps); assertTrue(second.needsGrownUp)
        assertEquals("Person 3", third.name)
        family.clearPin(first.id)
    }

    @Test fun googleTvSkipsChoosingAHomeAppOnceTheGuardIsOn() {
        assertEquals(listOf(0, 1), finishSettings(askScreenTime = true, googleTv = true, guard = true))
        assertEquals(listOf(0, 1, 2), finishSettings(askScreenTime = true, googleTv = true, guard = false))
        assertEquals(listOf(0, 2), finishSettings(askScreenTime = false, googleTv = false, guard = true))
    }

    @Test fun aSettingsTripEndsOnceWhatItWasForIsOn() {
        SettingsTrip.start(SettingsTrip.For.USAGE, now = 0)
        assertFalse(SettingsTrip.arrived({ false }, now = 1_000))
        assertTrue(SettingsTrip.arrived({ it == SettingsTrip.For.USAGE }, now = 2_000))
        assertNull(SettingsTrip.current(now = 3_000))
    }

    @Test fun aSettingsTripRunsOutAfterTenMinutes() {
        SettingsTrip.start(SettingsTrip.For.HOME, now = 0)
        assertFalse(SettingsTrip.arrived({ true }, now = 11 * 60_000L))
        SettingsTrip.end()
    }

    @Test fun namesEndingInSTakeJustAnApostrophe() {
        assertEquals("Big Kids'", "Big Kids".possessive)
        assertEquals("Sam's", "Sam".possessive)
    }
}
