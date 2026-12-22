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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
internal const val HORIZON = 930f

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
    // How much of each painted landscape shows (painted themes crossfade between four paintings as the day turns).
    val kNight: Float = 0f,
    val kMorning: Float = 0f,
    val kDay: Float = 0f,
    val kEvening: Float = 0f,
) {
    /** In daylight, neon tubes get a dark backing and a shadow so they keep their contrast. */
    val daylit get() = night < 0.5f
}

private val SKY_POS = floatArrayOf(0f, .32f, .55f, .7f, .86f, 1f)

/** The four time-of-day skies a theme uses. */
data class SkyPalette(
    val night: SkyLook,
    val morning: SkyLook,
    val day: SkyLook,
    val evening: SkyLook,
)

object Skies {
    private fun c(v: Long) = Color(v)
    private val palette: SkyPalette get() = Themes.current.sky
    val night get() = palette.night
    val morning get() = palette.morning
    val day get() = palette.day
    val evening get() = palette.evening

    // The porch: muted, low-saturation skies in the spirit of the painted time's-up scene.
    val porchPalette = SkyPalette(
        night = SkyLook(
            stops = listOf(c(0xFF0D1426), c(0xFF131C33), c(0xFF1A2540), c(0xFF222E4A), c(0xFF2A3753), c(0xFF2A3753)),
            far = c(0xFF2A3360), near = c(0xFF10152C), windows = 1f, cloud = Color.Transparent,
            stars = .8f, moon = 1f, sol = 0f, dawnSun = 0f, duskSun = 0f, scrim = 0f,
            ground = Color(0x5903050C), night = 1f, mid = c(0xFF212A50), lawn = c(0xFF181E3C), sun = c(0xFFF3C48F), kNight = 1f,
        ),
        morning = SkyLook(
            stops = listOf(c(0xFF5E7FA3), c(0xFF8CA3B6), c(0xFFC4B7B5), c(0xFFE8CBB2), c(0xFFF5DFC4), c(0xFFF5DFC4)),
            far = c(0xFFB0BB9E), near = c(0xFF4A586E), windows = .45f, cloud = Color(0xCCF6E3D2),
            stars = .1f, moon = 0f, sol = 0f, dawnSun = .9f, duskSun = 0f, scrim = 0f,
            ground = Color(0x4003050C), night = 0f, mid = c(0xFF819878), lawn = c(0xFF8EA383), sun = c(0xFFF6D9A8), kMorning = 1f,
        ),
        day = SkyLook(
            stops = listOf(c(0xFF9CC4DE), c(0xFFB4D4E6), c(0xFFCFE2EC), c(0xFFE4EEF0), c(0xFFF2F1E8), c(0xFFF2F1E8)),
            far = c(0xFFA9C4BC), near = c(0xFF4F7556), windows = 0f, cloud = Color(0xE6FFFFFF),
            stars = 0f, moon = 0f, sol = 1f, dawnSun = 0f, duskSun = 0f, scrim = 0f,
            ground = Color(0x2603050C), night = 0f, mid = c(0xFF7FA486), lawn = c(0xFF6E9A6E), sun = c(0xFFF8E7BC), kDay = 1f,
        ),
        evening = SkyLook(
            stops = listOf(c(0xFF3A4468), c(0xFF6A6C8C), c(0xFFA98B94), c(0xFFD9A58A), c(0xFFEFC59A), c(0xFFEFC59A)),
            far = c(0xFF8D7EA3), near = c(0xFF3B3A55), windows = .55f, cloud = Color(0xB3FFC8A8),
            stars = .2f, moon = 0f, sol = 0f, dawnSun = 0f, duskSun = .95f, scrim = 0f,
            ground = Color(0x4003050C), night = 0f, mid = c(0xFF6A6287), lawn = c(0xFF4A4766), sun = c(0xFFF3C48F), kEvening = 1f,
        ),
    )

    val cityPalette = SkyPalette(
        night = SkyLook(
            stops = listOf(c(0xFF05040D), c(0xFF0A0720), c(0xFF160B2F), c(0xFF27103F), c(0xFF3A1550), c(0xFF4A1A5E)),
            far = c(0xFF1E0F38), near = c(0xFF07040E), windows = 1f, cloud = Color.Transparent,
            stars = 1f, moon = 1f, sol = 0f, dawnSun = 0f, duskSun = 0f, scrim = 0f,
            ground = Color(0x8C04020C), night = 1f, kNight = 1f,
        ),
        morning = SkyLook(
            stops = listOf(c(0xFF13245A), c(0xFF2A4A8E), c(0xFF5A70B8), c(0xFFCE92AE), c(0xFFFFDCAE), c(0xFFFFE6C2)),
            far = c(0xFF5A62A0), near = c(0xFF1A2048), windows = .55f, cloud = Color(0x4DFFC4D2),
            stars = .25f, moon = 0f, sol = 0f, dawnSun = .8f, duskSun = 0f, scrim = .7f,
            ground = Color(0x8C04020C), night = 0f, kMorning = 1f,
        ),
        day = SkyLook(
            stops = listOf(c(0xFF1C78DC), c(0xFF3593EC), c(0xFF63B2F4), c(0xFF9AD1F9), c(0xFFC9EAFD), c(0xFFEAF8FF)),
            far = c(0xFF8FB8E0), near = c(0xFF4D7FB8), windows = .35f, cloud = Color(0xBFFFFFFF),
            stars = 0f, moon = 0f, sol = 1f, dawnSun = 0f, duskSun = 0f, scrim = 0f,
            ground = Color(0x730A1E46), night = 0f, winTint = 1f, kDay = 1f,
        ),
        evening = SkyLook(
            stops = listOf(c(0xFF1F1745), c(0xFF4A246F), c(0xFFA93A7C), c(0xFFFF7A5C), c(0xFFFFC477), c(0xFFFFD08A)),
            far = c(0xFF6B2A5C), near = c(0xFF2A0F2F), windows = .45f, cloud = Color(0x47FF968C),
            stars = .3f, moon = 0f, sol = 0f, dawnSun = 0f, duskSun = .95f, scrim = .7f,
            ground = Color(0x8C04020C), night = 0f, kEvening = 1f,
        ),
    )

