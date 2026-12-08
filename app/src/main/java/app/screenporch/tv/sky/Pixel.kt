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
    /** A nearer, lower row of hills in front of the far ones, for depth. */
    val midHills: List<Rect> = emptyList(),
)

/*
 * The village is placed by hand, not stamped in a repeating cycle: a few cottages and houses in small
 * clusters among pines of three sizes, one castle tower on each side, and open ground in the middle
 * (behind the screen-time panel). Every building is lit from the left: its front and the left of its
 * roof catch the light, its right-hand columns and roof slope sit in shade.
 */
internal fun genPixelWorld(): PixelWorld {
    val rnd = Random(808)
    val hills = mutableListOf<Rect>()
    val midHills = mutableListOf<Rect>()
    val blocks = mutableListOf<PixelBlock>()
    val windows = mutableListOf<PixelWindow>()
    val torches = mutableListOf<Offset>()

    // Far stepped pixel hills (2-pixel columns snapped to the grid), then a lower, nearer row.
    val colW = PX * 2f
    var hx = 0f
    while (hx < DW) {
        hills += Rect(hx, snap(840f + 42f * sin(hx / 260f) + 26f * sin(hx / 110f + 0.9f)), hx + colW, DH)
        midHills += Rect(hx, snap(930f + 30f * sin(hx / 190f + 2.1f) + 14f * sin(hx / 70f)), hx + colW, DH)
        hx += colW
    }

    val groundY = snap(1008f)
    val winColors = listOf(Color(0xFFFFEC27), Color(0xFFFFA300), Color(0xFFFFF1E8))
    fun block(x0: Float, y0: Float, x1: Float, y1: Float, shade: Float, layer: Int = 1) {
        blocks += PixelBlock(Rect(x0, y0, x1, y1), layer, shade)
    }
    fun window(x: Float, y: Float, w: Float = PX * 2f, h: Float = PX * 2f) {
        windows += PixelWindow(Rect(x, y, x + w, y + h), rnd.nextFloat() < .82f, rnd.nextFloat() * 1.4f, winColors[rnd.nextInt(winColors.size)])
    }

    /** A pine [size] tiers tall (1–3), lit on its left half. */
    fun pine(cx: Float, size: Int) {
        block(cx - PX, groundY - PX * 2f, cx + PX, groundY, .35f, layer = 2)
        var y = groundY - PX * 2f
        for (t in 0 until size + 1) {
            val half = PX * (size + 1 - t)
            block(cx - half, y - PX * 2f, cx, y, -.06f - t * .03f, layer = 2)
            block(cx, y - PX * 2f, cx + half, y, .14f, layer = 2)
            y -= PX * 2f
        }
    }

    /** A cottage [w]×[h] pixels with a stepped gable roof, a chimney, a door and a window or two. */
    fun cottage(x: Float, w: Int, h: Int, chimney: Boolean = true) {
        val ww = PX * w; val top = groundY - PX * h
        block(x, top, x + ww - PX * 2f, groundY, -.04f)
        block(x + ww - PX * 2f, top, x + ww, groundY, .22f) // the shaded end
        block(x + PX * 2f, groundY - PX * 3f, x + PX * 4f, groundY, .5f) // door
        var rx = x - PX; var rw = ww + PX * 2f; var ry = top - PX
        while (rw >= PX * 2f) {
            block(rx, ry, rx + rw / 2f, ry + PX, .16f)
            block(rx + rw / 2f, ry, rx + rw, ry + PX, .34f)
            rx += PX; rw -= PX * 2f; ry -= PX
        }
        if (chimney) block(x + ww - PX * 4f, top - PX * 4f, x + ww - PX * 3f, top - PX * 1f, .42f)
        var wx = x + PX * 5f
        while (wx + PX * 2f <= x + ww - PX * 2f) { window(wx, top + PX * 2f); wx += PX * 3f }
        window(x + ww / 2f - PX, top - PX * 3f, PX * 2f, PX) // attic window under the ridge
        torches += Offset(x + PX * 1.5f, groundY - PX * 3.5f)
    }

    /** A crenellated tower, its right third in shade, windows stacked up the lit side. */
    fun tower(x: Float, h: Int) {
        val w = PX * 8f; val top = groundY - PX * h
        block(x, top, x + PX * 5f, groundY, .08f)
        block(x + PX * 5f, top, x + w, groundY, .28f)
        var bx = x
        while (bx < x + w) { block(bx, top - PX, bx + PX, top, if (bx < x + PX * 5f) .16f else .34f); bx += PX * 2f }
        block(x + PX * 2f, groundY - PX * 4f, x + PX * 4f, groundY, .55f) // gate
        var wy = top + PX * 2f
        while (wy < groundY - PX * 6f) { window(x + PX * 2f, wy, PX * 2f, PX * 3f); wy += PX * 5f }
        torches += Offset(x + w + PX * .5f, groundY - PX * 3f)
    }

    /** A low brick house with a hipped roof. */
    fun house(x: Float, w: Int) {
        val ww = PX * w; val top = groundY - PX * 6f
        block(x, top, x + ww - PX * 2f, groundY, .04f)
        block(x + ww - PX * 2f, top, x + ww, groundY, .24f)
        block(x - PX, top - PX, x + ww / 2f, top, .2f)
        block(x + ww / 2f, top - PX, x + ww + PX, top, .36f)
        block(x + PX, top - PX * 2f, x + ww / 2f, top - PX, .2f)
        block(x + ww / 2f, top - PX * 2f, x + ww - PX, top - PX, .36f)
        window(x + PX * 2f, top + PX * 2f)
        if (w >= 9) window(x + PX * 5f, top + PX * 2f)
    }

    // Left: a castle tower among pines, then a cottage with its neighbour.
    pine(PX * 3f, 3)
    tower(PX * 6f, 16)
    pine(PX * 17f, 2)
    cottage(PX * 21f, 12, 8)
    pine(PX * 36f, 1)
    house(PX * 39f, 9)
    pine(PX * 51f, 3)
    // The middle stays open: low pines only, behind the screen-time panel.
    pine(PX * 62f, 1)
    pine(PX * 80f, 2)
    pine(PX * 97f, 1)
    // Right: a cottage cluster, then the second tower.
    pine(PX * 110f, 3)
    house(PX * 114f, 8)
    cottage(PX * 125f, 11, 7)
    pine(PX * 139f, 2)
    pine(PX * 143f, 1)
    tower(PX * 147f, 18)
    pine(PX * 158f, 3)

    return PixelWorld(hills, blocks, windows, torches, midHills)
}

internal fun DrawScope.drawPixelWorld(w: PixelWorld, look: SkyLook, iv: Float) {
    // Far stepped hills
    w.hills.forEach { r ->
        drawRect(look.far, r.topLeft, r.size)
        // subtle lighter crest pixel
        drawRect(lerp(look.far, Color.White, .12f), r.topLeft, Size(r.width, PX))
    }

    // Nearer hills: between the far hills and the village, a darker crest row for depth.
    val midHill = lerp(look.far, look.lawn, .5f)
    w.midHills.forEach { r ->
        drawRect(midHill, r.topLeft, r.size)
        drawRect(lerp(midHill, Color.White, .1f), r.topLeft, Size(r.width, PX))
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
