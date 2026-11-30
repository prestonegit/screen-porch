package app.screenporch.tv.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.sin

/** A kite tied to a rooftop: where its string starts, where it flies to, its colour and when it goes up. */
private class Kite(val anchor: Offset, val target: Offset, val color: Color, val size: Float, val delay: Float, val phase: Float)

// Anchors sit on the city's rooftops (design px, 1920×1080).
private val KITES = listOf(
    Kite(Offset(250f, 773f), Offset(470f, 330f), Color(0xFFFF8AD6), 1f, .05f, 0f),
    Kite(Offset(1332f, 768f), Offset(1170f, 240f), Color(0xFF3FF0D0), .85f, .22f, 1.7f),
    Kite(Offset(560f, 765f), Offset(830f, 470f), Color(0xFFFFD23D), .7f, .4f, 3.1f),
)

/** Birds in a loose V: offsets from the leader, and each one's wingbeat phase. */
private val FLOCK = listOf(
    Offset(0f, 0f) to 0f, Offset(-46f, 22f) to .7f, Offset(-50f, -20f) to 1.3f,
    Offset(-92f, 40f) to 2.1f, Offset(-98f, -38f) to .4f, Offset(-140f, 58f) to 1.8f, Offset(-150f, -52f) to 2.6f,
)

/**
 * Session over: everyone heads outside. Kites go up from the rooftops and a flock of birds
 * crosses the sky, over whatever the sky really looks like right now. [show] runs 0→1.
 */
@Composable
fun OutsideSky(show: Float, animate: Boolean, daylit: Boolean, modifier: Modifier = Modifier) {
    val loop = rememberInfiniteTransition(label = "outside")
    val clock by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "clock")
    val t = if (animate) clock * 60f else 0f // seconds
    val birdInk = if (daylit) Color(0xFF221638) else Color(0xFFEDE4FF)

    Canvas(modifier.fillMaxSize()) {
        scale(size.width / 1920f, size.height / 1080f, pivot = Offset.Zero) {
            // birds cross slowly from left to right, once every ~40 s
            val birdsIn = ((show - .3f) / .3f).coerceIn(0f, 1f)
            if (birdsIn > 0f) {
                val lead = Offset(-200f + ((t * 60f + 700f) % 2600f), 360f + sin(t * .4f) * 18f)
                FLOCK.forEach { (off, ph) ->
                    val flap = if (animate) sin(t * 6.5f + ph) else .4f
                    bird(lead + off, flap, birdInk.copy(alpha = .75f * birdsIn))
                }
            }
            KITES.forEach { k -> kite(k, show, t, animate) }
        }
    }
}

private fun DrawScope.bird(at: Offset, flap: Float, ink: Color) {
    val w = 13f
    val lift = 6f + 5f * flap
    val p = Path().apply {
        moveTo(at.x - w, at.y - lift * .4f)
        quadraticTo(at.x - w * .45f, at.y - lift, at.x, at.y)
        quadraticTo(at.x + w * .45f, at.y - lift, at.x + w, at.y - lift * .4f)
    }
    drawPath(p, ink, style = Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.kite(k: Kite, show: Float, t: Float, animate: Boolean) {
    val raw = ((show - k.delay) / .5f).coerceIn(0f, 1f)
    if (raw <= 0f) return
    val p = FastOutSlowInEasing.transform(raw)
    val sway = if (animate) sin(t * .9f + k.phase) else 0f
    val bob = if (animate) sin(t * .6f + k.phase * 1.3f) else 0f
    val launch = Offset(k.anchor.x, k.anchor.y - 50f)
    val c = Offset(
        launch.x + (k.target.x - launch.x) * p + sway * 14f * p,
        launch.y + (k.target.y - launch.y) * p + bob * 8f * p,
    )
    val s = k.size
    val h = 120f * s
    val w = 86f * s
    val cross = .36f // the cross-spar sits about a third of the way down
    val top = Offset(c.x, c.y - h * cross)
    val bottom = Offset(c.x, c.y + h * (1f - cross))
    val left = Offset(c.x - w / 2, c.y)
    val right = Offset(c.x + w / 2, c.y)
    val bridle = Offset(c.x, c.y + h * .18f)
    val tilt = sway * 7f + (1f - p) * -10f

    // the string, sagging a little toward the wind
    val mid = Offset((k.anchor.x + bridle.x) / 2, (k.anchor.y + bridle.y) / 2)
    val string = Path().apply {
        moveTo(k.anchor.x, k.anchor.y)
        quadraticTo(mid.x + 40f, mid.y + 70f, bridle.x, bridle.y)
    }
    drawPath(string, Color(0xFFF3EAFF).copy(alpha = .55f * raw), style = Stroke(1.6f))

    rotate(tilt, pivot = c) {
        // a soft glow so it sits in the light
        drawCircle(Brush.radialGradient(listOf(k.color.copy(alpha = .22f * raw), Color.Transparent), c, h * .9f), h * .9f, c)

        // four panels, lit from the upper left, so it reads as cloth with a bit of depth
        val light = lerp(k.color, Color.White, .35f)
        val dark = lerp(k.color, Color.Black, .22f)
        fun tri(a: Offset, b: Offset, col: Color) = drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() }, col, alpha = raw)
        tri(top, left, light)
        tri(top, right, k.color)
        tri(left, bottom, k.color)
        tri(right, bottom, dark)

        // spars and a thin edge
        val spar = Color.White.copy(alpha = .55f * raw)
        drawLine(spar, top, bottom, 2f)
        drawLine(spar, left, right, 2f)
        val edge = Path().apply { moveTo(top.x, top.y); lineTo(right.x, right.y); lineTo(bottom.x, bottom.y); lineTo(left.x, left.y); close() }
        drawPath(edge, lerp(k.color, Color.White, .6f).copy(alpha = .8f * raw), style = Stroke(1.6f, join = StrokeJoin.Round))

        // a ribbon tail with bows, rippling
        val tail = Path().apply { moveTo(bottom.x, bottom.y) }
        val bows = mutableListOf<Offset>()
        var prev = bottom
        for (i in 1..5) {
            val y = bottom.y + i * 26f * s
            val x = bottom.x + (if (animate) sin(t * 2.2f - i * .8f + k.phase) else 0f) * 9f * s * (i / 5f + .4f)
            val ctrl = Offset((prev.x + x) / 2 + (if (i % 2 == 0) 10f else -10f) * s, (prev.y + y) / 2)
            tail.quadraticTo(ctrl.x, ctrl.y, x, y)
            if (i % 2 == 1) bows += Offset(x, y)
            prev = Offset(x, y)
        }
        drawPath(tail, lerp(k.color, Color.White, .5f).copy(alpha = .85f * raw), style = Stroke(2f, cap = StrokeCap.Round))
        bows.forEach { b ->
            val bw = 9f * s
            val bow = Path().apply {
                moveTo(b.x, b.y); lineTo(b.x - bw, b.y - bw * .55f); lineTo(b.x - bw, b.y + bw * .55f); close()
                moveTo(b.x, b.y); lineTo(b.x + bw, b.y - bw * .55f); lineTo(b.x + bw, b.y + bw * .55f); close()
            }
            drawPath(bow, light, alpha = raw)
        }
    }
}

@Suppress("unused")
private const val TAU = (2 * PI).toFloat()