    // Retro 8-bit: punchy NES / PICO-8 inspired skies across the day.
    val pixelPalette = SkyPalette(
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
            kNight = f(a.kNight, b.kNight), kMorning = f(a.kMorning, b.kMorning), kDay = f(a.kDay, b.kDay), kEvening = f(a.kEvening, b.kEvening),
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

/**
 * The soft haze pages with words lay over the landscape. The page only asks for it; the sky paints it into its
 * cached layer, because a full-screen gradient of its own costs the TV box a third of every frame.
 */
class Haze { internal var pages by mutableIntStateOf(0) }

/** What the neon UI needs from the sky: the look, and the shared ambient tick (ms; 0 when still). */
@Immutable
data class SkyEnv(val look: SkyLook, val tick: State<Long>, val animate: Boolean, val haze: Haze = Haze())

val LocalSky = staticCompositionLocalOf<SkyEnv> { error("no sky") }

/** Slow things hold still this long after a button press, so the highlight gets every frame to itself. */
private const val HOLD_MS = 600L

/**
 * Clock for slow idle life (drift, twinkle, beacons): 4 fps, because each tick repaints the whole landscape.
 * It waits while someone is using the remote ([lastInput], elapsedRealtime). Things that cross the sky have
 * their own, smoother clock (see [Flyers]). Stops entirely when [running] is false.
 */
@Composable
fun rememberAmbientTick(running: Boolean, lastInput: () -> Long = { 0L }): State<Long> {
    val pressed by androidx.compose.runtime.rememberUpdatedState(lastInput)
    return produceState(0L, running) {
        while (running) {
            if (android.os.SystemClock.elapsedRealtime() - pressed() >= HOLD_MS || value == 0L) value = System.currentTimeMillis()
            kotlinx.coroutines.delay(250)
        }
    }
}

/* ---------------------------------------------------------------- stars & clouds */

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
    val renderer = Themes.current.renderer
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val world = remember(renderer) { renderer.createHorizonWorld(ctx) }
    var winVersion by remember { mutableIntStateOf(0) }
    val intro = remember { Animatable(if (animate) 0f else 3f) }
    LaunchedEffect(introKey) {
        if (animate) {
            intro.snapTo(0f)
            intro.animateTo(2.4f, tween(2400, easing = LinearEasing))
        }
    }
    // Someone across town turns a light on, someone else turns one off.
    val windowsShow = look0.windows * (1f - look0.winTint) > 0f
    LaunchedEffect(animate, world, windowsShow) {
        while (animate && windowsShow) {
            kotlinx.coroutines.delay(1300)
            world.flipRandomWindow()
            winVersion++
        }
    }

    // Windows come on in small steps, and by day not at all: each step repaints the landscape.
    val introStep by remember { androidx.compose.runtime.derivedStateOf { kotlin.math.floor(intro.value * 12f) / 12f } }

    val haze = LocalSky.current.haze
    val hazy by androidx.compose.animation.core.animateFloatAsState(if (haze.pages > 0) 1f else 0f, tween(if (animate) 320 else 0), label = "haze")
    val hazeColor = Themes.current.scrim

    Box(modifier.fillMaxSize()) {
    // The whole landscape in one cached layer: while only the highlight or the words move, the GPU copies one
    // picture instead of stacking sky, clouds and land again for every frame.
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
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
                    with(renderer) { drawMoonAndHighSun(look) }
                }
                with(renderer) { drawLowSuns(look) }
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
        if (look.sol > 0.02f && renderer.showMiddayRays) {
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
                            with(renderer) { drawCloud(it.x, it.y, it.w, it.h, look.cloud) }
                        }
                    }
                }
            }
        }
        if (busy > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = busy }) {
        // Twinkles and fireflies, drawn directly (tiny areas, no layers).
        Twinkles(look, tick)
        // Horizon (town, city skyline, or pixel world). A layer covering only the bottom; redraws when a window flips.
        Canvas(band(CITY_TOP, DH - CITY_TOP).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            winVersion // read so a flip redraws
            val iv = if (windowsShow) introStep else 3f
            design {
                translate(0f, -CITY_TOP) {
                    with(world) { drawHorizon(look, iv) }
                }
            }
        }
        // Antenna beacons / porch lamps / village torches.
        Canvas(band(CITY_TOP, DH - CITY_TOP)) {
            val t = tick.value
            design {
                translate(0f, -CITY_TOP) {
                    with(world) { drawHorizonLights(look, t) }
                }
            }
        }
        }
        if (hazy > 0f) Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(0f to hazeColor, .7f to hazeColor.copy(alpha = hazeColor.alpha * .55f), 1f to Color.Transparent), alpha = hazy)
        }
    }
    // Over the cached landscape, so a bird's wingbeat never repaints it. They all stay above the land.
    if (busy > 0f) Flyers(look, animate, Modifier.graphicsLayer { alpha = busy * (1f - hazeColor.alpha * .9f * hazy) })
    }
}

