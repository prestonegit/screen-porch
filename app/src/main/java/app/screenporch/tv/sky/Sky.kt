package app.screenporch.tv.sky

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import app.screenporch.tv.ui.ThemeStyle
import app.screenporch.tv.ui.Themes
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/*
 * The neon city. Everything is laid out in a 1920×1080 design space and scaled to the screen.
 *
 * Performance: the sky, the city and the clouds each live in their own cached layer
 * (CompositingStrategy.Offscreen), so they're only redrawn when something in them changes —
 * the sky about once a minute, the city when a window light flips. The small moving bits
 * (twinkles, beacons, cloud drift, sun rays, plane, birds) read one shared ~15 fps tick, and
 * that tick only runs while the launcher is on screen and someone has touched the remote
 * recently. When an app is open, nothing here runs at all.
 */

const val DW = 1920f
const val DH = 1080f
private const val HORIZON = 930f

/** One moment of the sky. Everything blends between four of these as the sun moves. */
@Immutable
data class SkyLook(
    val stops: List<Color>, // at SKY_POS
    val far: Color,
    val near: Color,
    val windows: Float,
    val cloud: Color,
    val stars: Float,
    val moon: Float,
    val sol: Float,      // midday sun, high
    val dawnSun: Float,  // striped sun rising on the left
    val duskSun: Float,  // striped sun setting on the right
    val scrim: Float,    // soft dark haze behind the signs
    val ground: Color,
    val night: Float,    // 1 = full night
    val winTint: Float = 0f, // 1 = windows reflect the daytime sky
    val lightsOut: Float = 0f, // 0..1: share of the city's windows switched off for the night, one at a time
    val mid: Color = Color.Transparent,  // porch: the row of houses behind the street
    val lawn: Color = Color.Transparent, // porch: the grass
    val sun: Color = Color.Transparent,  // porch: the sun's fill
) {
    /** In daylight, neon tubes get a dark backing and a shadow so they keep their contrast. */
    val daylit get() = night < 0.5f
}

private val SKY_POS = floatArrayOf(0f, .32f, .55f, .7f, .86f, 1f)

/** The four time-of-day skies for a theme style. */
data class SkyPalette(
    val night: SkyLook,
    val morning: SkyLook,
    val day: SkyLook,
    val evening: SkyLook,
)

object Skies {
    private fun c(v: Long) = Color(v)
    private val palette: SkyPalette get() = when (Themes.current.style) {
        ThemeStyle.PORCH -> porchPalette
        ThemeStyle.CITY -> cityPalette
        ThemeStyle.PIXEL_8BIT -> pixelPalette
    }
    val night get() = palette.night
    val morning get() = palette.morning
    val day get() = palette.day
    val evening get() = palette.evening

    // The porch: muted, low-saturation skies in the spirit of the painted time's-up scene.
    private val porchPalette = SkyPalette(
        night = SkyLook(
            stops = listOf(c(0xFF0D1426), c(0xFF131C33), c(0xFF1A2540), c(0xFF222E4A), c(0xFF2A3753), c(0xFF2A3753)),
            far = c(0xFF1B2338), near = c(0xFF0B101C), windows = 1f, cloud = Color.Transparent,
            stars = .8f, moon = 1f, sol = 0f, dawnSun = 0f, duskSun = 0f, scrim = 0f,
            ground = Color(0x5903050C), night = 1f, mid = c(0xFF131A2B), lawn = c(0xFF0F1A20), sun = c(0xFFF3C48F),
        ),
        morning = SkyLook(
            stops = listOf(c(0xFF5E7FA3), c(0xFF8CA3B6), c(0xFFC4B7B5), c(0xFFE8CBB2), c(0xFFF5DFC4), c(0xFFF5DFC4)),
            far = c(0xFF8E9BAE), near = c(0xFF4A586E), windows = .45f, cloud = Color(0xCCF6E3D2),
            stars = .1f, moon = 0f, sol = 0f, dawnSun = .9f, duskSun = 0f, scrim = 0f,
            ground = Color(0x4003050C), night = 0f, mid = c(0xFF6B7A92), lawn = c(0xFF5D7058), sun = c(0xFFF6D9A8),
        ),
        day = SkyLook(
            stops = listOf(c(0xFF9CC4DE), c(0xFFB4D4E6), c(0xFFCFE2EC), c(0xFFE4EEF0), c(0xFFF2F1E8), c(0xFFF2F1E8)),
            far = c(0xFFB4C4D2), near = c(0xFF6F86A3), windows = 0f, cloud = Color(0xE6F7F3EA),
            stars = 0f, moon = 0f, sol = 1f, dawnSun = 0f, duskSun = 0f, scrim = 0f,
            ground = Color(0x2603050C), night = 0f, mid = c(0xFF95A9BC), lawn = c(0xFF9DBE8D), sun = c(0xFFF8E7BC),
        ),
        evening = SkyLook(
            stops = listOf(c(0xFF3A4468), c(0xFF6A6C8C), c(0xFFA98B94), c(0xFFD9A58A), c(0xFFEFC59A), c(0xFFEFC59A)),
            far = c(0xFF6A6580), near = c(0xFF33324A), windows = .55f, cloud = Color(0xB3F0CDB4),
            stars = .2f, moon = 0f, sol = 0f, dawnSun = 0f, duskSun = .95f, scrim = 0f,
            ground = Color(0x4003050C), night = 0f, mid = c(0xFF4D4A66), lawn = c(0xFF3E4A44), sun = c(0xFFF3C48F),
        ),
    )

