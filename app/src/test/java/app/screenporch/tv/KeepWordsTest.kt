package app.screenporch.tv

import app.screenporch.tv.data.Standing
import app.screenporch.tv.ui.andList
import app.screenporch.tv.ui.freeMonthNote
import app.screenporch.tv.ui.keepWords
import app.screenporch.tv.ui.recapLine
import app.screenporch.tv.ui.setupNote
import app.screenporch.tv.ui.welcomeHouseholdNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class KeepWordsTest {
    private val zone = ZoneId.of("UTC")
    private val day = 24 * 60 * 60 * 1000L
    private val trialEnd = ZonedDateTime.of(2027, 1, 4, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val chooseBy = trialEnd + 7 * day
    private fun date(ms: Long) = DateTimeFormatter.ofPattern("MMMM d", Locale.getDefault()).format(java.time.Instant.ofEpochMilli(ms).atZone(zone))

    @Test fun namesReadLikeASentence() {
        assertEquals("", andList(emptyList()))
        assertEquals("Maya", andList(listOf("Maya")))
        assertEquals("Maya and Leo", andList(listOf("Maya", "Leo")))
        assertEquals("Maya, Leo and Sam", andList(listOf("Maya", "Leo", "Sam")))
    }

    @Test fun recapUsesTheHouseholdsOwnNumbers() = assertEquals(
        "So far, Screen Porch has timed 74 sessions for Maya and Leo, ended 61 on time and stopped 9 apps that weren't on someone's list.",
        recapLine(listOf("Maya", "Leo"), sessions = 74, onTime = 61, blocked = 9),
    )

    @Test fun recapSaysEveryOneWhenAllEndedOnTime() = assertEquals(
        "So far, Screen Porch has timed 12 sessions for Leo and ended every one on time.",
        recapLine(listOf("Leo"), sessions = 12, onTime = 12, blocked = 0),
    )

    @Test fun recapSingulars() = assertEquals(
        "So far, Screen Porch has timed 1 session for Leo, ended it on time and stopped 1 app that wasn't on someone's list.",
        recapLine(listOf("Leo"), sessions = 1, onTime = 1, blocked = 1),
    )

    @Test fun recapWithOnlyBlockedApps() = assertEquals(
        "So far, Screen Porch has stopped 3 apps that weren't on someone's list.",
        recapLine(emptyList(), sessions = 0, onTime = 0, blocked = 3),
    )

    @Test fun noRecapBeforeAnythingHappened() = assertNull(recapLine(listOf("Leo"), 0, 0, 0))

    private fun note(standing: Standing, household: Boolean, now: Long, settings: Boolean) =
        freeMonthNote(standing, household, trialEnd, chooseBy, now, zone, settings)

    @Test fun whoIsWatchingOnlyMentionsTheFreeMonthNearItsEnd() {
        assertNull(note(Standing.TRIAL, true, trialEnd - 20 * day, settings = false))
        assertEquals("Your household is free for 5 more days.", note(Standing.ENDING, true, trialEnd - 5 * day, settings = false))
        assertEquals("Your household is free for 1 more day.", note(Standing.ENDING, true, trialEnd - 1, settings = false))
        assertEquals("Your free month is over. Choose by ${date(chooseBy)}.", note(Standing.GRACE, true, trialEnd + day, settings = false))
        assertNull(note(Standing.OVER, true, chooseBy + day, settings = false))
        assertNull(note(Standing.KEY, true, trialEnd, settings = false))
    }

    @Test fun settingsAlwaysSaysWhereTheFreeMonthStands() {
        assertEquals("Your household is free until ${date(trialEnd)}.", note(Standing.TRIAL, true, trialEnd - 20 * day, settings = true))
        assertEquals("Profiles, PINs and screen time are free until ${date(trialEnd)}.", note(Standing.TRIAL, false, trialEnd - 20 * day, settings = true))
        assertEquals("Profiles, PINs and screen time are free for 2 more days.", note(Standing.ENDING, false, trialEnd - 2 * day, settings = true))
    }

    @Test fun theFreeHomeScreenSaysWhatTheKeyAdds() {
        val free = "Screen Porch is free as a simple home screen. The Household Key adds profiles, PINs, app limits and screen time."
        assertEquals(free, note(Standing.GRACE, false, trialEnd + day, settings = true))
        assertEquals(free, note(Standing.OVER, false, chooseBy + day, settings = true))
        assertNull(note(Standing.KEY, false, chooseBy + day, settings = true))
    }

    @Test fun setupSaysWhenTheFreeMonthEndsAndWhatStaysFree() {
        val note = setupNote(trialEnd, zone)
        assertTrue(note, note.startsWith("Profiles, PINs, app limits and screen time are free until ${date(trialEnd)}."))
        assertTrue(note, note.contains("Screen Porch stays free as a simple home screen"))
    }

    @Test fun theFirstScreenSaysHowTheHouseholdIsFree() {
        assertEquals("Free until ${date(trialEnd)}", welcomeHouseholdNote(Standing.TRIAL, trialEnd, zone))
        assertEquals("Free until ${date(trialEnd)}", welcomeHouseholdNote(Standing.ENDING, trialEnd, zone))
        assertEquals("With the Household Key", welcomeHouseholdNote(Standing.OVER, trialEnd, zone))
        assertNull(welcomeHouseholdNote(Standing.KEY, trialEnd, zone))
    }

    @Test fun theKeyScreenSaysWhatHappensNext() {
        assertEquals("Your free month is over", keepWords(Standing.GRACE, true, trialEnd, chooseBy, zone).title)
        assertEquals("Everything keeps working until ${date(chooseBy)}.", keepWords(Standing.GRACE, true, trialEnd, chooseBy, zone).aside)
        assertTrue(keepWords(Standing.OVER, true, trialEnd, chooseBy, zone).body.startsWith("Your free month ended on ${date(trialEnd)}."))
        assertTrue(keepWords(Standing.ENDING, true, trialEnd, chooseBy, zone).body.startsWith("Your household is free until ${date(trialEnd)}."))
        assertEquals("The Household Key", keepWords(Standing.OVER, false, trialEnd, chooseBy, zone).title)
        assertNull(keepWords(Standing.OVER, false, trialEnd, chooseBy, zone).aside)
        assertEquals("They're free to try until ${date(trialEnd)}.", keepWords(Standing.TRIAL, false, trialEnd, chooseBy, zone).aside)
    }
}
