package app.screenporch.tv.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import app.screenporch.tv.data.PersonPaints

/**
 * How Screen Porch looks. Two themes share every screen:
 *
 * - Porch (the default): the end of the day seen from a front porch. One warm porch light instead
 *   of neon, house-paint colours, a serif for titles, a neighbourhood of rooftops and trees, a rail
 *   along the bottom. Nothing glows except the porch sign itself.
 * - City lights: the original neon city.
 */
data class Theme(
    val key: String,
    val label: String,
    val ink: Color,
    val quiet: Color,
    /** Primary buttons, step bars, highlights. */
    val accent: Color,
    val onAccent: Color,
    val panel: Color,
    /** Secondary highlights: "done" ticks and the like. */
    val second: Color,
    /** Grown-up things: the "ask a grown-up" screens and their PIN pad. */
    val grownUp: Color,
    val clock: Color,
    val people: List<Long>,
    /** Tube glow on titles and signs (City lights only). */
    val glow: Boolean,
    /** Titles and big numbers. */
    val display: FontFamily,
    /** Small labels in capitals with wide spacing (City lights only). */
    val capsLabels: Boolean,
    /** Corner radius of buttons, in design px (999 = a pill). */
    val buttonRadius: Int,
    /** The neighbourhood from the porch instead of the city skyline. */
    val porch: Boolean,
)

object Themes {
    val porch = Theme(
        key = "porch", label = "Porch",
        ink = Color(0xFFF7EEDF), quiet = Color(0xFFD8CCBA),
        accent = Color(0xFFF2B65E), onAccent = Color(0xFF2B1C0E),
        panel = Color(0xF21B1D29),
        second = Color(0xFF9CC5A1), grownUp = Color(0xFFE9C46A), clock = Color(0xFFF2B65E),
        // sage, brick, mustard, porch-ceiling blue, plum
        people = listOf(0xFF9CC5A1, 0xFFE58C74, 0xFFE9C46A, 0xFF92BCE0, 0xFFC4A0D6),
        glow = false, display = FontFamily.Serif, capsLabels = false, buttonRadius = 16, porch = true,
    )
    val city = Theme(
        key = "city", label = "City lights",
        ink = Color(0xFFFFE6F0), quiet = Color(0xFFE4D8F5),
        accent = Color(0xFFFF8AD6), onAccent = Color(0xFF1A0A2E),
        panel = Color(0xF2120B2E),
        second = Color(0xFF3FF0D0), grownUp = Color(0xFFFFD23D), clock = Color(0xFFFFB36B),
        people = listOf(0xFF3FF0D0, 0xFFFF8AD6, 0xFFFFD23D, 0xFF8B7BFF, 0xFFFF9A6B),
        glow = true, display = TiltNeon, capsLabels = true, buttonRadius = 999, porch = false,
    )
    val all = listOf(porch, city)

    var current by mutableStateOf(porch); private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("family", Context.MODE_PRIVATE)

    /** Read the household's choice (call before the first frame, and from the service). */
    fun load(ctx: Context) = apply(all.firstOrNull { it.key == prefs(ctx).getString("look", null) } ?: porch)

    fun choose(ctx: Context, t: Theme) {
        prefs(ctx).edit().putString("look", t.key).apply()
        apply(t)
    }

    fun next(ctx: Context) = choose(ctx, all[(all.indexOf(current) + 1) % all.size])

    private fun apply(t: Theme) {
        current = t
        PersonPaints.current = t.people
        app.screenporch.tv.data.FolderPaint.porch = t.porch
    }
}

/** Small labels: "STEP 2 OF 6" in City lights, "Step 2 of 6" on the porch. */
fun label(s: String) = if (Themes.current.capsLabels) s.uppercase() else s
