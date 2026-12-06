package app.screenporch.tv

import app.screenporch.tv.data.Plan
import app.screenporch.tv.data.Standing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class PlanTest {
    private val day = 24 * 60 * 60 * 1000L
    private val end = 100 * day

    private fun standing(now: Long, gated: Boolean = true, hasKey: Boolean = false) = Plan.standing(gated, hasKey, end, now)

    @Test fun theFreeMonthMovesThroughItsStages() {
        assertEquals(Standing.TRIAL, standing(end - 30 * day))
        assertEquals(Standing.TRIAL, standing(end - Plan.ENDING_DAYS * day - 1))
        assertEquals(Standing.ENDING, standing(end - Plan.ENDING_DAYS * day))
        assertEquals(Standing.ENDING, standing(end - 1))
        assertEquals(Standing.GRACE, standing(end))
        assertEquals(Standing.GRACE, standing(end + Plan.GRACE_DAYS * day - 1))
        assertEquals(Standing.OVER, standing(end + Plan.GRACE_DAYS * day))
    }

    @Test fun theKeyUnlocksForGood() = assertEquals(Standing.KEY, standing(end + 400 * day, hasKey = true))

    @Test fun buildsFromSourceAreNeverAsked() = assertEquals(Standing.KEY, standing(end + 400 * day, gated = false))

    @Test fun theFreeHomeScreenIsNeverAsked() {
        for (s in Standing.entries) assertFalse(s.name, Plan.asks(s, household = false, calm = true, remindAt = 0, now = end))
    }

    @Test fun householdIsNeverAskedDuringTheFreeMonth() {
        assertFalse(Plan.asks(Standing.TRIAL, household = true, calm = true, remindAt = 0, now = end))
        assertFalse(Plan.asks(Standing.ENDING, household = true, calm = true, remindAt = 0, now = end))
        assertFalse(Plan.asks(Standing.KEY, household = true, calm = true, remindAt = 0, now = end))
    }

    @Test fun theWeekToChooseNeverAsksWhileAKidWaits() =
        assertFalse(Plan.asks(Standing.GRACE, household = true, calm = false, remindAt = 0, now = end))

    @Test fun theWeekToChooseAsksCaretakersUntilRemindedTomorrow() {
        assertTrue(Plan.asks(Standing.GRACE, household = true, calm = true, remindAt = 0, now = end))
        assertFalse(Plan.asks(Standing.GRACE, household = true, calm = true, remindAt = end + 1, now = end))
        assertTrue(Plan.asks(Standing.GRACE, household = true, calm = true, remindAt = end, now = end))
    }

    @Test fun afterTheWeekToChooseAHouseholdIsAlwaysAsked() =
        assertTrue(Plan.asks(Standing.OVER, household = true, calm = false, remindAt = Long.MAX_VALUE, now = end))

    @Test fun householdFeaturesStartOnlyInTheFreeMonthOrWithTheKey() {
        assertTrue(Plan.mayStart(Standing.KEY))
        assertTrue(Plan.mayStart(Standing.TRIAL))
        assertTrue(Plan.mayStart(Standing.ENDING))
        assertFalse(Plan.mayStart(Standing.GRACE))
        assertFalse(Plan.mayStart(Standing.OVER))
    }

    @Test fun screenTimeIsTheHouseholds() {
        assertTrue(Plan.householdOn(Standing.TRIAL, household = false))
        assertTrue(Plan.householdOn(Standing.KEY, household = false))
        assertTrue(Plan.householdOn(Standing.GRACE, household = true))
        assertFalse(Plan.householdOn(Standing.GRACE, household = false))
        assertFalse(Plan.householdOn(Standing.OVER, household = false))
        assertFalse(Plan.householdOn(Standing.OVER, household = true))
    }

    @Test fun daysLeftRoundsUpAndStopsAtZero() {
        assertEquals(30, Plan.daysLeft(end, end - 30 * day))
        assertEquals(1, Plan.daysLeft(end, end - 1))
        assertEquals(0, Plan.daysLeft(end, end + 5 * day))
    }

    @Test fun remindTomorrowMeansTomorrowAndAtLeastTwelveHours() {
        val zone = ZoneId.of("America/New_York")
        val evening = ZonedDateTime.of(2026, 12, 5, 19, 0, 0, 0, zone)
        assertEquals(ZonedDateTime.of(2026, 12, 6, 7, 0, 0, 0, zone).toInstant().toEpochMilli(), Plan.remindAt(evening))
        val morning = ZonedDateTime.of(2026, 12, 5, 8, 0, 0, 0, zone)
        assertEquals(ZonedDateTime.of(2026, 12, 6, 0, 0, 0, 0, zone).toInstant().toEpochMilli(), Plan.remindAt(morning))
    }
}
