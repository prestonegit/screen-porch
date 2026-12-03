package app.screenporch.tv.sky

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/*
 * Retro 8-bit horizon: stepped pixel mountains, blocky cottages and castle towers,
 * stacked pixel pine trees, and flickering square windows on a 12-px design grid.
 */

private const val PX = 12f
private fun snap(v: Float): Float = floor(v / PX) * PX

internal class PixelWindow(val r: Rect, var lit: Boolean, val delay: Float, val color: Color)

internal class PixelBlock(val r: Rect, val layer: Int, val shade: Float)

internal class PixelWorld(
    val hills: List<Rect>,
    val blocks: List<PixelBlock>,
    val windows: List<PixelWindow>,
    val torches: List<Offset>,
)

internal fun genPixelWorld(): PixelWorld {
    val rnd = Random(808)
    val hills = mutableListOf<Rect>()
    val blocks = mutableListOf<PixelBlock>()
    val windows = mutableListOf<PixelWindow>()
    val torches = mutableListOf<Offset>()

    // Far stepped pixel hills (16-px wide columns snapped to the pixel grid)
    val colW = PX * 2f
    var hx = 0f
    while (hx < DW) {
        val h = 840f + 42f * sin(hx / 260f) + 26f * sin(hx / 110f + 0.9f)
        val top = snap(h)
        hills += Rect(hx, top, hx + colW, DH)
        hx += colW
    }

    // Near blocky village: cottages, crenellated towers, and pixel pine trees
    val groundY = snap(1008f)
    val winColors = listOf(Color(0xFFFFEC27), Color(0xFFFFA300), Color(0xFFFFF1E8))
    var x = PX * 2f
    var idx = 0
    while (x < DW - PX * 4f) {
        when (idx % 4) {
            0 -> { // stepped cottage
                val w = PX * (10 + rnd.nextInt(4))
                val h = PX * (7 + rnd.nextInt(3))
                val top = groundY - h
                blocks += PixelBlock(Rect(x, top, x + w, groundY), layer = 1, shade = 0f)
                // stepped gable roof
                var rx = x - PX
                var rw = w + PX * 2f
                var ry = top - PX
                while (rw >= PX * 2f) {
                    blocks += PixelBlock(Rect(rx, ry, rx + rw, ry + PX), layer = 1, shade = .22f)
                    rx += PX; rw -= PX * 2f; ry -= PX
                }
                // square windows
                val cols = ((w / PX).toInt() - 2) / 3
                for (c in 0 until cols) {
                    val wx = x + PX * (2 + c * 3)
                    val wy = top + PX * 2
                    windows += PixelWindow(Rect(wx, wy, wx + PX * 2f, wy + PX * 2f), rnd.nextFloat() < .75f, rnd.nextFloat() * 1.4f, winColors[rnd.nextInt(winColors.size)])
                }
                torches += Offset(x + PX, groundY - PX * 2f)
                x += w + PX * 2f
            }
            1 -> { // pixel pine tree
                val cx = x + PX * 3f
                // trunk
                blocks += PixelBlock(Rect(cx - PX, groundY - PX * 3f, cx + PX, groundY), layer = 2, shade = .35f)
                // 3 stacked foliage tiers
                blocks += PixelBlock(Rect(cx - PX * 3f, groundY - PX * 5f, cx + PX * 3f, groundY - PX * 3f), layer = 2, shade = 0f)
                blocks += PixelBlock(Rect(cx - PX * 2f, groundY - PX * 7f, cx + PX * 2f, groundY - PX * 5f), layer = 2, shade = -.08f)
                blocks += PixelBlock(Rect(cx - PX, groundY - PX * 9f, cx + PX, groundY - PX * 7f), layer = 2, shade = -.14f)
                x += PX * 8f
            }
            2 -> { // crenellated 8-bit castle tower
                val w = PX * 8f
                val h = PX * (13 + rnd.nextInt(5))
                val top = groundY - h
                blocks += PixelBlock(Rect(x, top, x + w, groundY), layer = 1, shade = .12f)
                // battlements (crenellations)
                var bx = x
                while (bx < x + w) {
                    blocks += PixelBlock(Rect(bx, top - PX, bx + PX, top), layer = 1, shade = .26f)
                    bx += PX * 2f
                }
                // stacked tower windows
                var wy = top + PX * 2f
                while (wy < groundY - PX * 3f) {
                    val wx = x + w / 2f - PX
                    windows += PixelWindow(Rect(wx, wy, wx + PX * 2f, wy + PX * 2f), rnd.nextFloat() < .7f, rnd.nextFloat() * 1.5f, winColors[rnd.nextInt(winColors.size)])
                    wy += PX * 4f
                }
                torches += Offset(x + w - PX, groundY - PX * 2f)
                x += w + PX * 3f
            }
            else -> { // small brick house
                val w = PX * 9f
                val h = PX * 6f
                val top = groundY - h
                blocks += PixelBlock(Rect(x, top, x + w, groundY), layer = 1, shade = .06f)
                blocks += PixelBlock(Rect(x - PX, top - PX, x + w + PX, top), layer = 1, shade = .25f)
                blocks += PixelBlock(Rect(x + PX, top - PX * 2f, x + w - PX, top - PX), layer = 1, shade = .25f)
                windows += PixelWindow(Rect(x + PX * 2f, top + PX * 2f, x + PX * 4f, top + PX * 4f), rnd.nextFloat() < .8f, rnd.nextFloat() * 1.2f, winColors[0])
                windows += PixelWindow(Rect(x + PX * 5f, top + PX * 2f, x + PX * 7f, top + PX * 4f), rnd.nextFloat() < .8f, rnd.nextFloat() * 1.2f, winColors[1])
                x += w + PX * 2f
            }
        }
        idx++
    }

    return PixelWorld(hills, blocks, windows, torches)
}