    private val cityPalette = SkyPalette(
        night = SkyLook(
            stops = listOf(c(0xFF05040D), c(0xFF0A0720), c(0xFF160B2F), c(0xFF27103F), c(0xFF3A1550), c(0xFF4A1A5E)),
            far = c(0xFF1E0F38), near = c(0xFF07040E), windows = 1f, cloud = Color.Transparent,
            stars = 1f, moon = 1f, sol = 0f, dawnSun = 0f, duskSun = 0f, scrim = 0f,
            ground = Color(0x8C04020C), night = 1f,
        ),
        morning = SkyLook(
            stops = listOf(c(0xFF13245A), c(0xFF2A4A8E), c(0xFF5A70B8), c(0xFFCE92AE), c(0xFFFFDCAE), c(0xFFFFE6C2)),
            far = c(0xFF5A62A0), near = c(0xFF1A2048), windows = .55f, cloud = Color(0x4DFFC4D2),
            stars = .25f, moon = 0f, sol = 0f, dawnSun = .8f, duskSun = 0f, scrim = .7f,
            ground = Color(0x8C04020C), night = 0f,
        ),
        day = SkyLook(
            stops = listOf(c(0xFF1C78DC), c(0xFF3593EC), c(0xFF63B2F4), c(0xFF9AD1F9), c(0xFFC9EAFD), c(0xFFEAF8FF)),
            far = c(0xFF8FB8E0), near = c(0xFF4D7FB8), windows = .35f, cloud = Color(0xBFFFFFFF),
            stars = 0f, moon = 0f, sol = 1f, dawnSun = 0f, duskSun = 0f, scrim = 0f,
            ground = Color(0x730A1E46), night = 0f, winTint = 1f,
        ),
        evening = SkyLook(
            stops = listOf(c(0xFF1F1745), c(0xFF4A246F), c(0xFFA93A7C), c(0xFFFF7A5C), c(0xFFFFC477), c(0xFFFFD08A)),
            far = c(0xFF6B2A5C), near = c(0xFF2A0F2F), windows = .45f, cloud = Color(0x47FF968C),
            stars = .3f, moon = 0f, sol = 0f, dawnSun = 0f, duskSun = .95f, scrim = .7f,
            ground = Color(0x8C04020C), night = 0f,
        ),
    )

    // Retro 8-bit: punchy NES / PICO-8 inspired skies across the day.
    private val pixelPalette = SkyPalette(
        night = SkyLook(
            stops = listOf(c(0xFF090E1C), c(0xFF111B33), c(0xFF1D2B53), c(0xFF253563), c(0xFF2B3E70), c(0xFF2B3E70)),
            far = c(0xFF1A2444), near = c(0xFF13192E), windows = 1f, cloud = Color.Transparent,
            stars = 1f, moon = 1f, sol = 0f, dawnSun = 0f, duskSun = 0f, scrim = 0f,
            ground = Color(0x80090E1C), night = 1f, lawn = c(0xFF0F3B2C), sun = c(0xFFFFEC27),
        ),
        morning = SkyLook(
            stops = listOf(c(0xFF2D4C8E), c(0xFF5272B5), c(0xFF9C7EB5), c(0xFFE69C88), c(0xFFFFCCAA), c(0xFFFFCCAA)),
            far = c(0xFF4A5B8C), near = c(0xFF2A3459), windows = .55f, cloud = Color(0xE6FFF1E8),
            stars = .2f, moon = 0f, sol = 0f, dawnSun = .95f, duskSun = 0f, scrim = .2f,
            ground = Color(0x59090E1C), night = 0f, lawn = c(0xFF1C6B42), sun = c(0xFFFFEC27),
        ),
        day = SkyLook(
            stops = listOf(c(0xFF2078D8), c(0xFF29ADFF), c(0xFF5FCDE4), c(0xFF8BE2F4), c(0xFFC2F2FC), c(0xFFC2F2FC)),
            far = c(0xFF3E6BB5), near = c(0xFF293B6B), windows = .2f, cloud = Color(0xF5FFF1E8),
            stars = 0f, moon = 0f, sol = 1f, dawnSun = 0f, duskSun = 0f, scrim = 0f,
            ground = Color(0x40090E1C), night = 0f, lawn = c(0xFF008751), sun = c(0xFFFFEC27),
        ),
        evening = SkyLook(
            stops = listOf(c(0xFF1D2B53), c(0xFF5E2B6C), c(0xFFB83B68), c(0xFFFF6E4A), c(0xFFFFA300), c(0xFFFFEC27)),
            far = c(0xFF4E2A5E), near = c(0xFF26173B), windows = .65f, cloud = Color(0xD9FFCCAA),
            stars = .25f, moon = 0f, sol = 0f, dawnSun = 0f, duskSun = 1f, scrim = .25f,
            ground = Color(0x66090E1C), night = 0f, lawn = c(0xFF1D4F35), sun = c(0xFFFFA300),
        ),
    )

