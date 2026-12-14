package app.screenporch.tv.sky

import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.random.Random

/*
 * The painted sky shared by the porch and the city: a soft sun and moon with no outlines, thin streaks of
 * cloud, and a faint brush grain over it all so the sky reads as the same gouache as the landscapes below
 * (those are painted ahead of time: see ui/render/PaintedHorizon.kt).
 */

private fun blurPaint(r: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply { maskFilter = BlurMaskFilter(r, BlurMaskFilter.Blur.NORMAL) }
private val WOODS_PAINT = blurPaint(7f)
private val CROWN_PAINT = blurPaint(2.5f)

/** A path filled with soft, blurred edges, as gouache spreads. */
private fun DrawScope.soft(path: Path, color: Color, paint: Paint) {
    paint.color = color.toArgb()
    drawIntoCanvas { it.nativeCanvas.drawPath(path.asAndroidPath(), paint) }
}

/**
 * A fine paper grain, tiled over the sky: the same grain the landscapes were painted with, so sky and land read
 * as one sheet. Each pixel is nudged a little lighter or darker, never shifting a colour, only breaking it up.
 */
private val GRAIN: android.graphics.Bitmap by lazy {
    val s = 256
    val r = Random(7)
    val px = IntArray(s * s) {
        val n = r.nextInt(-7, 8)
        if (n >= 0) android.graphics.Color.argb(n * 2, 255, 255, 255) else android.graphics.Color.argb(-n * 2, 0, 0, 0)
    }
    android.graphics.Bitmap.createBitmap(px, s, s, android.graphics.Bitmap.Config.ARGB_8888)
}
private val GRAIN_PAINT by lazy { Paint().apply { shader = BitmapShader(GRAIN, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) } }
private val GRAIN_ON_PAINT by lazy {
    Paint().apply {
        shader = BitmapShader(GRAIN, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
}

/** The brush grain over [area]. [onlyOnPaint] lays it only where something is already painted in this layer. */
internal fun DrawScope.drawGrain(area: Rect, onlyOnPaint: Boolean = false) {
    drawIntoCanvas { it.nativeCanvas.drawRect(area.left, area.top, area.right, area.bottom, if (onlyOnPaint) GRAIN_ON_PAINT else GRAIN_PAINT) }
}

/* ---------------------------------------------------------------- the scene */

private val SKY_GRAIN = Rect(0f, 0f, DW, DH)

/** The brush grain over the whole sky, so it matches the painted land. */
internal fun DrawScope.drawSkyGrain() = drawGrain(SKY_GRAIN)

/** The sun by day: a soft pale disc in a wide glow. No outline, no rays. */
internal fun DrawScope.drawInkSun(c: Offset, a: Float, color: Color) {
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF8DC).copy(alpha = .45f * a), Color.Transparent), c, 300f), 300f, c)
    soft(Path().apply { addOval(Rect(c, 62f)) }, color.copy(alpha = a), CROWN_PAINT)
}

/** Morning and evening: a big low disc half behind the far hill, in a warm glow. */
internal fun DrawScope.drawLowPorchSun(cx: Float, a: Float, color: Color) {
    val c = Offset(cx, 800f)
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = .5f * a), Color.Transparent), c, 420f), 420f, c)
    soft(Path().apply { addOval(Rect(c, 80f)) }, color.copy(alpha = a), CROWN_PAINT)
}

/** A cream crescent moon in a faint glow. */
internal fun DrawScope.drawInkMoon(c: Offset, a: Float) {
    val moon = Path().apply { addOval(Rect(c, 52f)) }
    val bite = Path().apply { addOval(Rect(Offset(c.x + 22f, c.y - 16f), 50f)) }
    val crescent = Path().apply { op(moon, bite, androidx.compose.ui.graphics.PathOperation.Difference) }
    drawCircle(Brush.radialGradient(listOf(Color(0xFFE4E8FF).copy(alpha = .14f * a), Color.Transparent), c, 200f), 200f, c)
    soft(crescent, Color(0xFFE9E6F2).copy(alpha = a), CROWN_PAINT)
}

/** A long thin streak of cloud, [w] wide with its left end at ([x], [y]), soft at every edge. */
internal fun DrawScope.drawInkCloud(x: Float, y: Float, w: Float, color: Color) {
    soft(Path().apply { addOval(Rect(x, y, x + w, y + 16f)) }, color.copy(alpha = color.alpha * .75f), WOODS_PAINT)
    soft(Path().apply { addOval(Rect(x + w * .25f, y + 18f, x + w * .8f, y + 28f)) }, color.copy(alpha = color.alpha * .45f), WOODS_PAINT)
}
