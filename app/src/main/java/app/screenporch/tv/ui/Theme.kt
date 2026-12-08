package app.screenporch.tv.ui

import android.content.Context
import androidx.annotation.FontRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.screenporch.tv.R
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.FolderPaint
import app.screenporch.tv.data.PersonPaints
import app.screenporch.tv.sky.Skies
import app.screenporch.tv.sky.SkyPalette
import app.screenporch.tv.ui.render.CityRenderer
import app.screenporch.tv.ui.render.PixelRenderer
import app.screenporch.tv.ui.render.PorchRenderer
import app.screenporch.tv.ui.render.ThemeRenderer
import kotlin.math.roundToInt

/** Titles on the porch: Fraunces (SIL OFL), soft and upright. */
@OptIn(ExperimentalTextApi::class)
val Fraunces = FontFamily(
    Font(
        R.font.fraunces, FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(600), FontVariation.Setting("opsz", 72f),
            FontVariation.Setting("SOFT", 100f), FontVariation.Setting("WONK", 0f),
        ),
    ),
)

/** Everything else on the porch: Figtree (SIL OFL). */
@OptIn(ExperimentalTextApi::class)
val Figtree = FontFamily(
    listOf(400, 500, 600).map { w ->
        Font(R.font.figtree, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)

/** Crisp 8-bit pixel body face: Pixelify Sans (SIL OFL). */
@OptIn(ExperimentalTextApi::class)
val PixelifySans = FontFamily(
    listOf(400, 500, 600, 700).map { w ->
        Font(R.font.pixelify_sans, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)

/** Razor-sharp 8-bit display & numeral face: Silkscreen (SIL OFL). */
val Silkscreen = FontFamily(Font(R.font.silkscreen, FontWeight.Normal))

/**
 * The drawing family a theme uses for cards, buttons, tiles, folders and the horizon.
 * Only branch on this where the *drawing itself* differs — all such drawing lives behind
 * [ThemeRenderer] in `ui/render/`. Sizes, corners, spacing and colours belong in [Theme] fields
 * so themes that share a style (or a future style) pick them up.
 *
 * See `docs/THEMES.md` for how to add a palette-only theme versus a new drawing style.
 */
enum class ThemeStyle {
    /** Paper and ink: cream/plum cards with ink outlines, flat shadows, pastel spots, town horizon. */
    PORCH,
    /** Neon city: translucent dark panels, glowing borders/text, neon tubes, city skyline. */
    CITY,
    /** Retro 8-bit: sharp square RPG panels, hard pixel shadows, pixel font, blocky horizon. */
    PIXEL_8BIT,
}

/** The single lookup mapping each [ThemeStyle] to its [ThemeRenderer]. */
val ThemeStyle.renderer: ThemeRenderer
    get() = when (this) {
        ThemeStyle.PORCH -> PorchRenderer
        ThemeStyle.CITY -> CityRenderer
        ThemeStyle.PIXEL_8BIT -> PixelRenderer
    }

/** Colours for the [app.screenporch.tv.HeadsUp] accessibility overlay badge. */
data class HeadsUpPalette(
    val background: Color,
    val border: Color,
    val text: Color,
    val sunTop: Color,
    val sunBottom: Color,
    val horizon: Color,
)

/** Colours for the time's-up scene ([DrawnScene] and [TimeUpScreen]). */
data class TimeUpPalette(
    val paperDay: Color,
    val paperNight: Color,
    val inkDay: Color,
    val inkNight: Color,
    val hillFar: Color,
    val hillNear: Color,
    val sun: Color,
    val tree: Color,
    val kite: Color,
    val cloud: Color,
    val moon: Color,
    val easelCanvas: Color,
    val paintingHill: Color,
    val paintingSun: Color,
    val paintingTree: Color,
    val woodPalette: Color,
    val dab1: Color,
    val dab2: Color,
    val dab3: Color,
    val dab4: Color,
    // The calm scenes added for the beta: a sunset beach, and a night city beyond the easel.
    // Defaults are the Porch reference colours, so a theme only restates what it wants to change.
    /** Sunset paper, top to bottom. */
    val paperSunset: List<Pair<Float, Color>> = listOf(
        0f to Color(0xFFB2A1C2), .38f to Color(0xFFE9B1AB), .60f to Color(0xFFFFC28F), 1f to Color(0xFFFFE6C2),
    ),
    /** Night paper as a top-to-bottom wash; null paints flat [paperNight]. */
    val paperNightStops: List<Pair<Float, Color>>? = null,
    val sunsetSun: Color = Color(0xFFFF9E69),
    val sea: Color = Color(0xFF8199AE),
    val foam: Color = Color(0xFFFFD88E),
    val sand: Color = Color(0xFFE8C08E),
    val shell: Color = Color(0xFFF8D7BB),
    val cityFar: Color = Color(0xFF404A65),
    val cityNear: Color = Color(0xFF253249),
    val cityWindow: Color = Color(0xFFFFD39A),
    val terrace: Color = Color(0xFF292D43),
    val paintingMoon: Color = Color(0xFFFFD89B),
    val paletteHole: Color = Color(0xFF353049),
)

object TimeUpPalettes {
    /** Reference design for Porch: warm paper by day, a sunset wash, a dusky blue night, soft painted washes. */
    val porch = TimeUpPalette(
        paperDay = Color(0xFFFBF1E1),
        paperNight = Color(0xFF151C32),
        inkDay = Color(0xFF2A2142),
        inkNight = Color(0xFFF3EAFF),
        hillFar = Color(0xFF9ED9A8),
        hillNear = Color(0xFF7CC48C),
        sun = Color(0xFFFFD36B),
        tree = Color(0xFF6FBF7E),
        kite = Color(0xFFFF8AD6),
        cloud = Color(0xFFFFFFFF),
        moon = Color(0xFFFFDCAF),
        easelCanvas = Color(0xFF323650),
        paintingHill = Color(0xFF6FBF7E),
        paintingSun = Color(0xFFFFD36B),
        paintingTree = Color(0xFF4E9E62),
        woodPalette = Color(0xFFC5A183),
        dab1 = Color(0xFFEFAA7D),
        dab2 = Color(0xFF88B8B2),
        dab3 = Color(0xFFE7BE77),
        dab4 = Color(0xFF8A96B7),
        paperNightStops = listOf(0f to Color(0xFF151C32), .65f to Color(0xFF282B45), 1f to Color(0xFF3A3049)),
    )

    /** Neon city: cool dusk-blue paper by day, midnight violet by night, bright neon washes. */
    val city = TimeUpPalette(
        paperDay = Color(0xFF1A254B),
        paperNight = Color(0xFF0A0720),
        inkDay = Color(0xFFFFE6F0),
        inkNight = Color(0xFFFFE6F0),
        hillFar = Color(0xFF3FF0D0),
        hillNear = Color(0xFF8B7BFF),
        sun = Color(0xFFFFD23D),
        tree = Color(0xFF3FF0D0),
        kite = Color(0xFFFF8AD6),
        cloud = Color(0xFFEAF8FF),
        moon = Color(0xFFFFE08A),
        easelCanvas = Color(0xFF1E0F38),
        paintingHill = Color(0xFF3FF0D0),
        paintingSun = Color(0xFFFFD23D),
        paintingTree = Color(0xFF8B7BFF),
        woodPalette = Color(0xFFFF9A6B),
        dab1 = Color(0xFFFF8AD6),
        dab2 = Color(0xFF3FF0D0),
        dab3 = Color(0xFFFFD23D),
        dab4 = Color(0xFF8B7BFF),
    )

    /** Retro 8-bit: punchy PICO-8 daytime sky, banded sunset beach, and deep midnight navy. */
    val pixel = TimeUpPalette(
        paperDay = Color(0xFF5FCDE4),
        paperNight = Color(0xFF090E1C),
        inkDay = Color(0xFF1D2B53),
        inkNight = Color(0xFFFFF1E8),
        hillFar = Color(0xFF00E436),
        hillNear = Color(0xFF008751),
        sun = Color(0xFFFFEC27),
        tree = Color(0xFF008751),
        kite = Color(0xFFFF004D),
        cloud = Color(0xFFFFF1E8),
        moon = Color(0xFFFFEC27),
        easelCanvas = Color(0xFF1D2B53),
        paintingHill = Color(0xFF00E436),
        paintingSun = Color(0xFFFFEC27),
        paintingTree = Color(0xFF008751),
        woodPalette = Color(0xFFFFA300),
        dab1 = Color(0xFFFF004D),
        dab2 = Color(0xFF29ADFF),
        dab3 = Color(0xFFFFEC27),
        dab4 = Color(0xFF00E436),
        paperSunset = listOf(
            0f to Color(0xFF83769C),
            .35f to Color(0xFFFF77A8),
            .62f to Color(0xFFFFA300),
            1f to Color(0xFFFFCCAA),
        ),
        sunsetSun = Color(0xFFFFEC27),
        sea = Color(0xFF29ADFF),
        foam = Color(0xFFFFEC27),
        sand = Color(0xFFFFCCAA),
        shell = Color(0xFFFFF1E8),
    )
}

/**
 * How Screen Porch looks. Themes share every screen and register in [Themes.choices]:
 *
 * - Porch (the default): the time's-up drawing carried into the whole app. Paper and ink: cream
 *   cards with an ink outline by day, plum cards with cream ink once the sky is dark. One
 *   terracotta accent, soft pastel spots instead of bright colours, nothing glows.
 * - City lights: the original neon city.
 */
data class Theme(
    val key: String,
    val label: String,
    val style: ThemeStyle,
    val ink: Color,
    val quiet: Color,
    /** The one accent: primary buttons, focus, progress. */
    val accent: Color,
    val onAccent: Color,
    val panel: Color,
    /** "Done" ticks and the like. */
    val second: Color,
    /** Caretaker things: the "ask a caretaker" screens and their PIN pad. */
    val grownUp: Color,
    val clock: Color,
    /** Person colours (spot fills on the porch, tubes in the city). */
    val people: List<Long>,
    /** Folder colours keyed by [Folder]. */
    val folders: Map<Folder, Long>,
    /** Over the sky behind setup screens, so words stay readable. */
    val scrim: Color,
    /** Tube glow on titles and signs (City lights only). */
    val glow: Boolean,
    val display: FontFamily,
    /** Body text; null is the system sans. */
    val body: FontFamily?,
    /** Font resource used by the [app.screenporch.tv.HeadsUp] accessibility overlay. */
    @FontRes val headsupFont: Int,
    /** Whether display text uses SemiBold weight by default. */
    val displayBold: Boolean,
    /** Soft drop shadow behind plain words to keep them readable over bright skies. */
    val textShadow: Boolean,
    /** Whether accent/folder colours are used directly on text (false = always use [ink]). */
    val coloredText: Boolean,
    /** Show the person's avatar next to the "ask a caretaker" headline. */
    val askHeaderAvatar: Boolean,
    val capsLabels: Boolean,
    /** Corner radius of buttons, in design px (999 = a pill). */
    val buttonRadius: Int,
    /** Time-of-day skies. Themes that share a style can still have their own sky. */
    val sky: SkyPalette,
    /** Multiplies rounded corners on panels, tiles, switches and badges (1 = as designed, 0 = square). */
    val cornerScale: Float = 1f,
    /** Multiplies big display numbers and titles (clock, PIN digits, totals) for wide faces. */
    val displayScale: Float = 1f,
    /** Extra letter spacing for body text, in sp (0 = the font's own). */
    val bodyTracking: Float = 0f,
    /** Letter spacing for flat (non-glowing) display text, in em. */
    val displayTracking: Float = -0.01f,
    /** Blur of the text shadow when [textShadow] is on (0 = a hard offset shadow). */
    val textShadowBlur: Float = 12f,
    /** Text shadows and the flat drop shadow under focused cards. */
    val shadow: Color = Color(0xCC0A0720),
    /** The "N min left" badge on the home screen. */
    val badge: Color = accent,
    /** Big values inside pickers (the session length). */
    val valueInk: Color = ink,
    /** The knob of a switch that's on. */
    val knob: Color = Color(0xFF0A0720),
    /** Profile, category, and chrome icons used by this theme. */
    val icons: IconSet = Glyphs.defaultIcons,
    /** Colours for the [app.screenporch.tv.HeadsUp] overlay badge. */
    val headsUp: HeadsUpPalette = HeadsUpPalette(
        background = panel.copy(alpha = 0.96f),
        border = accent,
        text = ink,
        sunTop = clock,
        sunBottom = accent,
        horizon = ink,
    ),
    /** Colours for the time's-up drawn scene ([DrawnScene] and [TimeUpScreen]). */
    val timeUp: TimeUpPalette = TimeUpPalettes.porch,
    /** The outline of a resting card (Porch). Night softens it so a dark room isn't a grid of bright lines. */
    val edge: Color = ink,
    /** Optional dark-sky variant swapped in automatically when [Themes.dark] is true. */
    val night: Theme? = null,
) {
    /** The drawing implementation for this theme's [style]. */
    val renderer: ThemeRenderer get() = style.renderer
}

object Themes {
    private val pastels = listOf(0xFFA9D5A9, 0xFFF2B8C9, 0xFFF7D99B, 0xFFB7C9E2, 0xFFD9C4E8) // sage, rose, butter, powder, lilac
    /** The same pastels at dusk: about a fifth darker, so cards don't glare in a dark room. */
    private val duskPastels = listOf(0xFF84A684, 0xFFBD909D, 0xFFC1A979, 0xFF8F9DB0, 0xFFA999B5)
    private val porchFolders = mapOf(
        Folder.WATCH to 0xFFA9D5A9,
        Folder.LISTEN to 0xFFF2B8C9,
        Folder.GAMES to 0xFFF7D99B,
        Folder.SOCIAL to 0xFFD9C4E8,
        Folder.NEWS to 0xFFE8D3B4,
        Folder.TOOLS to 0xFFB7C9E2,
    )
    private val porchDuskFolders = mapOf(
        Folder.WATCH to 0xFF84A684,
        Folder.LISTEN to 0xFFBD909D,
        Folder.GAMES to 0xFFC1A979,
        Folder.SOCIAL to 0xFFA999B5,
        Folder.NEWS to 0xFFB5A58D,
        Folder.TOOLS to 0xFF8F9DB0,
    )
    private val cityFolders = mapOf(
        Folder.WATCH to 0xFF3FF0D0,
        Folder.LISTEN to 0xFF8B7BFF,
        Folder.GAMES to 0xFFFFD23D,
        Folder.SOCIAL to 0xFFFF8AD6,
        Folder.NEWS to 0xFF7FC8FF,
        Folder.TOOLS to 0xFFFF9A6B,
    )
    private val pixelFolders = mapOf(
        Folder.WATCH to 0xFF29ADFF,
        Folder.LISTEN to 0xFFFF77A8,
        Folder.GAMES to 0xFFFFEC27,
        Folder.SOCIAL to 0xFF00E436,
        Folder.NEWS to 0xFFFFA300,
        Folder.TOOLS to 0xFFB5A8D6,
    )

    private val porchBase = Theme(
        key = "porch", label = "Porch", style = ThemeStyle.PORCH,
        ink = Color(0xFF2A2240), quiet = Color(0xFF5E5470),
        accent = Color(0xFFC4553A), onAccent = Color(0xFFFFF8EC),
        panel = Color(0xFFFBF3E3),
        second = Color(0xFF5E8F5E), grownUp = Color(0xFF2A2240), clock = Color(0xFF2A2240),
        people = pastels, folders = porchFolders, scrim = Color(0x8CF6EBD6),
        glow = false, display = Fraunces, body = Figtree, headsupFont = R.font.figtree,
        displayBold = true, textShadow = false, coloredText = false, askHeaderAvatar = false,
        capsLabels = false, buttonRadius = 20,
        sky = Skies.porchPalette, shadow = Color(0x402A2240), badge = Color(0xFF2A2240), valueInk = Color(0xFF2A2240),
        headsUp = HeadsUpPalette(
            background = Color(0xF5FBF3E3),
            border = Color(0xFF2A2240),
            text = Color(0xFF2A2240),
            sunTop = Color(0xFFF8E7BC),
            sunBottom = Color(0xFFC4553A),
            horizon = Color(0xFF2A2240),
        ),
        timeUp = TimeUpPalettes.porch,
    )
    val porchNight = porchBase.copy(
        ink = Color(0xFFF6EBD6), quiet = Color(0xFFD9D0EE),
        accent = Color(0xFFD9674A), panel = Color(0xFF2B2544),
        second = Color(0xFFA9D5A9), grownUp = Color(0xFFF6EBD6), clock = Color(0xFFF6EBD6),
        scrim = Color(0x8C1F1A33),
        people = duskPastels, folders = porchDuskFolders, edge = Color(0x52F6EBD6),
        // copy() keeps the day values, so anything derived from ink has to be restated here.
        badge = Color(0xFFF6EBD6), valueInk = Color(0xFFF6EBD6),
        headsUp = HeadsUpPalette(
            background = Color(0xF52B2544),
            border = Color(0x80F6EBD6),
            text = Color(0xFFF6EBD6),
            sunTop = Color(0xFFF3C48F),
            sunBottom = Color(0xFFD9674A),
            horizon = Color(0xFFF6EBD6),
        ),
    )
    val porchDay = porchBase.copy(night = porchNight)

    val city = Theme(
        key = "city", label = "City lights", style = ThemeStyle.CITY,
        ink = Color(0xFFFFE6F0), quiet = Color(0xFFE4D8F5),
        accent = Color(0xFFFF8AD6), onAccent = Color(0xFF1A0A2E),
        panel = Color(0xF2120B2E),
        second = Color(0xFF3FF0D0), grownUp = Color(0xFFFFD23D), clock = Color(0xFFFFB36B),
        people = listOf(0xFF3FF0D0, 0xFFFF8AD6, 0xFFFFD23D, 0xFF8B7BFF, 0xFFFF9A6B),
        folders = cityFolders, scrim = Color(0x990A0720),
        glow = true, display = TiltNeon, body = null, headsupFont = R.font.tilt_neon,
        displayBold = false, textShadow = true, coloredText = true, askHeaderAvatar = true,
        capsLabels = true, buttonRadius = 999,
        sky = Skies.cityPalette, badge = Color(0xFFFFE08A), valueInk = Color(0xFFFFF6D6),
        headsUp = HeadsUpPalette(
            background = Color(0xF50E0922),
            border = Color(0x59FFD23D),
            text = Color(0xFFFFF6D6),
            sunTop = Color(0xFFFFE08A),
            sunBottom = Color(0xFFFF7A8A),
            horizon = Color(0xFFFFD0B8),
        ),
        timeUp = TimeUpPalettes.city,
    )

    val pixel = Theme(
        key = "pixel", label = "8-bit", style = ThemeStyle.PIXEL_8BIT,
        ink = Color(0xFFFFF1E8), quiet = Color(0xFFC2C3C7),
        accent = Color(0xFFFFEC27), onAccent = Color(0xFF1D2B53),
        panel = Color(0xF01D2B53),
        second = Color(0xFF00E436), grownUp = Color(0xFFFFA300), clock = Color(0xFFFFEC27),
        people = listOf(0xFF29ADFF, 0xFFFF004D, 0xFF00E436, 0xFFFFA300, 0xFFFF77A8),
        folders = pixelFolders, scrim = Color(0xB30D1326),
        glow = false, display = Silkscreen, body = PixelifySans, headsupFont = R.font.silkscreen,
        displayBold = false, textShadow = true, coloredText = true, askHeaderAvatar = true,
        capsLabels = true, buttonRadius = 0, icons = Glyphs.pixelIcons,
        sky = Skies.pixelPalette, cornerScale = 0f, displayScale = .78f,
        bodyTracking = 1.5f, displayTracking = .04f, textShadowBlur = 0f,
        shadow = Color(0xCC090E1C), valueInk = Color(0xFFFFF6D6),
        headsUp = HeadsUpPalette(
            background = Color(0xF51D2B53),
            border = Color(0xFFFFEC27),
            text = Color(0xFFFFF1E8),
            sunTop = Color(0xFFFFEC27),
            sunBottom = Color(0xFFFFA300),
            horizon = Color(0xFFFFF1E8),
        ),
        timeUp = TimeUpPalettes.pixel,
    )
    private val choices = listOf(porchDay, city, pixel)

    private var chosen by mutableStateOf(porchDay)
    private var nightSky by mutableStateOf(false)
    /** Set from the sky: true once it's too dark behind the words for ink on paper. */
    var dark: Boolean
        get() = nightSky
        set(v) { if (v != nightSky) { nightSky = v; paint() } }

    val current: Theme get() = if (dark) (chosen.night ?: chosen) else chosen
    val all get() = choices

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("family", Context.MODE_PRIVATE)

    /** Look up a theme by its saved [key], falling back to [porchDay]. */
    fun byKey(key: String?): Theme = choices.firstOrNull { it.key == key } ?: porchDay

    /** The next theme in [choices] after [t] (wraps around). */
    fun nextOf(t: Theme): Theme = choices[(choices.indexOfFirst { it.key == t.key } + 1) % choices.size]

    /** Read the household's choice (call before the first frame, and from the service). */
    fun load(ctx: Context) = select(byKey(prefs(ctx).getString("look", null)))

    fun choose(ctx: Context, t: Theme) {
        prefs(ctx).edit().putString("look", t.key).apply()
        select(t)
    }

    fun next(ctx: Context) = choose(ctx, nextOf(chosen))

    /** Apply [t] in memory without touching SharedPreferences. */
    fun select(t: Theme) {
        chosen = t
        paint()
    }

    /** People and folder colours follow the look in use, night variant included. */
    private fun paint() {
        PersonPaints.current = current.people
        FolderPaint.current = current.folders
    }
}

/** Small labels: "STEP 2 OF 6" in City lights, "Step 2 of 6" on the porch. */
fun label(s: String) = if (Themes.current.capsLabels) s.uppercase() else s

/** A rounded shape of [px] design px, scaled by the theme's [Theme.cornerScale]. */
@Composable @ReadOnlyComposable
fun themedCorners(px: Number): RoundedCornerShape = RoundedCornerShape((px.toFloat() * Themes.current.cornerScale).u)

/** A display size of [px] design px, scaled by the theme's [Theme.displayScale]. */
fun displaySize(px: Int): Int = (px * Themes.current.displayScale).roundToInt()