    fun lerp(a: SkyLook, b: SkyLook, t: Float): SkyLook {
        fun f(x: Float, y: Float) = x + (y - x) * t
        return SkyLook(
            stops = a.stops.zip(b.stops) { x, y -> lerp(x, y, t) },
            far = lerp(a.far, b.far, t), near = lerp(a.near, b.near, t), windows = f(a.windows, b.windows),
            cloud = lerp(a.cloud, b.cloud, t), stars = f(a.stars, b.stars), moon = f(a.moon, b.moon),
            sol = f(a.sol, b.sol), dawnSun = f(a.dawnSun, b.dawnSun), duskSun = f(a.duskSun, b.duskSun),
            scrim = f(a.scrim, b.scrim), ground = lerp(a.ground, b.ground, t), night = f(a.night, b.night), winTint = f(a.winTint, b.winTint),
            lightsOut = f(a.lightsOut, b.lightsOut),
            mid = lerp(a.mid, b.mid, t), lawn = lerp(a.lawn, b.lawn, t), sun = lerp(a.sun, b.sun, t),
        )
    }
}

/** Morning → day → evening → night, keyed to the real sunrise and sunset, blending in between. */
object SkyClock {
    fun look(now: ZonedDateTime, lat: Double, lon: Double): SkyLook {
        val date = now.toLocalDate()
        val useLat = if (lat.isNaN()) 40.0 else lat
        val useLon = if (lon.isNaN()) now.offset.totalSeconds / 240.0 else lon
        val sun = Sun.times(date, useLat, useLon)
        val rise = (sun.rise ?: date.atTime(7, 0).atZone(now.zone).toInstant()).epochSecond
        val set = (sun.set ?: date.atTime(17, 0).atZone(now.zone).toInstant()).epochSecond
        val h = 3600L
        val keys = listOf(
            rise - 75 * 60 to Skies.night,
            rise - 10 * 60 to Skies.morning,
            rise + 5 * h / 2 to Skies.morning,
            rise + 4 * h to Skies.day,
            set - 7 * h / 2 to Skies.day,
            set - 2 * h to Skies.evening,
            set + 10 * 60 to Skies.evening,
            set + 60 * 60 to Skies.night,
        ).sortedBy { it.first }
        val t = now.toEpochSecond()
        if (t <= keys.first().first || t >= keys.last().first) return Skies.night
        val i = keys.indexOfLast { it.first <= t }
        val (t0, a) = keys[i]
        val (t1, b) = keys[i + 1]
        val x = ((t - t0).toFloat() / (t1 - t0).coerceAtLeast(1)).coerceIn(0f, 1f)
        return Skies.lerp(a, b, x * x * (3 - 2 * x))
    }
}

/** What the neon UI needs from the sky: the look, and the shared ambient tick (ms; 0 when still). */
@Immutable
data class SkyEnv(val look: SkyLook, val tick: State<Long>, val animate: Boolean)

val LocalSky = staticCompositionLocalOf<SkyEnv> { error("no sky") }

/** While something is crossing the sky the tick runs smoother. */
private object AmbientRate { @Volatile var fastUntil = 0L }

/**
 * Clock for idle life: 4 fps for slow things (drift, twinkle, beacons), ~11 fps while a plane or
 * birds are crossing. Every frame redraws the whole screen on the GPU, so fewer is kinder.
 * Stops entirely when [running] is false.
 */
@Composable
fun rememberAmbientTick(running: Boolean): State<Long> = produceState(0L, running) {
    while (running) {
        val now = System.currentTimeMillis()
        value = now
        kotlinx.coroutines.delay(if (now < AmbientRate.fastUntil) 90 else 250)
    }
}

/* ---------------------------------------------------------------- city */

internal class Win(val r: Rect, val color: Color, var lit: Boolean, val delay: Float)

internal class City(val far: Path, val near: Path, val wins: List<Win>, val beacons: List<Offset>)