/** Top of the painted landscape band (the oak's crown, the city's spire), in design px. */
private const val CITY_TOP = 440f

private fun DrawScope.drawStars(list: List<SkyStar>, look: SkyLook, k: Float = 1f) {
    if (look.stars <= 0f) return
    list.forEach { s ->
        // By day only the top of the sky keeps a few stars.
        val fade = 1f - (1f - look.night) * (s.y / (HORIZON * .55f)).coerceIn(0f, 1f)
        val a = s.a * look.stars * fade * k
        if (a > .02f) drawCircle(Color.White.copy(alpha = a), s.r, Offset(s.x, s.y))
    }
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

/* ---------------------------------------------------------------- plane, birds, shooting stars */

private val FIREFLIES = Random(9).let { rnd -> List(16) { Offset(80f + rnd.nextFloat() * 1760f, 840f + rnd.nextFloat() * 130f) } }

/** Plane, birds and shooting stars. Their clock runs at 30 fps, and only while something is crossing. */
@Composable
private fun Flyers(look: SkyLook, animate: Boolean, modifier: Modifier) {
    var crossingUntil by remember { mutableLongStateOf(0L) }
    val clock = produceState(0L, animate, crossingUntil) {
        var last = 0L
        while (animate && System.currentTimeMillis() < crossingUntil) androidx.compose.runtime.withFrameMillis { t ->
            if (t - last >= 30) { last = t; value = System.currentTimeMillis() }
        }
        value = 0L
    }
    var planeAt by remember { mutableLongStateOf(0L) }
    var planeLtr by remember { mutableStateOf(true) }
    var planeY by remember { mutableStateOf(200f) }
    var birdsAt by remember { mutableLongStateOf(0L) }
    var birdY by remember { mutableStateOf(220f) }
    val shoot = remember { Animatable(0f) }
    var shootFrom by remember { mutableStateOf(Offset.Zero) }
    val morning = look.dawnSun > .4f
    val night = look.night > .5f

    val plane = Themes.current.renderer.showPlane
    LaunchedEffect(animate, plane) {
        if (!animate || !plane) { planeAt = 0L; return@LaunchedEffect }
        kotlinx.coroutines.delay(6000)
        while (true) {
            planeLtr = Random.nextBoolean(); planeY = 110f + Random.nextFloat() * 170f
            planeAt = System.currentTimeMillis()
            crossingUntil = maxOf(crossingUntil, planeAt + 34_000L)
            kotlinx.coroutines.delay(120_000L + Random.nextLong(120_000L)) // every 2–4 min
        }
    }
    LaunchedEffect(animate, morning) {
        if (!animate || !morning) return@LaunchedEffect
        kotlinx.coroutines.delay(4000)
        while (true) {
            birdY = 158f + Random.nextFloat() * 12f // between the clock and the page's title, never through the words
            birdsAt = System.currentTimeMillis()
            crossingUntil = maxOf(crossingUntil, birdsAt + 22_000L)
            kotlinx.coroutines.delay(90_000L + Random.nextLong(90_000L)) // every 1.5–3 min
        }
    }
    LaunchedEffect(animate, night) {
        if (!animate || !night) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(5000)
            if (Random.nextFloat() < .4f) {
                shootFrom = Offset(200f + Random.nextFloat() * 1300f, 60f + Random.nextFloat() * 240f)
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

    Canvas(modifier.fillMaxSize()) {
        val now = clock.value
        design {
            // plane: red + white strobes, 34 s across
            if (plane && planeAt > 0 && now > 0) {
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

@Composable
private fun Twinkles(look: SkyLook, tick: State<Long>) {
    val night = look.night > .5f
    Canvas(Modifier.fillMaxSize()) {
        val now = tick.value
        design {
            if (look.stars > 0.02f) {
                val tw = if (now == 0L) .8f else .45f + .55f * (.5f + .5f * sin(now / 3200.0 * 2 * PI).toFloat())
                drawStars(TWINKLERS, look, tw)
            }
            // fireflies over the lawn on porch nights
            if (Themes.current.renderer.showFireflies && night && now > 0) {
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
        }
    }
}
