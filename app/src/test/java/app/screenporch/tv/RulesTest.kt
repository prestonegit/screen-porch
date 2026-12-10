package app.screenporch.tv

import app.screenporch.tv.data.Person
import app.screenporch.tv.data.Verdict
import app.screenporch.tv.data.headsUpMark
import app.screenporch.tv.data.isForegroundChange
import app.screenporch.tv.data.locksOnWake
import app.screenporch.tv.data.Rest
import app.screenporch.tv.data.restAt
import app.screenporch.tv.data.untilNextRest
import app.screenporch.tv.data.verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val adult = Person(id = "a", name = "Adult")
    private val kid = Person(id = "k", name = "Kid", allApps = false, apps = setOf("org.pbskids.video"))
    private val pbs = "org.pbskids.video"
    private val youtube = "com.google.android.youtube.tv"

    @Test fun nothingIsEnforcedBeforeSetupIsDone() {
        assertEquals(Verdict.ALLOW, verdict(setupDone = false, anyRestricted = true, person = kid, expired = true, pkg = youtube))
    }

    @Test fun nobodyPickedAsksWhoIsWatchingWhenAnyoneHasLimits() {
        assertEquals(Verdict.ASK_WHO, verdict(true, anyRestricted = true, person = null, expired = false, pkg = youtube))
    }

    @Test fun wakingTheBoxAsksWhoIsWatchingWhenAnyoneHasLimits() {
        assertTrue(locksOnWake(setupDone = true, anyRestricted = true))
    }

    @Test fun wakingTheBoxLeavesTheLastAppWhenNobodyHasLimits() {
        assertFalse(locksOnWake(setupDone = true, anyRestricted = false))
        assertFalse(locksOnWake(setupDone = false, anyRestricted = true))
    }

    @Test fun fiveQuietMinutesBringTheCalmDrawingAndFifteenMoreTurnTheBoxOff() {
        val min = 60_000L
        assertEquals(Rest.AWAKE, restAt(5 * min - 1))
        assertEquals(Rest.CALM, restAt(5 * min))
        assertEquals(Rest.CALM, restAt(20 * min - 1))
        assertEquals(Rest.OFF, restAt(20 * min))
    }

    @Test fun theRestTimerWakesOnlyWhenSomethingChanges() {
        val min = 60_000L
        assertEquals(5 * min, untilNextRest(0))
        assertEquals(3 * min, untilNextRest(2 * min))
        assertEquals(15 * min, untilNextRest(5 * min))
        assertEquals(0L, untilNextRest(25 * min))
    }

    @Test fun nobodyPickedIsFineWhenNobodyHasLimits() {
        assertEquals(Verdict.ALLOW, verdict(true, anyRestricted = false, person = null, expired = false, pkg = youtube))
    }

    @Test fun everyAppPeopleAreNeverStopped() {
        assertEquals(Verdict.ALLOW, verdict(true, true, adult, expired = true, pkg = youtube))
    }

    @Test fun kidsCanOpenTheirOwnApps() {
        assertEquals(Verdict.ALLOW, verdict(true, true, kid, expired = false, pkg = pbs))
    }

    @Test fun kidsAreBroughtBackFromAppsNotOnTheirList() {
        assertEquals(Verdict.BLOCKED, verdict(true, true, kid, expired = false, pkg = youtube))
    }

    @Test fun anExpiredSessionEndsEvenInAnAllowedApp() {
        assertEquals(Verdict.TIME_UP, verdict(true, true, kid, expired = true, pkg = pbs))
    }

    @Test fun headsUpAtFiveAndOneMinute() {
        assertNull(headsUpMark(10 * 60_000L))
        assertEquals(5, headsUpMark(5 * 60_000L))
        assertEquals(5, headsUpMark(2 * 60_000L))
        assertEquals(1, headsUpMark(60_000L))
        assertEquals(1, headsUpMark(1_000L))
        assertNull(headsUpMark(0L))
    }

    @Test fun theHeadsUpBadgeDoesNotCountAsLeavingTheApp() {
        val self = "app.screenporch.tv"; val main = "app.screenporch.tv.MainActivity"
        assertFalse(isForegroundChange(self, "android.widget.FrameLayout", self, main))
        assertFalse(isForegroundChange(self, null, self, main))
        assertTrue(isForegroundChange(self, main, self, main))
        assertTrue(isForegroundChange(pbs, "org.pbskids.video.MainActivity", self, main))
    }
}
