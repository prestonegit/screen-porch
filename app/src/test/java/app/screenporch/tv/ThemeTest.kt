package app.screenporch.tv

import androidx.compose.ui.graphics.Color
import app.screenporch.tv.data.AVATAR_COUNT
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.FolderPaint
import app.screenporch.tv.data.PERSON_COLORS
import app.screenporch.tv.data.PersonPaints
import app.screenporch.tv.sky.Skies
import app.screenporch.tv.sky.genPixelWorld
import app.screenporch.tv.ui.GPixel
import app.screenporch.tv.ui.Glyphs
import app.screenporch.tv.ui.ThemeStyle
import app.screenporch.tv.ui.Themes
import app.screenporch.tv.ui.forText
import app.screenporch.tv.ui.label
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ThemeTest {
    @Before fun setUp() {
        Themes.dark = false
        Themes.select(Themes.porchDay)
    }

    @After fun tearDown() {
        Themes.dark = false
        Themes.select(Themes.porchDay)
    }

    @Test fun everyThemeHasValidMetadataAndCompletePalettes() {
        val all = Themes.all
        assertTrue("Expected at least 3 themes", all.size >= 3)

        val keys = all.map { it.key }
        assertEquals("Theme keys must be unique", keys.size, keys.toSet().size)

        val labels = all.map { it.label }
        assertEquals("Theme labels must be unique", labels.size, labels.toSet().size)

        all.forEach { t ->
            assertTrue("Key blank for $t", t.key.isNotBlank())
            assertTrue("Label blank for $t", t.label.isNotBlank())
            assertTrue("Expected at least 5 person colours for ${t.key}", t.people.size >= 5)
            assertEquals("Every Folder must have a colour in ${t.key}", Folder.entries.toSet(), t.folders.keys)
            assertTrue("headsupFont must be a valid res id for ${t.key}", t.headsupFont != 0)
            assertTrue("buttonRadius must be non-negative for ${t.key}", t.buttonRadius >= 0)
        }
    }

    @Test fun everyThemeStyleIsRegistered() {
        val registeredStyles = Themes.all.map { it.style }.toSet()
        assertEquals(ThemeStyle.entries.toSet(), registeredStyles)
    }

    @Test fun byKeyResolvesKnownThemesAndFallsBackToPorch() {
        assertEquals(Themes.porchDay, Themes.byKey("porch"))
        assertEquals(Themes.city, Themes.byKey("city"))
        assertEquals(Themes.pixel, Themes.byKey("pixel"))
        assertEquals(Themes.porchDay, Themes.byKey(null))
        assertEquals(Themes.porchDay, Themes.byKey("unknown-theme"))
    }

    @Test fun nextOfCyclesThroughAllThemesAndWraps() {
        val visited = mutableListOf<String>()
        var cur = Themes.all.first()
        repeat(Themes.all.size) {
            visited += cur.key
            cur = Themes.nextOf(cur)
        }
        assertEquals(Themes.all.map { it.key }, visited)
        assertEquals(Themes.all.first().key, cur.key)
    }

    @Test fun selectSyncsPersonAndFolderPaints() {
        Themes.all.forEach { t ->
            Themes.select(t)
            assertEquals(t, Themes.current)
            assertEquals(t.people, PersonPaints.current)
            assertEquals(t.people, PERSON_COLORS)
            assertEquals(t.folders, FolderPaint.current)
            Folder.entries.forEach { f ->
                assertEquals(t.folders[f], f.neon)
            }
        }
    }

    @Test fun nightVariantAppliesOnlyWhenThemeDefinesOne() {
        Themes.select(Themes.porchDay)
        Themes.dark = false
        assertEquals(Themes.porchDay, Themes.current)
        Themes.dark = true
        assertEquals(Themes.porchNight, Themes.current)

        Themes.select(Themes.city)
        Themes.dark = true
        assertEquals(Themes.city, Themes.current)

        Themes.select(Themes.pixel)
        Themes.dark = true
        assertEquals(Themes.pixel, Themes.current)
    }

    @Test fun eightBitThemeProperties() {
        val p = Themes.pixel
        assertEquals("pixel", p.key)
        assertEquals("8-bit", p.label)
        assertEquals(ThemeStyle.PIXEL_8BIT, p.style)
        assertEquals(0, p.buttonRadius)
        assertFalse(p.glow)
        assertFalse(p.displayBold)
        assertTrue(p.capsLabels)
        assertTrue(p.coloredText)
        assertEquals(R.font.silkscreen, p.headsupFont)
        assertEquals(Glyphs.pixelIcons, p.icons)
    }

    @Test fun everyThemeHasCompleteIconSet() {
        Themes.all.forEach { t ->
            assertEquals("Expected $AVATAR_COUNT avatars for ${t.key}", AVATAR_COUNT, t.icons.avatars.size)
            Folder.entries.forEach { f ->
                assertTrue("Missing folder icon ${f.key} in ${t.key}", f.key in t.icons.folders)
                assertTrue("Empty folder glyph ${f.key} in ${t.key}", t.icons.folder(f.key).parts.isNotEmpty())
            }
            assertTrue(t.icons.gear.parts.isNotEmpty())
            assertTrue(t.icons.lock.parts.isNotEmpty())
            assertTrue(t.icons.backspace.parts.isNotEmpty())
        }
    }

    @Test fun eightBitIconsAreValidPixelGrids() {
        val icons = Themes.pixel.icons
        val allGlyphs = icons.avatars + icons.folders.values + listOf(icons.gear, icons.lock, icons.backspace)
        allGlyphs.forEach { g ->
            val px = g.parts.filterIsInstance<GPixel>().singleOrNull()
            assertTrue("Expected a GPixel part in 8-bit icon", px != null)
            val rows = px!!.grid
            assertTrue("Pixel grid must be non-empty", rows.isNotEmpty())
            val width = rows.first().length
            assertTrue("Pixel grid rows must be non-empty", width > 0)
            assertTrue("Pixel grid must be rectangular", rows.all { it.length == width })
            assertTrue("Pixel grid must have drawn cells", rows.any { row -> row.any { it != '.' } })
        }
    }

    @Test fun labelRespectsCapsLabelsSetting() {
        Themes.select(Themes.porchDay)
        assertEquals("Step 2 of 6", label("Step 2 of 6"))

        Themes.select(Themes.city)
        assertEquals("STEP 2 OF 6", label("Step 2 of 6"))

        Themes.select(Themes.pixel)
        assertEquals("STEP 2 OF 6", label("Step 2 of 6"))
    }

    @Test fun forTextRespectsColoredTextSetting() {
        val sample = Color(0xFF29ADFF)

        Themes.select(Themes.porchDay)
        assertEquals(Themes.porchDay.ink, sample.forText)

        Themes.select(Themes.city)
        assertEquals(sample, sample.forText)

        Themes.select(Themes.pixel)
        assertEquals(sample, sample.forText)
    }

    @Test fun everyThemeHasDistinctValidSkyPalettes() {
        val daySkies = mutableSetOf<List<Color>>()
        Themes.all.forEach { t ->
            Themes.select(t)
            listOf(Skies.night, Skies.morning, Skies.day, Skies.evening).forEach { look ->
                assertEquals("Sky gradient must have 6 stops for ${t.key}", 6, look.stops.size)
            }
            assertEquals(1f, Skies.night.night, 0.001f)
            assertEquals(0f, Skies.day.night, 0.001f)
            daySkies += Skies.day.stops
        }
        assertEquals("Each theme style should have a distinct daytime sky", Themes.all.size, daySkies.size)
    }

    @Test fun pixelWorldGeneratesValidGeometry() {
        val world = genPixelWorld()
        assertTrue("Expected pixel hills", world.hills.isNotEmpty())
        assertTrue("Expected pixel buildings/trees", world.blocks.isNotEmpty())
        assertTrue("Expected pixel windows", world.windows.isNotEmpty())
        assertTrue("Expected pixel torches", world.torches.isNotEmpty())
        assertNotEquals(0, world.windows.count { it.lit })
    }
}