internal fun DrawScope.drawPixelWorld(w: PixelWorld, look: SkyLook, iv: Float) {
    // Far stepped hills
    w.hills.forEach { r ->
        drawRect(look.far, r.topLeft, r.size)
        // subtle lighter crest pixel
        drawRect(lerp(look.far, Color.White, .12f), r.topLeft, Size(r.width, PX))
    }

    // Near village buildings & pixel trees
    w.blocks.forEach { b ->
        val base = if (b.layer == 2) look.lawn else look.near
        val c = when {
            b.shade > 0f -> lerp(base, Color(0xFF090E1C), b.shade)
            b.shade < 0f -> lerp(base, Color.White, -b.shade)
            else -> base
        }
        drawRect(c, b.r.topLeft, b.r.size)
    }

    // Lit square pixel windows
    w.windows.forEachIndexed { i, win ->
        if (!win.lit) return@forEachIndexed
        val bedtime = ((i * 2654435761L) % 1000L) / 1000f
        val out = ((look.lightsOut - bedtime) / .03f).coerceIn(0f, 1f)
        val a = ((iv - win.delay) / .3f).coerceIn(0f, 1f) * look.windows * (1f - out)
        if (a > 0f) drawRect(win.color.copy(alpha = a), win.r.topLeft, win.r.size)
    }

    // Pixel grass ground strip with alternating dither edge
    val groundY = snap(1008f)
    drawRect(look.lawn, Offset(0f, groundY), Size(DW, DH - groundY))
    val highlight = lerp(look.lawn, Color(0xFF00E436), .25f * (1f - look.night * .6f))
    var gx = 0f
    var alt = false
    while (gx < DW) {
        drawRect(highlight, Offset(gx, groundY), Size(PX * 2f, PX))
        if (alt) drawRect(lerp(look.lawn, Color(0xFF090E1C), .25f), Offset(gx, groundY + PX), Size(PX * 2f, PX))
        gx += PX * 2f
        alt = !alt
    }
}

/** Blocky 8-bit sun built from stepped horizontal pixel bars. */
internal fun DrawScope.drawPixelSun(center: Offset, alpha: Float, fill: Color) {
    if (alpha <= 0.01f) return
    val core = fill.copy(alpha = alpha)
    val rim = Color(0xFFFFA300).copy(alpha = alpha)
    // 7-row pixel circle (cell = 14 design px)
    val s = 14f
    val rows = intArrayOf(3, 5, 7, 7, 7, 5, 3)
    val top = snap(center.y - (rows.size * s) / 2f)
    rows.forEachIndexed { i, cols ->
        val w = cols * s
        val x = snap(center.x - w / 2f)
        val y = top + i * s
        drawRect(rim, Offset(x - s * .5f, y), Size(w + s, s))
        drawRect(core, Offset(x, y), Size(w, s))
    }
}

/** Blocky 8-bit crescent moon. */
internal fun DrawScope.drawPixelMoon(center: Offset, alpha: Float) {
    if (alpha <= 0.01f) return
    val c = Color(0xFFFFF1E8).copy(alpha = alpha)
    val s = 14f
    val x0 = snap(center.x - 3 * s)
    val y0 = snap(center.y - 3 * s)
    // 7x7 pixel crescent bitmap
    val mask = arrayOf(
        "..XXX..",
        ".XXXX..",
        "XXX....",
        "XXX....",
        "XXX....",
        ".XXXX..",
        "..XXX..",
    )
    mask.forEachIndexed { r, row ->
        row.forEachIndexed { col, ch ->
            if (ch == 'X') drawRect(c, Offset(x0 + col * s, y0 + r * s), Size(s, s))
        }
    }
}

/** Stepped 8-bit pixel cloud. */
internal fun DrawScope.drawPixelCloud(x: Float, y: Float, w: Float, h: Float, color: Color) {
    val cx = snap(x)
    val cy = snap(y)
    val cw = snap(w).coerceAtLeast(PX * 6f)
    val ch = snap(h).coerceAtLeast(PX * 3f)
    val shade = lerp(color, Color(0xFF5F574F), .22f)
    // Bottom base bar + underside shadow
    drawRect(color, Offset(cx, cy + ch - PX * 2f), Size(cw, PX * 2f))
    drawRect(shade, Offset(cx + PX, cy + ch - PX), Size(cw - PX * 2f, PX))
    // Middle puff
    drawRect(color, Offset(cx + PX * 2f, cy + ch - PX * 4f), Size((cw - PX * 4f).coerceAtLeast(PX * 2f), PX * 2f))
    // Top cap
    if (cw >= PX * 8f) {
        drawRect(color, Offset(cx + PX * 4f, cy + ch - PX * 5f), Size((cw - PX * 8f).coerceAtLeast(PX * 2f), PX))
    }
}
