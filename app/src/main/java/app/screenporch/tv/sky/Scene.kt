package app.screenporch.tv.sky

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class Profile { Adult, Kids }

/** The whole look. Every color on screen comes from one of these. */
@Immutable
data class ScenePalette(
    val top: Color,
    val bottom: Color,
    val light: Color,
    val accent: Color,
    val ink: Color,
    val tile: Color,
)

object Palettes {
    // Caretakers: afternoon linen + amber → late-night indigo + neon.
    val adultDay = ScenePalette(
        top = Color(0xFFF6E7CF), bottom = Color(0xFFE2B07E), light = Color(0xFFFFE2A8),
        accent = Color(0xFFB4532A), ink = Color(0xFF2A1A10), tile = Color(0xFFFFF6E8),
    )
    val adultNight = ScenePalette(
        top = Color(0xFF07061A), bottom = Color(0xFF191039), light = Color(0xFFFF3E9A),
        accent = Color(0xFF39D7FF), ink = Color(0xFFF1EBFF), tile = Color(0xFF1C1638),
    )

    // Kids: sunny playroom → nightlight under a starry sky.
    val kidsDay = ScenePalette(
        top = Color(0xFFFFF3B0), bottom = Color(0xFFFFB59E), light = Color(0xFFFFF7D6),
        accent = Color(0xFFE04848), ink = Color(0xFF3B2152), tile = Color(0xFFFFFFFF),
    )
    val kidsNight = ScenePalette(
        top = Color(0xFF0E1A47), bottom = Color(0xFF2A2C78), light = Color(0xFFFFD27A),
        accent = Color(0xFF9AE6FF), ink = Color(0xFFFFF6DD), tile = Color(0xFF26306E),
    )

    fun mix(profile: Profile, daylight: Float): ScenePalette {
        val (d, n) = if (profile == Profile.Adult) adultDay to adultNight else kidsDay to kidsNight
        val top = lerp(n.top, d.top, daylight)
        val bottom = lerp(n.bottom, d.bottom, daylight)
        // Ink and accent flip instead of blending, so text never goes mid-gray on mid-gray.
        val bright = (top.luminance() + bottom.luminance()) / 2f > 0.4f
        return ScenePalette(
            top = top,
            bottom = bottom,
            light = lerp(n.light, d.light, daylight),
            accent = if (bright) d.accent else n.accent,
            ink = if (bright) d.ink else n.ink,
            tile = lerp(n.tile, d.tile, daylight),
        )
    }
}

/** daylight: 1 = full day, 0 = night. light: position of the light source as fractions of the screen. */
@Immutable
data class SceneState(val daylight: Float, val light: Offset)

object SceneClock {
    fun state(now: ZonedDateTime, lat: Double, lon: Double): SceneState {
        val date = now.toLocalDate()
        val sun = Sun.times(date, lat, lon)
        val rise = (sun.rise ?: date.atTime(7, 0).atZone(now.zone).toInstant()).epochSecond.toDouble()
        val set = (sun.set ?: date.atTime(19, 0).atZone(now.zone).toInstant()).epochSecond.toDouble()
        val t = now.toEpochSecond().toDouble()

        // Dawn ramps up from 30 min before sunrise, dusk fades out to 30 min after sunset.
        val morning = smooth(((t - (rise - 1800)) / 4200).toFloat())
        val evening = 1f - smooth(((t - (set - 2400)) / 4200).toFloat())
        val daylight = min(morning, evening)

        // By day the light arcs across the top like the sun through a window.
        // At night it settles low-left, like a lamp in the corner of the room.
        val p = ((t - rise) / (set - rise)).toFloat().coerceIn(0f, 1f)
        val day = Offset(0.12f + 0.76f * p, 0.30f - 0.22f * sin(PI.toFloat() * p))
        val night = Offset(0.14f, 0.92f)
        return SceneState(daylight, Offset(mix(night.x, day.x, daylight), mix(night.y, day.y, daylight)))
    }

    private fun smooth(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3 - 2 * c)
    }
}

fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

/** What every composable needs to light itself: palette, where the light is (root px), and motion prefs. */
@Immutable
data class SceneLook(
    val palette: ScenePalette,
    val lightPx: Offset,
    val daylight: Float,
    val reducedMotion: Boolean,
)

val LocalScene = compositionLocalOf { SceneLook(Palettes.adultNight, Offset.Zero, 0f, false) }

@Composable
fun animatePalette(target: ScenePalette): ScenePalette {
    val spec = tween<Color>(900)
    val top by animateColorAsState(target.top, spec, label = "top")
    val bottom by animateColorAsState(target.bottom, spec, label = "bottom")
    val light by animateColorAsState(target.light, spec, label = "light")
    val accent by animateColorAsState(target.accent, spec, label = "accent")
    val ink by animateColorAsState(target.ink, spec, label = "ink")
    val tile by animateColorAsState(target.tile, spec, label = "tile")
    return ScenePalette(top, bottom, light, accent, ink, tile)
}

private class Star(val x: Float, val y: Float, val r: Float, val phase: Float)

@Composable
fun SceneBackground(
    palette: ScenePalette,
    state: SceneState,
    bloom: Float,
    stars: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val inf = rememberInfiniteTransition(label = "scene")
    val breathe by inf.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
        label = "breathe",
    )
    val starField = remember {
        val rnd = Random(42)
        List(70) { Star(rnd.nextFloat(), rnd.nextFloat() * 0.75f, rnd.nextFloat() * 1.6f + 0.6f, rnd.nextFloat()) }
    }
    val tau = 2f * PI.toFloat()

    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(palette.top, palette.bottom)))

        val phase = if (reducedMotion) 0f else breathe
        val wobble = 1f + 0.03f * sin(phase * tau)
        val center = Offset(state.light.x * size.width, state.light.y * size.height)
        val radius = size.maxDimension * 0.9f * (0.2f + 0.8f * bloom) * wobble
        drawRect(
            Brush.radialGradient(
                0f to palette.light.copy(alpha = 0.85f * bloom),
                0.35f to palette.light.copy(alpha = 0.30f * bloom),
                1f to Color.Transparent,
                center = center,
                radius = radius,
            )
        )

        val night = 1f - state.daylight
        if (night > 0f) {
            drawRect(
                Brush.radialGradient(
                    listOf(palette.accent.copy(alpha = 0.22f * night * bloom), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.1f),
                    radius = size.maxDimension * 0.6f,
                )
            )
        }

        if (stars && night > 0.05f) {
            starField.forEach { s ->
                val twinkle = if (reducedMotion) 0.7f else 0.5f + 0.5f * sin((phase + s.phase) * tau * 2f)
                drawCircle(
                    color = Color.White.copy(alpha = (night * bloom * (0.3f + 0.7f * twinkle)).coerceIn(0f, 1f)),
                    radius = s.r.dp.toPx(),
                    center = Offset(s.x * size.width, s.y * size.height),
                )
            }
        }
    }
}
