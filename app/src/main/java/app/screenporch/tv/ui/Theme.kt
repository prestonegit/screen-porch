package app.screenporch.tv.ui

import android.content.Context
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

/**
 * How Screen Porch looks. Two themes share every screen:
 *
 * - Porch (the default): the time's-up drawing carried into the whole app. Paper and ink: cream
 *   cards with an ink outline by day, plum cards with cream ink once the sky is dark. One
 *   terracotta accent, soft pastel spots instead of bright colours, nothing glows.
 * - City lights: the original neon city.
 */
data class Theme(
    val key: String,
    val label: String,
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
    /** Over the sky behind setup screens, so words stay readable. */
    val scrim: Color,
    /** Tube glow on titles and signs (City lights only). */
    val glow: Boolean,
    val display: FontFamily,
    /** Body text; null is the system sans. */
    val body: FontFamily?,
    val capsLabels: Boolean,
    /** Corner radius of buttons, in design px (999 = a pill). */
    val buttonRadius: Int,
    /** Paper and ink: ink outlines, pastel spots, a terracotta focus ring. */
    val porch: Boolean,
)

object Themes {
    private val pastels = listOf(0xFFA9D5A9, 0xFFF2B8C9, 0xFFF7D99B, 0xFFB7C9E2, 0xFFD9C4E8) // sage, rose, butter, powder, lilac

    val porchDay = Theme(
        key = "porch", label = "Porch",
        ink = Color(0xFF2A2240), quiet = Color(0xFF5E5470),
        accent = Color(0xFFC4553A), onAccent = Color(0xFFFFF8EC),
        panel = Color(0xFFFBF3E3),
        second = Color(0xFF5E8F5E), grownUp = Color(0xFF2A2240), clock = Color(0xFF2A2240),
        people = pastels, scrim = Color(0x8CF6EBD6),
        glow = false, display = Fraunces, body = Figtree, capsLabels = false, buttonRadius = 20, porch = true,
    )
    val porchNight = porchDay.copy(
        ink = Color(0xFFF6EBD6), quiet = Color(0xFFD9D0EE),
        accent = Color(0xFFD9674A), panel = Color(0xFF2B2544),
        second = Color(0xFFA9D5A9), grownUp = Color(0xFFF6EBD6), clock = Color(0xFFF6EBD6),
        scrim = Color(0x8C1F1A33),
    )
    val city = Theme(
        key = "city", label = "City lights",
        ink = Color(0xFFFFE6F0), quiet = Color(0xFFE4D8F5),
        accent = Color(0xFFFF8AD6), onAccent = Color(0xFF1A0A2E),
        panel = Color(0xF2120B2E),
        second = Color(0xFF3FF0D0), grownUp = Color(0xFFFFD23D), clock = Color(0xFFFFB36B),
        people = listOf(0xFF3FF0D0, 0xFFFF8AD6, 0xFFFFD23D, 0xFF8B7BFF, 0xFFFF9A6B),
        scrim = Color(0x990A0720),
        glow = true, display = TiltNeon, body = null, capsLabels = true, buttonRadius = 999, porch = false,
    )
    private val choices = listOf(porchDay, city)

    private var chosen by mutableStateOf(porchDay)
    /** Set from the sky: true once it's too dark behind the words for ink on paper. */
    var dark by mutableStateOf(false)

    val current: Theme get() = if (chosen.porch) (if (dark) porchNight else porchDay) else chosen
    val all get() = choices

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("family", Context.MODE_PRIVATE)

    /** Read the household's choice (call before the first frame, and from the service). */
    fun load(ctx: Context) = apply(choices.firstOrNull { it.key == prefs(ctx).getString("look", null) } ?: porchDay)

    fun choose(ctx: Context, t: Theme) {
        prefs(ctx).edit().putString("look", t.key).apply()
        apply(t)
    }

    fun next(ctx: Context) = choose(ctx, choices[(choices.indexOfFirst { it.key == chosen.key } + 1) % choices.size])

    private fun apply(t: Theme) {
        chosen = t
        PersonPaints.current = t.people
        FolderPaint.porch = t.porch
    }
}

/** Small labels: "STEP 2 OF 6" in City lights, "Step 2 of 6" on the porch. */
fun label(s: String) = if (Themes.current.capsLabels) s.uppercase() else s
