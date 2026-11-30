package app.screenporch.tv

import android.content.pm.ApplicationInfo
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.PERSON_COLORS
import app.screenporch.tv.data.Person
import app.screenporch.tv.data.TvApp
import app.screenporch.tv.data.folderOf
import app.screenporch.tv.data.weekStartOf
import app.screenporch.tv.ui.durText
import app.screenporch.tv.ui.lengthText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class FormatTest {
    @Test fun sessionLengths() {
        assertEquals("No limit", lengthText(0))
        assertEquals("15 min", lengthText(15))
        assertEquals("45 min", lengthText(45))
        assertEquals("1 h", lengthText(60))
        assertEquals("1 h 15 min", lengthText(75))
        assertEquals("8 h", lengthText(480))
    }

    @Test fun screenTimeDurations() {
        assertEquals("0m", durText(59_000))
        assertEquals("45m", durText(45 * 60_000L))
        assertEquals("1h 30m", durText(90 * 60_000L))
        assertEquals("2h", durText(120 * 60_000L))
    }
}

class PersonTest {
    private val kid = Person(id = "k", name = "Kid", allApps = false, apps = setOf("org.pbskids.video"))

    @Test fun everyAppPersonOpensAnything() {
        val adult = Person(id = "a", name = "Adult")
        assertFalse(adult.restricted)
        assertTrue(adult.mayOpen("com.netflix.ninja"))
    }

    @Test fun restrictedPersonOnlyOpensTheirApps() {
        assertTrue(kid.restricted)
        assertTrue(kid.mayOpen("org.pbskids.video"))
        assertFalse(kid.mayOpen("com.google.android.youtube.tv"))
        assertFalse(kid.mayOpen("com.android.tv.settings"))
    }

    @Test fun colourIndexWrapsAround() {
        assertEquals(PERSON_COLORS[0], Person(id = "x", name = "X", color = PERSON_COLORS.size).neon)
    }
}

class FolderTest {
    private fun app(pkg: String, category: Int, game: Boolean = false) =
        TvApp(pkg = pkg, label = pkg, banner = null, icon = null, category = category, isGame = game)

    @Test fun sortsByTheAppsOwnCategory() {
        assertEquals(Folder.WATCH, folderOf(app("a", ApplicationInfo.CATEGORY_VIDEO), emptyMap()))
        assertEquals(Folder.LISTEN, folderOf(app("b", ApplicationInfo.CATEGORY_AUDIO), emptyMap()))
        assertEquals(Folder.GAMES, folderOf(app("c", ApplicationInfo.CATEGORY_GAME), emptyMap()))
        assertEquals(Folder.SOCIAL, folderOf(app("d", ApplicationInfo.CATEGORY_SOCIAL), emptyMap()))
        assertEquals(Folder.NEWS, folderOf(app("e", ApplicationInfo.CATEGORY_NEWS), emptyMap()))
        assertEquals(Folder.TOOLS, folderOf(app("f", ApplicationInfo.CATEGORY_PRODUCTIVITY), emptyMap()))
    }

    @Test fun uncategorisedAppsFallBackSensibly() {
        assertEquals(Folder.GAMES, folderOf(app("g", ApplicationInfo.CATEGORY_UNDEFINED, game = true), emptyMap()))
        assertEquals(Folder.TOOLS, folderOf(app("h", ApplicationInfo.CATEGORY_UNDEFINED), emptyMap()))
    }

    @Test fun systemToolsAlwaysGoToTools() {
        assertEquals(Folder.TOOLS, folderOf(app("com.android.vending", ApplicationInfo.CATEGORY_VIDEO), emptyMap()))
    }

    @Test fun aParentsMoveWins() {
        val moved = mapOf("a" to "games")
        assertEquals(Folder.GAMES, folderOf(app("a", ApplicationInfo.CATEGORY_VIDEO), moved))
    }
}

class WeekTest {
    private val zone = ZoneId.of("America/New_York")
    private fun at(y: Int, m: Int, d: Int, h: Int) = ZonedDateTime.of(y, m, d, h, 0, 0, 0, zone)

    @Test fun weekStartsMondayAtFive() {
        // Thursday 3 Dec 2026, evening → Monday 30 Nov, 5am
        assertEquals(at(2026, 11, 30, 5), weekStartOf(at(2026, 12, 3, 20)))
    }

    @Test fun earlyMondayStillCountsAsLastWeek() {
        assertEquals(at(2026, 11, 23, 5), weekStartOf(at(2026, 11, 30, 3)))
    }

    @Test fun mondayAfterFiveIsANewWeek() {
        assertEquals(at(2026, 11, 30, 5), weekStartOf(at(2026, 11, 30, 6)))
    }

    @Test fun sundayBelongsToTheWeekThatStartedMonday() {
        assertEquals(at(2026, 11, 30, 5), weekStartOf(at(2026, 12, 6, 23)))
    }
}