internal fun genCity(): City {
    val rnd = Random(11)
    fun r() = rnd.nextFloat()
    val wl = DH
    // Far band: wide, even blocks behind the roofs; never taller than 200 near the screen edges.
    val far = Path()
    var x = -20f
    while (x < 1940f) {
        val w = 90 + r() * 90
        val e = abs(x + w / 2 - 960) / 960
        var h = (190 + r() * 70 + 40 * e).coerceAtMost(270f)
        if (x < 120 || x + w > 1800) h = h.coerceAtMost(200f)
        far.addRect(Rect(x, wl - h, x + w, wl))
        x += w - 6
    }
    val near = Path()
    near.addRect(Rect(-20f, wl - 120f, 1940f, wl)) // street level: no sky shows through at the bottom
    val wins = mutableListOf<Win>()
    val beacons = mutableListOf<Offset>()
    val suns = floatArrayOf(DW * .30f, DW * .72f) // keep antennas off the rising and setting sun
    x = -10f
    var idx = 0
    while (x < 1940f) {
        var w = 60 + r().pow(1.5f) * 140
        if (x + w > 1880f) w = 1950f - x // last building runs off the edge
        val e = abs(x + w / 2 - 960) / 960
        var h = 140 + r() * (70 + 100 * e)
        if (idx % 7 == 3) h += 90 // a landmark tower now and then
        val top = wl - h
        val k = r()
        near.addRect(Rect(x, top, x + w, wl))
        val ax = x + w * .6f
        if (k < .15f && w > 90) { // water tower, centred, on legs with a crossbar
            val tw = 34f
            val tx = x + w * .5f - tw / 2
            near.addRect(Rect(tx, top - 38, tx + tw, top - 12))
            near.moveTo(tx - 3, top - 38); near.lineTo(tx + tw / 2, top - 52); near.lineTo(tx + tw + 3, top - 38); near.close()
            near.addRect(Rect(tx + 3, top - 12, tx + 7, top))
            near.addRect(Rect(tx + tw - 7, top - 12, tx + tw - 3, top))
            near.addRect(Rect(tx + 3, top - 7, tx + tw - 3, top - 5))
        } else if (k < .32f && ax in 200f..1700f && suns.none { abs(it - ax) < 140 }) { // antenna + beacon
            val ah = 40 + r() * 40
            near.addRect(Rect(ax - 3, top - 6, ax + 7, top))
            near.addRect(Rect(ax, top - ah, ax + 4, top))
            beacons += Offset(ax + 2f, top - ah - 2)
        } else if (k < .5f && w > 70) { // stepped top
            near.addRect(Rect(x + w * .2f, top - 24, x + w * .8f, top + 1))
        }
        // Windows: columns centred in the building, stopping above the street shadow.
        val cols = ((w - 16) / 16).toInt().coerceAtLeast(1)
        val gx = (w - (cols - 1) * 16 - 8) / 2
        val p = .15f + r() * .4f
        var wy = top + 16
        while (wy < wl - 90) {
            val floorLit = r() < .12f
            for (c in 0 until cols) {
                val wx = x + gx + c * 16
                if (floorLit && r() < .8f || !floorLit && r() < p) {
                    val col = if (r() < .8f) Color(0xFFFFC66E) else if (r() < .5f) Color(0xFF86DCFF) else Color(0xFFFF8AD6)
                    val delay = .7f + abs(wx - 960) / 960 * 1.1f + r() * .25f
                    wins += Win(Rect(wx, wy, wx + 8, wy + 11), col, r() < .7f, delay)
                }
            }
            wy += 20
        }
        // Buildings touch; now and then an alley wide enough to read as one.
        x += if (r() < .2f) w + 26 else w - 2
        idx++
    }
    return City(far, near, wins, beacons)
}

private class SkyStar(val x: Float, val y: Float, val r: Float, val a: Float)

private val STARS = Random(5).let { rnd ->
    List(220) {
        val s = if (rnd.nextFloat() < .12f) 1.5f else if (rnd.nextFloat() < .4f) 1f else .6f
        SkyStar(rnd.nextFloat() * DW, rnd.nextFloat().pow(1.3f) * HORIZON, s, .35f + rnd.nextFloat() * .65f)
    }
}
private val TWINKLERS = STARS.filterIndexed { i, _ -> i % 5 == 0 }
private val STEADY = STARS.filterIndexed { i, _ -> i % 5 != 0 }

private class Cloud(val x: Float, val y: Float, val w: Float, val h: Float)

private val CLOUDS = listOf(
    Cloud(180f, 610f, 520f, 100f), Cloud(820f, 690f, 380f, 70f), Cloud(1240f, 600f, 600f, 110f),
    Cloud(1560f, 700f, 360f, 64f), Cloud(40f, 720f, 300f, 56f),
)

/** Scale the 1920×1080 design space onto the canvas. */
private inline fun DrawScope.design(block: DrawScope.() -> Unit) =
    (size.width / DW).let { k -> scale(k, k, pivot = Offset.Zero) { block() } }

