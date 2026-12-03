package app.screenporch.tv.ui

import android.content.Context
import androidx.annotation.FontRes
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
 * The rendering family a theme uses for cards, buttons, tiles, folders, and the sky.
 * Adding a new style makes the compiler flag every surface that needs a branch.
 */
enum class ThemeStyle {
    /** Paper and ink: cream/plum cards with ink outlines, flat shadows, pastel spots, town horizon. */
    PORCH,
    /** Neon city: translucent dark panels, glowing borders/text, neon tubes, city skyline. */
    CITY,
    /** Retro 8-bit: sharp square RPG panels, hard pixel shadows, pixel font, blocky horizon. */
    PIXEL_8BIT,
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
    /** Grown-up things: the "ask a grown-up" screens and their PIN pad. */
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
    /** Show the person's avatar next to the "ask a grown-up" headline. */
    val askHeaderAvatar: Boolean,
    val capsLabels: Boolean,
    /** Corner radius of buttons, in design px (999 = a pill). */
    val buttonRadius: Int,
    /** Profile, category, and chrome icons used by this theme. */
    val icons: IconSet = Glyphs.defaultIcons,
    /** Optional dark-sky variant swapped in automatically when [Themes.dark] is true. */
    val night: Theme? = null,
)

object Themes {
    private val pastels = listOf(0xFFA9D5A9, 0xFFF2B8C9, 0xFFF7D99B, 0xFFB7C9E2, 0xFFD9C4E8) // sage, rose, butter, powder, lilac
    private val porchFolders = mapOf(
        Folder.WATCH to 0xFFA9D5A9,
        Folder.LISTEN to 0xFFF2B8C9,
        Folder.GAMES to 0xFFF7D99B,
        Folder.SOCIAL to 0xFFD9C4E8,
        Folder.NEWS to 0xFFE8D3B4,
        Folder.TOOLS to 0xFFB7C9E2,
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
    )
    val porchNight = porchBase.copy(
        ink = Color(0xFFF6EBD6), quiet = Color(0xFFD9D0EE),
        accent = Color(0xFFD9674A), panel = Color(0xFF2B2544),
        second = Color(0xFFA9D5A9), grownUp = Color(0xFFF6EBD6), clock = Color(0xFFF6EBD6),
        scrim = Color(0x8C1F1A33),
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
    )
    private val choices = listOf(porchDay, city, pixel)

    private var chosen by mutableStateOf(porchDay)
    /** Set from the sky: true once it's too dark behind the words for ink on paper. */
    var dark by mutableStateOf(false)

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
        PersonPaints.current = t.people
        FolderPaint.current = t.folders
    }
}

/** Small labels: "STEP 2 OF 6" in City lights, "Step 2 of 6" on the porch. */
fun label(s: String) = if (Themes.current.capsLabels) s.uppercase() else s
