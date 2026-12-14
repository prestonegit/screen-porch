package app.screenporch.tv

import androidx.test.core.app.ApplicationProvider
import app.screenporch.tv.sky.Skies
import app.screenporch.tv.ui.ThemeStyle
import app.screenporch.tv.ui.renderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class HorizonTest {
    @Test fun everyRendererCreatesWorkingHorizonWorld() {
        ThemeStyle.entries.forEach { style ->
            val world = style.renderer.createHorizonWorld(ApplicationProvider.getApplicationContext())
            repeat(5) { world.flipRandomWindow() }
        }
    }

    @Test fun paintedSkiesEachShowExactlyOnePainting() {
        listOf(Skies.porchPalette, Skies.cityPalette).forEach { p ->
            listOf(p.night, p.morning, p.day, p.evening).forEach { look ->
                assertEquals(1f, look.kNight + look.kMorning + look.kDay + look.kEvening, 0f)
            }
        }
        val half = Skies.lerp(Skies.porchPalette.day, Skies.porchPalette.evening, .5f)
        assertEquals(.5f, half.kDay, 1e-6f)
        assertEquals(.5f, half.kEvening, 1e-6f)
    }

    @Test fun everyPaintingShips() {
        val assets = ApplicationProvider.getApplicationContext<android.content.Context>().assets
        listOf("porch", "city").forEach { name ->
            listOf("morning", "day", "dusk", "night").forEach { key ->
                assertTrue("$name $key", assets.open("horizon/${name}_$key.webp").use { it.available() } > 10_000)
            }
        }
    }
}