@Composable
fun NeonSky(look0: SkyLook, tick: State<Long>, animate: Boolean, introKey: Any?, sunRight: Boolean = false, plain: Boolean = false, modifier: Modifier = Modifier) {
    // Plain: just the sky and its stars, for screens full of app tiles (no city, moon, sun or clouds to compete).
    val busy by androidx.compose.animation.core.animateFloatAsState(if (plain) 0f else 1f, tween(450), label = "busy")
    val look = if (busy >= 1f) look0 else look0.copy(
        moon = look0.moon * busy, sol = look0.sol * busy, dawnSun = look0.dawnSun * busy, duskSun = look0.duskSun * busy,
        cloud = look0.cloud.copy(alpha = look0.cloud.alpha * busy), scrim = look0.scrim * busy,
    )
    val style = Themes.current.style
    val city = remember { genCity() }
    val town = remember { genTown() }
    val pixelWorld = remember { genPixelWorld() }
    var winVersion by remember { mutableIntStateOf(0) }
    val intro = remember { Animatable(if (animate) 0f else 3f) }
    LaunchedEffect(introKey) {
        if (animate) {
            intro.snapTo(0f)
            intro.animateTo(2.4f, tween(2400, easing = LinearEasing))
        }
    }
    // Someone across town turns a light on, someone else turns one off.
    LaunchedEffect(animate, style) {
        while (animate) {
            kotlinx.coroutines.delay(1300)
            when (style) {
                ThemeStyle.PORCH -> town.panes[Random.nextInt(town.panes.size)].let { it.lit = !it.lit }
                ThemeStyle.CITY -> city.wins[Random.nextInt(city.wins.size)].let { it.lit = !it.lit }
                ThemeStyle.PIXEL_8BIT -> pixelWorld.windows[Random.nextInt(pixelWorld.windows.size)].let { it.lit = !it.lit }
            }
            winVersion++
        }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val k = maxWidth.value / DW // dp per design px
        // A canvas covering only design rows [top, top+height), drawn in design coordinates.
        fun band(top: Float, height: Float) = Modifier.offset(y = (top * k).dp).fillMaxWidth().height((height * k).dp)

        // Sky: gradient, stars, moon, suns, haze. The one full-screen layer; redraws when the look changes.
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Brush.verticalGradient(*SKY_POS.mapIndexed { i, p -> p to look.stops[i] }.toTypedArray()))
            design {
                drawStars(STEADY, look)
                val sx = if (sunRight) 1660f + 55f - 285f else 0f // profile/PIN screens: moon and sun sit top right
                val sy = if (sunRight) -50f else 0f
                translate(sx, sy) {
                    when (style) {
                        ThemeStyle.PORCH -> {
                            if (look.moon > 0f) drawInkMoon(Offset(285f, 175f), look.moon)
                            if (look.sol > 0f) drawInkSun(Offset(300f, 170f), look.sol, look.sun)
                        }
                        ThemeStyle.CITY -> {
                            if (look.moon > 0f) drawMoon(look.moon)
                            if (look.sol > 0f) drawSol(look.sol)
                        }
                        ThemeStyle.PIXEL_8BIT -> {
                            if (look.moon > 0f) drawPixelMoon(Offset(285f, 175f), look.moon)
                            if (look.sol > 0f) drawPixelSun(Offset(300f, 170f), look.sol, look.sun)
                        }
                    }
                }
                when (style) {
                    ThemeStyle.PORCH -> {
                        if (look.dawnSun > 0f) drawLowPorchSun(DW * .30f, look.dawnSun, look.sun)
                        if (look.duskSun > 0f) drawLowPorchSun(DW * .72f, look.duskSun, look.sun)
                    }
                    ThemeStyle.CITY -> {
                        if (look.dawnSun > 0f) drawStripedSun(DW * .30f, .8f, look.dawnSun, Color(0xFFFFF3C4), Color(0xFFFFA38A))
                        if (look.duskSun > 0f) drawStripedSun(DW * .72f, 1f, look.duskSun, Color(0xFFFFE08A), Color(0xFFFF6A7A))
                    }
                    ThemeStyle.PIXEL_8BIT -> {
                        if (look.dawnSun > 0f) drawPixelSun(Offset(DW * .30f, 830f), look.dawnSun, look.sun)
                        if (look.duskSun > 0f) drawPixelSun(Offset(DW * .72f, 830f), look.duskSun, look.sun)
                    }
                }
                if (look.scrim > 0f) {
                    // an ellipse of soft haze: a circle squashed vertically, so it fades out evenly all round
                    translate(960f, 530f) {
                        scale(1f, 280f / 850f, pivot = Offset.Zero) {
                            drawCircle(Brush.radialGradient(0f to Color(0xFF03061A).copy(alpha = .3f * look.scrim), .55f to Color(0xFF03061A).copy(alpha = .18f * look.scrim), 1f to Color.Transparent, center = Offset.Zero, radius = 850f), 850f, Offset.Zero)
                        }
                    }
                }
            }
        }
        // Midday sun rays: a layer just the size of the rays, turned by the GPU (never redrawn).
        val showRays = when (style) {
            ThemeStyle.PORCH, ThemeStyle.PIXEL_8BIT -> false
            ThemeStyle.CITY -> true
        }
        if (look.sol > 0.02f && showRays) {
            val c = if (sunRight) Offset(1730f, 120f) else Offset(300f, 170f)
            Canvas(
                Modifier
                    .offset(((c.x - 450f) * k).dp, ((c.y - 450f) * k).dp)
                    .size((900f * k).dp)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        alpha = look.sol
                        rotationZ = ((tick.value % 140_000L) / 140_000f) * 360f
                    }
            ) { scale(size.width / 900f, size.height / 900f, pivot = Offset.Zero) { drawRays(Offset(450f, 450f)) } }
        }
        // Clouds: a band-sized layer that drifts.
        if (look.cloud.alpha > 0.02f) {
            Canvas(
                band(480f, 380f).graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    val t = tick.value
                    translationX = if (t == 0L) 0f else sin(t / 110_000.0 * 2 * PI).toFloat() * 80f * size.width / DW
                }
            ) {
                design {
                    translate(0f, -480f) {
                        CLOUDS.forEach {
                            when (style) {
                                ThemeStyle.PORCH -> drawInkCloud(it.x, it.y - it.h * .3f, it.w * .55f, it.h * 1.1f, look.cloud)
                                ThemeStyle.CITY -> drawCloud(it, look.cloud)
                                ThemeStyle.PIXEL_8BIT -> drawPixelCloud(it.x, it.y - it.h * .25f, it.w * .65f, it.h, look.cloud)
                            }
                        }
                    }
                }
            }
        }
        if (busy > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = busy }) {
        // Small moving things, drawn directly (tiny areas, no layers): twinkles, plane, birds, shooting stars.
        AmbientFlyers(look, tick, animate)
        // City + darker street. A layer covering only the bottom; redraws when a window flips.
        Canvas(band(CITY_TOP, DH - CITY_TOP).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            winVersion // read so a flip redraws
            val iv = intro.value
            design {
                translate(0f, -CITY_TOP) {
                    when (style) {
                        ThemeStyle.PORCH -> {
                            drawTown(town, look, iv)
                            drawPorchRail(look)
                        }
                        ThemeStyle.PIXEL_8BIT -> {
                            drawPixelWorld(pixelWorld, look, iv)
                        }
                        ThemeStyle.CITY -> {
                            drawPath(city.far, look.far)
                            drawPath(city.near, look.near)
                            city.wins.forEachIndexed { i, w ->
                                if (!w.lit) return@forEachIndexed
                                // Lights out: each window has its own bedtime, so they go dark one by one in no order.
                                val bedtime = ((i * 2654435761L) % 1000L) / 1000f
                                val out = ((look.lightsOut - bedtime) / .03f).coerceIn(0f, 1f)
                                val a = ((iv - w.delay) / .3f).coerceIn(0f, 1f) * look.windows * (1f - out)
                                if (a > 0f) drawRect(lerp(w.color, Color(0xFFDDF2FF), look.winTint).copy(alpha = a), w.r.topLeft, w.r.size)
                            }
                            drawRect(Brush.verticalGradient(listOf(Color.Transparent, look.ground), startY = DH - 200f, endY = DH), Offset(0f, DH - 200f), Size(DW, 200f))
                        }
                    }
                }
            }
        }
        // Antenna beacons / porch lamps / village torches.
        Canvas(band(CITY_TOP, DH - CITY_TOP)) {
            val t = tick.value
            val p = (t % 2200L) / 2200f
            val a = if (t == 0L) .6f else if (p in .62f..0.8f) 1f else .2f
            design {
                translate(0f, -CITY_TOP) {
                    when (style) {
                        ThemeStyle.PORCH -> {
                            // Porch lamps: steady, warmer as it gets dark.
                            val lit = (.25f + .75f * look.night).coerceAtMost(1f) * (1f - look.lightsOut * .5f)
                            town.lamps.forEach {
                                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC27A).copy(alpha = .35f * lit), Color.Transparent), it, 34f), 34f, it)
                                drawCircle(Color(0xFFFFE2B0).copy(alpha = lit), 4.5f, it)
                            }
                        }
                        ThemeStyle.PIXEL_8BIT -> {
                            // Flickering 8-bit village torches as dusk falls.
                            val lit = (.2f + .8f * look.night).coerceAtMost(1f) * (1f - look.lightsOut * .5f)
                            val flicker = ((t / 240L) % 2L == 0L)
                            pixelWorld.torches.forEachIndexed { i, pos ->
                                val flame = if (flicker xor (i % 2 == 0)) Color(0xFFFFEC27) else Color(0xFFFFA300)
                                drawRect(flame.copy(alpha = lit), Offset(pos.x - 4f, pos.y - 8f), Size(8f, 8f))
                            }
                        }
                        ThemeStyle.CITY -> {
                            city.beacons.forEach {
                                drawCircle(Color(0xFFFF4040).copy(alpha = .25f * a), 8f, it)
                                drawCircle(Color(0xFFFF4040).copy(alpha = a), 4f, it)
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

/** Top of the tallest roof (antennas included), in design px. */
private const val CITY_TOP = 560f

private fun DrawScope.drawStars(list: List<SkyStar>, look: SkyLook, k: Float = 1f) {
    if (look.stars <= 0f) return
    list.forEach { s ->
        // By day only the top of the sky keeps a few stars.
        val fade = 1f - (1f - look.night) * (s.y / (HORIZON * .55f)).coerceIn(0f, 1f)
        val a = s.a * look.stars * fade * k
        if (a > .02f) drawCircle(Color.White.copy(alpha = a), s.r, Offset(s.x, s.y))
    }
}

private fun DrawScope.drawMoon(a: Float) {
    val c = Offset(285f, 175f)
    drawCircle(Brush.radialGradient(listOf(Color(0x40BE96FF).copy(alpha = .35f * a), Color.Transparent), c, 170f), 170f, c)
    drawCircle(Brush.radialGradient(listOf(Color(0x8CFFECC8).copy(alpha = .5f * a), Color.Transparent), c, 90f), 90f, c)
    val moon = Path().apply { addOval(Rect(c, 55f)) }
    val bite = Path().apply { addOval(Rect(Offset(c.x + 24f, c.y - 18f), 53f)) }
    val crescent = Path().apply { op(moon, bite, androidx.compose.ui.graphics.PathOperation.Difference) }
    drawPath(crescent, Color(0xFFFFF1D6).copy(alpha = a))
}

private fun DrawScope.drawSol(a: Float) {
    val c = Offset(300f, 170f)
    drawCircle(Brush.radialGradient(listOf(Color(0x73FFFAE1).copy(alpha = .45f * a), Color.Transparent), c, 300f), 300f, c)
    drawCircle(Brush.radialGradient(listOf(Color(0xE6FFF4BE).copy(alpha = .9f * a), Color.Transparent), c, 140f), 140f, c)
    drawCircle(Brush.radialGradient(0f to Color(0xFFFFFEF5), .55f to Color(0xFFFFFEF5), 1f to Color(0xFFFFF1B8), center = c, radius = 70f), 70f, c, alpha = a)
}

private fun DrawScope.drawRays(c: Offset) {
    val ray = Path()
    var d = 0.0
    while (d < 360.0) {
        val a0 = Math.toRadians(d)
        val a1 = Math.toRadians(d + 4)
        ray.moveTo(c.x, c.y)
        ray.lineTo(c.x + 450f * kotlin.math.cos(a0).toFloat(), c.y + 450f * kotlin.math.sin(a0).toFloat())
        ray.lineTo(c.x + 450f * kotlin.math.cos(a1).toFloat(), c.y + 450f * kotlin.math.sin(a1).toFloat())
        ray.close()
        d += 15.0
    }
    drawPath(ray, Brush.radialGradient(0f to Color(0x33FFFCE6), .12f to Color(0x29FFFCE6), 1f to Color.Transparent, center = c, radius = 450f))
}

/** Retro striped half-sun sitting on the horizon, behind the city. */
private fun DrawScope.drawStripedSun(cx: Float, scale: Float, a: Float, top: Color, bottom: Color) {
    val r = 230f * scale
    val base = HORIZON - 40f // sits up out of the roofs so the stripes show
    val bands = floatArrayOf(0f, .5f, .56f, .66f, .72f, .8f, .86f, .93f, .96f, 1f)
    val clip = Path()
    var i = 0
    while (i + 1 < bands.size) { // solid parts are bands[0..1], [2..3], ...
        clip.addRect(Rect(cx - r, base - r + bands[i] * r, cx + r, base - r + bands[i + 1] * r))
        i += 2
    }
    val disc = Path().apply { addOval(Rect(Offset(cx, base), r)) }
    clipPath(disc) { clipPath(clip) {
        drawCircle(Brush.verticalGradient(listOf(top, bottom), startY = base - r, endY = base), r, Offset(cx, base), alpha = a)
    } }
}

/** A cloud as four overlapping puffs with a flattish bottom. */
private fun DrawScope.drawCloud(c: Cloud, color: Color) {
    val puffs = floatArrayOf(.18f, .62f, .30f, .38f, .38f, .42f, .62f, .45f, .38f, .82f, .65f, .28f)
    var i = 0
    while (i < puffs.size) {
        val cx = c.x + c.w * puffs[i]
        val cy = c.y + c.h * puffs[i + 1]
        val rad = c.h * puffs[i + 2] * 2.4f
        drawCircle(
            Brush.radialGradient(0f to color, .6f to color.copy(alpha = color.alpha * .7f), 1f to Color.Transparent, center = Offset(cx, cy), radius = rad),
            rad, Offset(cx, cy),
        )
        i += 3
    }
}

/* ---------------------------------------------------------------- plane, birds, shooting stars */

private val FIREFLIES = Random(9).let { rnd -> List(16) { Offset(80f + rnd.nextFloat() * 1760f, 840f + rnd.nextFloat() * 130f) } }

@Composable
private fun AmbientFlyers(look: SkyLook, tick: State<Long>, animate: Boolean) {
    var planeAt by remember { mutableLongStateOf(0L) }
    var planeLtr by remember { mutableStateOf(true) }
    var planeY by remember { mutableStateOf(200f) }
    var birdsAt by remember { mutableLongStateOf(0L) }
    var birdY by remember { mutableStateOf(220f) }
    val shoot = remember { Animatable(0f) }
    var shootFrom by remember { mutableStateOf(Offset.Zero) }
    val morning = look.dawnSun > .4f
    val night = look.night > .5f

    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        kotlinx.coroutines.delay(6000)
        while (true) {
            planeLtr = Random.nextBoolean(); planeY = 110f + Random.nextFloat() * 170f
            planeAt = System.currentTimeMillis()
            AmbientRate.fastUntil = planeAt + 34_000L
            kotlinx.coroutines.delay(120_000L + Random.nextLong(120_000L)) // every 2–4 min
        }
    }
    LaunchedEffect(animate, morning) {
        if (!animate || !morning) return@LaunchedEffect
        kotlinx.coroutines.delay(4000)
        while (true) {
            birdY = 160f + Random.nextFloat() * 120f
            birdsAt = System.currentTimeMillis()
            AmbientRate.fastUntil = birdsAt + 22_000L
            kotlinx.coroutines.delay(90_000L + Random.nextLong(90_000L)) // every 1.5–3 min
        }
    }
    LaunchedEffect(animate, night) {
        if (!animate || !night) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(5000)
            if (Random.nextFloat() < .4f) {
                shootFrom = Offset(200f + Random.nextFloat() * 1300f, 60f + Random.nextFloat() * 300f)
                try {
                    shoot.snapTo(0f)
                    shoot.animateTo(1f, tween(900, easing = androidx.compose.animation.core.EaseIn))
                } finally {
                    // if night ends mid-streak, don't leave it frozen in the sky
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { shoot.snapTo(0f) }
                }
            }
        }
    }

    Canvas(Modifier.fillMaxSize()) {
        val now = tick.value
        design {
            if (look.stars > 0.02f) {
                val tw = if (now == 0L) .8f else .45f + .55f * (.5f + .5f * sin(now / 3200.0 * 2 * PI).toFloat())
                drawStars(TWINKLERS, look, tw)
            }
            // plane: red + white strobes, 34 s across
            if (planeAt > 0 && now > 0) {
                val p = (now - planeAt) / 34_000f
                if (p in 0f..1f) {
                    val x = if (planeLtr) -40 + p * 2000 else 1960 - p * 2000
                    val y = planeY - p * 30
                    val red = ((now / 700) % 2 == 0L)
                    val strobe = (now % 1100L) in 980L..1040L
                    drawCircle(Color(0xFFFF4B4B).copy(alpha = if (red) 1f else .15f), 2f, Offset(x, y))
                    drawCircle(Color.White.copy(alpha = if (strobe) 1f else .1f), 2f, Offset(x + if (planeLtr) 15 else -15, y))
                }
            }
            // birds: three little Vs, flapping
            if (birdsAt > 0 && now > 0 && morning) {
                val p = (now - birdsAt) / 22_000f
                if (p in 0f..1f) {
                    val x = 1960 - p * 2080
                    val y = birdY - p * 40
                    listOf(Offset(0f, 14f), Offset(34f, 4f), Offset(56f, 24f)).forEachIndexed { i, o ->
                        val flap = .3f + .7f * abs(sin((now / 500.0 + i * .4) * PI)).toFloat()
                        val bird = Path().apply {
                            moveTo(x + o.x, y + o.y)
                            quadraticTo(x + o.x + 7, y + o.y - 8 * flap, x + o.x + 13, y + o.y)
                            quadraticTo(x + o.x + 19, y + o.y - 8 * flap, x + o.x + 26, y + o.y)
                        }
                        drawPath(bird, Color(0xFF18183A), style = Stroke(2.4f, cap = StrokeCap.Round))
                    }
                }
            }
            // fireflies over the lawn on porch nights
            val showFireflies = when (Themes.current.style) {
                ThemeStyle.PORCH -> true
                ThemeStyle.CITY, ThemeStyle.PIXEL_8BIT -> false
            }
            if (showFireflies && night && now > 0) {
                FIREFLIES.forEachIndexed { i, f ->
                    val blink = sin(now / 1300.0 + i * 1.7).toFloat()
                    if (blink > .2f) {
                        val a = ((blink - .2f) / .8f).coerceIn(0f, 1f)
                        val p = Offset(f.x + 46f * sin(now / 5200.0 + i).toFloat(), f.y + 22f * sin(now / 4300.0 + i * 2).toFloat())
                        drawCircle(Color(0xFFE6F59A).copy(alpha = .22f * a), 11f, p)
                        drawCircle(Color(0xFFF4FFC4).copy(alpha = a), 2.6f, p)
                    }
                }
            }
            // shooting star
            val s = shoot.value
            if (s > 0f && s < 1f && night) {
                val a = if (s < .2f) s / .2f else if (s > .8f) (1 - s) / .2f else 1f
                val head = shootFrom + Offset(420f, 136f) * s
                val tail = head - Offset(171f, 55f)
                drawLine(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = a)), tail, head), tail, head, 2f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
            }
        }
    }
}
