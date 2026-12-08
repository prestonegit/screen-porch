package app.screenporch.tv

import androidx.compose.ui.graphics.Color
import app.screenporch.tv.data.AVATAR_COUNT
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.FolderPaint
import app.screenporch.tv.data.PERSON_COLORS
import app.screenporch.tv.data.Person
import app.screenporch.tv.data.PersonPaints
import app.screenporch.tv.sky.Skies
import app.screenporch.tv.sky.genPixelWorld
import app.screenporch.tv.ui.CalmScene
import app.screenporch.tv.ui.GPixel
import app.screenporch.tv.ui.Glyphs
import app.screenporch.tv.ui.ThemeStyle
import app.screenporch.tv.ui.Themes
import app.screenporch.tv.ui.TimeUpPalettes
import app.screenporch.tv.ui.displaySize
import app.screenporch.tv.ui.forText
import app.screenporch.tv.ui.label
import app.screenporch.tv.ui.PaperBrushCache
import app.screenporch.tv.ui.renderer
import app.screenporch.tv.ui.render.CityRenderer
import app.screenporch.tv.ui.render.PixelRenderer
import app.screenporch.tv.ui.render.PorchRenderer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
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
            // People store a colour *index*, so every theme needs the same count or choices wrap around.
            assertEquals("Person colour count must match across themes (${t.key})", all.first().people.size, t.people.size)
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
        Themes.dark = false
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

    @Test fun porchNightSoftensCardsAndPaints() {
        Themes.select(Themes.porchDay)
        Themes.dark = true
        assertEquals(Themes.porchNight.people, PERSON_COLORS)
        assertEquals(Themes.porchNight.folders, FolderPaint.current)
        assertTrue(Themes.porchNight.edge.alpha < .5f)
        Themes.dark = false
        assertEquals(Themes.porchDay.people, PERSON_COLORS)
        assertEquals(1f, Themes.porchDay.edge.alpha)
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
                assertTrue("Missing folder icon ${f.key} in ${t.key}", f in t.icons.folders)
                assertTrue("Empty folder glyph ${f.key} in ${t.key}", t.icons.folder(f).parts.isNotEmpty())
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

    @Test fun everyThemeHasValidSkyPalettes() {
        Themes.all.forEach { t ->
            Themes.select(t)
            assertEquals(t.sky, Themes.current.sky)
            listOf(Skies.night, Skies.morning, Skies.day, Skies.evening).forEach { look ->
                assertEquals("Sky gradient must have 6 stops for ${t.key}", 6, look.stops.size)
            }
            assertEquals(1f, Skies.night.night, 0.001f)
            assertEquals(0f, Skies.day.night, 0.001f)
        }
    }

    @Test fun themesSharingAStyleCanHaveTheirOwnSky() {
        // A palette variant of the porch (same drawing style) with a different sky.
        val variant = Themes.porchDay.copy(key = "porch-variant", label = "Variant", sky = Skies.cityPalette, night = null)
        Themes.select(variant)
        assertEquals(ThemeStyle.PORCH, Themes.current.style)
        assertEquals(Skies.cityPalette.day, Skies.day)
        assertEquals(Skies.cityPalette.night, Skies.night)
    }

    @Test fun styleTokensDriveCornersAndSizes() {
        Themes.select(Themes.porchDay)
        assertEquals(56, displaySize(56))
        Themes.select(Themes.city)
        assertEquals(56, displaySize(56))
        Themes.select(Themes.pixel)
        assertEquals(0f, Themes.pixel.cornerScale, 0f)
        assertTrue("8-bit numerals should be smaller than designed", displaySize(56) < 56)
        assertEquals(1f, Themes.porchDay.cornerScale, 0f)
        assertEquals(1f, Themes.city.cornerScale, 0f)
    }

    @Test fun nightVariantRestatesInkDerivedColours() {
        // copy() doesn't recompute defaults, so a night variant must restate colours that follow ink.
        val night = Themes.porchNight
        assertEquals(night.ink, night.badge)
        assertEquals(night.ink, night.valueInk)
        assertEquals(Themes.porchDay.ink, Themes.porchDay.badge)
        assertEquals(Themes.porchDay.ink, Themes.porchDay.valueInk)
    }

    @Test fun pixelWorldGeneratesValidGeometry() {
        val world = genPixelWorld()
        assertTrue("Expected pixel hills", world.hills.isNotEmpty())
        assertTrue("Expected pixel buildings/trees", world.blocks.isNotEmpty())
        assertTrue("Expected pixel windows", world.windows.isNotEmpty())
        assertTrue("Expected pixel torches", world.torches.isNotEmpty())
        assertNotEquals(0, world.windows.count { it.lit })
    }

    @Test fun everyThemeStyleMapsToADistinctRenderer() {
        val renderers = ThemeStyle.entries.map { it.renderer }
        assertEquals("Each ThemeStyle should have its own renderer", ThemeStyle.entries.size, renderers.toSet().size)
        assertEquals(PorchRenderer, ThemeStyle.PORCH.renderer)
        assertEquals(CityRenderer, ThemeStyle.CITY.renderer)
        assertEquals(PixelRenderer, ThemeStyle.PIXEL_8BIT.renderer)
        Themes.all.forEach { t ->
            assertEquals(t.style.renderer, t.renderer)
        }
    }

    @Test fun everyRendererCreatesWorkingHorizonWorld() {
        ThemeStyle.entries.forEach { style ->
            val world = style.renderer.createHorizonWorld()
            repeat(5) { world.flipRandomWindow() }
        }
    }

    @Test fun everyThemeHasValidHeadsUpOverlayColours() {
        val allVariants = Themes.all + Themes.all.mapNotNull { it.night }
        allVariants.forEach { t ->
            val hu = t.headsUp
            assertTrue("headsUp background must be visible for ${t.key}", hu.background.alpha > 0.8f)
            assertTrue("headsUp border must be visible for ${t.key}", hu.border.alpha > 0f)
            assertTrue("headsUp text must be opaque for ${t.key}", hu.text.alpha == 1f)
            assertTrue("headsUp sunTop must be visible for ${t.key}", hu.sunTop.alpha > 0f)
            assertTrue("headsUp sunBottom must be visible for ${t.key}", hu.sunBottom.alpha > 0f)
            assertTrue("headsUp horizon must be visible for ${t.key}", hu.horizon.alpha > 0f)
        }
        assertNotEquals(
            "porchNight headsUp should differ from porchDay",
            Themes.porchDay.headsUp,
            Themes.porchNight.headsUp,
        )
        assertEquals("8-bit overlay should have square corners", 0f, Themes.pixel.cornerScale, 0f)
    }

    @Test fun everyThemeHasValidTimeUpPaletteAndPorchKeepsReferenceColours() {
        val allVariants = Themes.all + Themes.all.mapNotNull { it.night }
        allVariants.forEach { t ->
            val tu = t.timeUp
            assertTrue("paperDay opaque for ${t.key}", tu.paperDay.alpha == 1f)
            assertTrue("paperNight opaque for ${t.key}", tu.paperNight.alpha == 1f)
            assertTrue("inkDay opaque for ${t.key}", tu.inkDay.alpha == 1f)
            assertTrue("inkNight opaque for ${t.key}", tu.inkNight.alpha == 1f)
            assertNotEquals("day ink must contrast with day paper for ${t.key}", tu.paperDay, tu.inkDay)
            assertNotEquals("night ink must contrast with night paper for ${t.key}", tu.paperNight, tu.inkNight)
        }
        // Porch is the reference design for the time's-up drawing.
        val porch = Themes.porchDay.timeUp
        assertEquals(Color(0xFFFBF1E1), porch.paperDay)
        assertEquals(Color(0xFF151C32), porch.paperNight)
        assertEquals("Porch night paper is a wash that starts at paperNight", porch.paperNight, porch.paperNightStops?.first()?.second)
        assertTrue("sunset paper stops run top to bottom", allVariants.all { t -> t.timeUp.paperSunset.map { it.first }.let { it == it.sorted() && it.first() == 0f && it.last() == 1f } })
        assertEquals(Color(0xFF2A2142), porch.inkDay)
        assertEquals(Color(0xFFF3EAFF), porch.inkNight)
    }

    @Test fun paperBrushIsCachedPerPaletteAndScene() {
        val porch = TimeUpPalettes.porch
        val city = TimeUpPalettes.city

        CalmScene.entries.forEach { scene ->
            val first = PaperBrushCache.get(porch, scene)
            val second = PaperBrushCache.get(porch, scene)
            assertSame("Expected cached Brush for porch/$scene", first, second)
        }
        assertNotSame(PaperBrushCache.get(porch, CalmScene.DAY), PaperBrushCache.get(porch, CalmScene.SUNSET))
        assertNotSame(PaperBrushCache.get(porch, CalmScene.SUNSET), PaperBrushCache.get(porch, CalmScene.NIGHT))
        assertNotSame(PaperBrushCache.get(porch, CalmScene.NIGHT), PaperBrushCache.get(city, CalmScene.NIGHT))
        assertSame(PaperBrushCache.get(city, CalmScene.SUNSET), PaperBrushCache.get(city, CalmScene.SUNSET))
    }

    @Test fun screenTimeRankColorsAreAlwaysThreeDistinctColors() {
        Themes.all.forEach { t ->
            Themes.select(t)
            for (colorIdx in t.people.indices) {
                val p = Person(id = "p$colorIdx", name = "Test", avatar = 0, color = colorIdx)
                val colors = t.renderer.screenTimeRankColors(p)
                assertEquals("Expected 3 rank colors for ${t.key}/$colorIdx", 3, colors.size)
                assertEquals("Rank colors must be distinct for ${t.key}/$colorIdx", 3, colors.toSet().size)
            }
        }
    }
}
