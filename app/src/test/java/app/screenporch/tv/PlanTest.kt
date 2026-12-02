package app.screenporch.tv

import app.screenporch.tv.data.Plan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanTest {
    private val day = 24 * 60 * 60 * 1000L
    private val end = 100 * day

    @Test fun householdIsFreeDuringTheTrial() =
        assertFalse(Plan.mustUnlock(gated = true, hasKey = false, people = 3, trialEndsAt = end, now = end - 1))

    @Test fun householdNeedsTheKeyAfterTheTrial() =
        assertTrue(Plan.mustUnlock(gated = true, hasKey = false, people = 2, trialEndsAt = end, now = end))

    @Test fun oneProfileIsAlwaysFree() =
        assertFalse(Plan.mustUnlock(gated = true, hasKey = false, people = 1, trialEndsAt = end, now = end + 400 * day))

    @Test fun theKeyUnlocksForGood() =
        assertFalse(Plan.mustUnlock(gated = true, hasKey = true, people = 4, trialEndsAt = end, now = end + 400 * day))

    @Test fun buildsFromSourceAreNeverAsked() =
        assertFalse(Plan.mustUnlock(gated = false, hasKey = false, people = 4, trialEndsAt = end, now = end + 400 * day))

    @Test fun daysLeftRoundsUpAndStopsAtZero() {
        assertEquals(30, Plan.daysLeft(end, end - 30 * day))
        assertEquals(1, Plan.daysLeft(end, end - 1))
        assertEquals(0, Plan.daysLeft(end, end + 5 * day))
    }
}
