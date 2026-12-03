package app.screenporch.tv

import app.screenporch.tv.sky.SkyClock
import app.screenporch.tv.sky.Sun
import app.screenporch.tv.ui.CalmScene
import app.screenporch.tv.ui.calmScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CalmSceneTest {
    @Test fun followsSolarSunsetInWinterAndSummer() {
        val zone = ZoneId.of("America/New_York")
        for (date in listOf(LocalDate.of(2026, 1, 15), LocalDate.of(2026, 6, 15))) {
            val sunset = Sun.times(date, 40.0, -74.0).set!!.atZone(zone)
            for ((time, expected) in listOf(
                date.atTime(12, 0).atZone(zone) to CalmScene.DAY,
                sunset.minusMinutes(30) to CalmScene.SUNSET,
                sunset.plusMinutes(90) to CalmScene.NIGHT,
            )) {
                val look = SkyClock.look(time, 40.0, -74.0)
                assertEquals("Scene at $time", expected, calmScene(look.night, look.duskSun))
            }
        }
    }

    @Test fun nightTakesOverFromSunsetAndMorningIsNotBeach() {
        assertEquals(CalmScene.NIGHT, calmScene(.5f, .7f))
        assertEquals(CalmScene.DAY, calmScene(.1f, 0f))
    }

    @Test fun eachSceneHasItsOwnBundledRecording() {
        assertEquals(3, CalmScene.entries.map { it.recording }.toSet().size)
        assertTrue(CalmScene.entries.all { it.recording != 0 })
    }
}
