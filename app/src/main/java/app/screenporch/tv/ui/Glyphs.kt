package app.screenporch.tv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Hand-drawn glyphs, so nothing is fetched and everything is lit in palette colors. */

@Composable
fun SceneGlyph(shade: Color, stand: Color, modifier: Modifier = Modifier) = Canvas(modifier) {
    val w = size.width
    val h = size.height
    val p = Path().apply {
        moveTo(w * 0.30f, h * 0.12f); lineTo(w * 0.70f, h * 0.12f)
        lineTo(w * 0.86f, h * 0.52f); lineTo(w * 0.14f, h * 0.52f); close()
    }
    drawCircle(shade.copy(alpha = 0.25f), radius = w * 0.42f, center = Offset(w / 2, h * 0.58f))
    drawPath(p, shade)
    drawRect(stand, topLeft = Offset(w * 0.47f, h * 0.52f), size = Size(w * 0.06f, h * 0.34f))
    drawRoundRect(stand, topLeft = Offset(w * 0.30f, h * 0.85f), size = Size(w * 0.40f, h * 0.07f), cornerRadius = CornerRadius(h * 0.03f))
}

@Composable
fun SunGlyph(color: Color, modifier: Modifier = Modifier) = Canvas(modifier) {
    val c = Offset(size.width / 2, size.height / 2)
    val r = min(size.width, size.height) * 0.22f
    drawCircle(color.copy(alpha = 0.25f), radius = r * 1.9f, center = c)
    drawCircle(color, radius = r, center = c)
    repeat(8) { i ->
        val a = i * Math.PI.toFloat() / 4f
        val d = Offset(cos(a), sin(a))
        drawLine(color, c + d * (r * 1.45f), c + d * (r * 2.05f), strokeWidth = r * 0.28f, cap = StrokeCap.Round)
    }
}

@Composable
fun MoonGlyph(color: Color, modifier: Modifier = Modifier) = Canvas(modifier) {
    val r = min(size.width, size.height) * 0.36f
    val c = Offset(size.width / 2, size.height / 2)
    val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }
    val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c + Offset(r * 0.55f, -r * 0.35f), r * 0.9f)) }
    drawCircle(color.copy(alpha = 0.2f), radius = r * 1.5f, center = c)
    drawPath(Path.combine(PathOperation.Difference, disc, bite), color)
}

@Composable
fun GridGlyph(color: Color, modifier: Modifier = Modifier) = Canvas(modifier) {
    val cell = min(size.width, size.height) / 4.2f
    val gap = cell * 0.35f
    val start = Offset((size.width - (cell * 3 + gap * 2)) / 2, (size.height - (cell * 3 + gap * 2)) / 2)
    for (r in 0..2) for (c in 0..2) {
        drawRoundRect(
            color,
            topLeft = start + Offset(c * (cell + gap), r * (cell + gap)),
            size = Size(cell, cell),
            cornerRadius = CornerRadius(cell * 0.3f),
        )
    }
}

@Composable
fun GearGlyph(color: Color, modifier: Modifier = Modifier) = Canvas(modifier) {
    val c = Offset(size.width / 2, size.height / 2)
    val r = min(size.width, size.height) * 0.26f
    repeat(8) { i ->
        rotate(i * 45f, pivot = c) {
            drawRoundRect(
                color,
                topLeft = Offset(c.x - r * 0.22f, c.y - r * 1.45f),
                size = Size(r * 0.44f, r * 0.6f),
                cornerRadius = CornerRadius(r * 0.1f),
            )
        }
    }
    drawCircle(color, radius = r * 1.05f, center = c, style = Stroke(width = r * 0.5f))
}
