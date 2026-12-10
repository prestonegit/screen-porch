package app.screenporch.tv.sky

import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.random.Random

/*
 * The view from the porch, painted in gouache: a few large, calm shapes and no outlines. Depth comes
 * from haze and light instead of ink. Far off, a soft band of woods along the hill; on the hill, a house
 * between a big tree and a small one on the left, and a house, a tree and a red barn on the right; a
 * lane running away through the near field; the porch rail along the bottom. Every shape is a soft
 * wash lit from one side, and a faint brush grain over the whole picture makes it read as paint.
 * At night the windows glow and go out one by one.
 */

internal val PORCH_INK = Color(0xFF2B2542)

/** A window. [steady] ones never flip. */
internal class Pane(val r: Rect, var lit: Boolean, val delay: Float, val steady: Boolean = false) {
    /** Fixes this window's bedtime when the lights go out one by one. */
    val seed = (r.left * 31 + r.top * 7).toInt()
    val glowR = r.height * 1.6f
    val glow = Brush.radialGradient(listOf(Color(0x66FFC77E), Color(0x00FFC77E)), r.center, glowR)
}

internal enum class Kind { HOUSE, BARN }

/** A building: [x] is the centre of its front, [base] where it meets the hill, [k] its scale. */
internal class Building(val kind: Kind, val x: Float, val base: Float, val k: Float, val wall: Color, val panes: List<Pane>)

/** A tree: one soft crown on a short trunk. */
internal class Tree(val x: Float, val base: Float, val k: Float)

internal class Town(val buildings: List<Building>, val trees: List<Tree>, val lamps: List<Offset>) {
    val panes = buildings.flatMap { it.panes }
    /** Windows that can go on and off. */
    val flippable = panes.filter { !it.steady }
}

/** Colours for one draw, from the sky look: far things take on the far hill's light, and sink into it at night. */
internal class Pal(val look: SkyLook) {
    val night = look.night
    private val dim = maxOf(night * .82f, look.windows * .22f)
    fun haze(c: Color, k: Float = .12f) = lerp(c, look.far, k + (1f - k) * dim)
    fun shade(c: Color, k: Float = .25f) = lerp(c, Color(0xFF2A2340), k)
    /** The far woods: between the hill and the trees, never darker than the trees. */
    val woods = lerp(look.far, look.mid, .45f)
    val tree = lerp(lerp(look.mid, Color(0xFF1F2A2A), .35f), lerp(look.far, Color.Black, .25f), night * .6f)
    val treeLit = lerp(lerp(look.mid, Color(0xFFF2F0C8), .35f), lerp(look.far, Color.White, .08f), night)
    val roof = haze(Color(0xFF6C5A5E))
    /** The light falling on the lit side of things: warm sun by day, cool moon at night. */
    val light = lerp(Color(0xFFFFF2D0), Color(0xFFCFD8FF), night)
}

/** A smooth hill through control points (cosine eased, so every crest and dip is broad and calm). */
private class Hill(vararg xy: Float) {
    private val pts = xy.toList().chunked(2) { Offset(it[0], it[1]) }
    fun y(x: Float): Float {
        val i = pts.indexOfLast { it.x <= x }.coerceIn(0, pts.size - 2)
        val a = pts[i]; val b = pts[i + 1]
        val t = ((x - a.x) / (b.x - a.x)).coerceIn(0f, 1f)
        return a.y + (b.y - a.y) * (1f - cos(PI.toFloat() * t)) / 2f
    }
    fun edge(dy: (Float) -> Float = { 0f }) = Path().apply {
        moveTo(-40f, y(-40f) + dy(-40f)); var x = -40f; while (x < 1960f) { x += 12f; lineTo(x, y(x) + dy(x)) }
    }
    fun fill(bottom: Float = DH, dy: (Float) -> Float = { 0f }) = edge(dy).apply { lineTo(1960f, bottom); lineTo(-40f, bottom); close() }
}

private val FAR = Hill(-40f, 812f, 360f, 796f, 860f, 818f, 1380f, 808f, 1720f, 790f, 1960f, 800f)
private val NEAR = Hill(-40f, 900f, 300f, 884f, 760f, 912f, 1200f, 898f, 1600f, 914f, 1960f, 890f)

private val FAR_FILL = FAR.fill(945f)
private val WOODS = FAR.fill(945f) { x -> -16f - 9f * kotlin.math.sin(x / 170f) - 5f * kotlin.math.sin(x / 61f + 1.3f) }
private val NEAR_FILL = NEAR.fill()
private val LANE = Path().apply {
    // A lane from under the rail, curving away to the far hill.
    moveTo(860f, DH); cubicTo(900f, 1010f, 990f, 960f, 1040f, NEAR.y(1040f) + 1f)
    lineTo(1072f, NEAR.y(1072f) + 1f); cubicTo(1040f, 975f, 1000f, 1030f, 1020f, DH); close()
}

// Day hues; the sky look hazes and darkens them.
private val WALLS = listOf(Color(0xFFE8DCCB), Color(0xFFE3D3C0), Color(0xFFD9C9B6))
private val BARN_RED = Color(0xFFA8483C)
private val TRIM = Color(0xFFF3EAD8)

internal fun genTown(): Town {
    var n = 0
    fun pane(x: Float, y: Float, w: Float, h: Float, steady: Boolean = false): Pane {
        n++
        return Pane(Rect(x, y, x + w, y + h), n % 3 != 2, .5f + (n % 7) * .22f, steady)
    }
    fun house(x: Float, k: Float, wall: Color): Building {
        val base = FAR.y(x) + 8f
        val bw = 120f * k; val bh = 78f * k
        val wy = base - bh * .62f
        val panes = listOf(pane(x - bw * .34f, wy, 18f * k, 16f * k), pane(x + bw * .18f, wy, 18f * k, 16f * k))
        return Building(Kind.HOUSE, x, base, k, wall, panes)
    }
    fun barn(x: Float, k: Float): Building {
        val base = FAR.y(x) + 8f
        // The hayloft window under the gambrel peak.
        return Building(Kind.BARN, x, base, k, BARN_RED, listOf(pane(x - 13f * k, base - 96f * k - 30f * k, 26f * k, 22f * k)))
    }
    val buildings = listOf(
        // Left: one house between a big tree and a small one.
        house(330f, .9f, WALLS[0]),
        // Right: a house, a tree, then the barn.
        house(1380f, .8f, WALLS[1]),
        barn(1690f, .92f),
    )
    val trees = listOf(
        Tree(150f, FAR.y(150f) + 10f, 1.35f),
        Tree(500f, FAR.y(500f) + 10f, .8f),
        Tree(1525f, FAR.y(1525f) + 10f, 1.1f),
    )
    return Town(buildings, trees, emptyList())
}

/* ---------------------------------------------------------------- soft paint */

private fun blurPaint(r: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply { maskFilter = BlurMaskFilter(r, BlurMaskFilter.Blur.NORMAL) }
private val WOODS_PAINT = blurPaint(7f)
private val CROWN_PAINT = blurPaint(2.5f)
private val SOFT_PAINT = blurPaint(18f)

/** A path filled with soft, blurred edges, as gouache spreads. */
private fun DrawScope.soft(path: Path, color: Color, paint: Paint) {
    paint.color = color.toArgb()
    drawIntoCanvas { it.nativeCanvas.drawPath(path.asAndroidPath(), paint) }
}

/**
 * A faint grain of short, mostly level brushstrokes, tiled over the picture so the flat washes read as paint.
 * Built once; light strokes and dark ones in equal measure, so it never shifts a colour, only breaks it up.
 */
private val GRAIN: android.graphics.Bitmap by lazy {
    val s = 256
    val bmp = android.graphics.Bitmap.createBitmap(s, s, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    val r = Random(7)
    repeat(700) {
        val x = r.nextFloat() * s; val y = r.nextFloat() * s
        val len = 4f + r.nextFloat() * 10f
        val a = (r.nextFloat() - .5f) * .3f
        p.strokeWidth = 1.2f + r.nextFloat() * 2f
        p.color = if (r.nextBoolean()) android.graphics.Color.argb(12, 255, 255, 255) else android.graphics.Color.argb(10, 0, 0, 0)
        val dx = cos(a) * len / 2; val dy = kotlin.math.sin(a) * len / 2
        // Drawn three times over the wrap so the tile has no seams.
        for (ox in listOf(-s, 0, s)) for (oy in listOf(-s, 0, s)) c.drawLine(x - dx + ox, y - dy + oy, x + dx + ox, y + dy + oy, p)
    }
    bmp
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

/** Draw the porch view. [iv] is the intro clock (windows come on one by one). */
internal fun DrawScope.drawTown(town: Town, look: SkyLook, iv: Float) {
    val pal = Pal(look)
    // Far woods: one soft band, no single trees to pick out.
    soft(WOODS, pal.woods, WOODS_PAINT)
    // The far hill, a little deeper in colour toward its foot.
    drawPath(FAR_FILL, Brush.verticalGradient(listOf(look.far, lerp(look.far, look.mid, .35f)), 780f, 945f))
    // A breath of haze where the hill meets the sky.
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, pal.light.copy(alpha = .10f * (1f - pal.night)), Color.Transparent), 760f, 840f), Offset(0f, 760f), Size(DW, 80f))

    town.trees.forEach { drawTree(it, pal) }
    town.buildings.forEach { b ->
        when (b.kind) {
            Kind.HOUSE -> drawHouse(b, pal)
            Kind.BARN -> drawBarn(b, pal)
        }
        drawPanes(b.panes, pal, iv)
    }

    // The near field and the lane.
    drawPath(NEAR_FILL, Brush.verticalGradient(listOf(look.lawn, lerp(look.lawn, look.near, .35f)), 880f, DH))
    drawPath(LANE, lerp(look.lawn, pal.light, .22f * (1f - pal.night) + .06f))
    drawGrain(Rect(0f, 560f, DW, DH), onlyOnPaint = true)
}

private fun DrawScope.drawTree(t: Tree, pal: Pal) {
    val k = t.k
    drawRect(lerp(pal.tree, Color.Black, .3f), Offset(t.x - 5f * k, t.base - 58f * k), Size(10f * k, 58f * k))
    val crown = Path().apply {
        listOf(Triple(-24f, -94f, 44f), Triple(22f, -98f, 46f), Triple(0f, -126f, 42f), Triple(-6f, -104f, 48f)).forEach { (dx, dy, r) ->
            addOval(Rect(Offset(t.x + dx * k, t.base + dy * k), r * k))
        }
    }
    soft(crown, pal.tree, CROWN_PAINT)
    // Light on the upper side facing the sun, fading out well inside the edge.
    val hc = Offset(t.x - 26f * k, t.base - 140f * k)
    clipPath(crown) {
        drawCircle(Brush.radialGradient(listOf(pal.treeLit.copy(alpha = .55f), Color.Transparent), hc, 86f * k), 86f * k, hc)
    }
}

private fun DrawScope.drawHouse(b: Building, pal: Pal) {
    val k = b.k; val x = b.x; val base = b.base
    val bw = 120f * k; val bh = 78f * k; val side = 34f * k; val rh = 58f * k
    val wall = pal.haze(b.wall)
    // A soft shadow where it meets the hill.
    soft(Path().apply { addOval(Rect(x - bw * .55f, base - 5f, x + bw * .5f + side * 1.6f, base + 7f)) }, Color.Black.copy(alpha = .16f), SOFT_PAINT)
    // The side wall, in shade, receding to the right.
    drawPath(Path().apply {
        moveTo(x + bw / 2, base); lineTo(x + bw / 2 + side, base - 6f * k); lineTo(x + bw / 2 + side, base - bh - 6f * k); lineTo(x + bw / 2, base - bh); close()
    }, pal.shade(wall, .3f))
    // The front, lit from the left.
    drawRect(Brush.horizontalGradient(listOf(lerp(wall, pal.light, .14f), pal.shade(wall, .1f)), x - bw / 2, x + bw / 2), Offset(x - bw / 2, base - bh), Size(bw, bh))
    // Gable over the front, and the roof running back over the side.
    drawPath(Path().apply { moveTo(x - bw / 2 - 8f * k, base - bh); lineTo(x, base - bh - rh); lineTo(x + bw / 2 + 8f * k, base - bh); close() }, pal.roof)
    drawPath(Path().apply {
        moveTo(x, base - bh - rh); lineTo(x + side, base - bh - rh - 6f * k); lineTo(x + bw / 2 + side + 8f * k, base - bh - 6f * k); lineTo(x + bw / 2 + 8f * k, base - bh); close()
    }, pal.shade(pal.roof, .25f))
    drawRect(Color.Black.copy(alpha = .14f), Offset(x - bw / 2, base - bh), Size(bw, 7f * k))
    // The door, in the middle.
    drawRect(pal.shade(wall, .55f), Offset(x - 9f * k, base - 30f * k), Size(18f * k, 30f * k))
}

private fun DrawScope.drawBarn(b: Building, pal: Pal) {
    val k = b.k; val cx = b.x; val gy = b.base
    val bw = 170f * k; val bh = 96f * k; val side = 46f * k
    val red = pal.haze(b.wall, .08f)
    soft(Path().apply { addOval(Rect(cx - bw * .55f, gy - 5f, cx + bw * .5f + side * 1.4f, gy + 8f)) }, Color.Black.copy(alpha = .16f), SOFT_PAINT)
    // Side wall in shade.
    drawPath(Path().apply {
        moveTo(cx + bw / 2, gy); lineTo(cx + bw / 2 + side, gy - 8f * k); lineTo(cx + bw / 2 + side, gy - bh - 8f * k); lineTo(cx + bw / 2, gy - bh); close()
    }, pal.shade(red, .3f))
    // The gambrel front: walls, then the two-pitch gable, all in one red.
    val front = Path().apply {
        moveTo(cx - bw / 2, gy); lineTo(cx - bw / 2, gy - bh); lineTo(cx - bw / 2 + 18f * k, gy - bh - 44f * k); lineTo(cx, gy - bh - 70f * k)
        lineTo(cx + bw / 2 - 18f * k, gy - bh - 44f * k); lineTo(cx + bw / 2, gy - bh); lineTo(cx + bw / 2, gy); close()
    }
    drawPath(front, Brush.horizontalGradient(listOf(lerp(red, pal.light, .12f), pal.shade(red, .1f)), cx - bw / 2, cx + bw / 2))
    // The roof: a dark cap along the gambrel edge, and its back slope over the side wall.
    drawPath(Path().apply {
        moveTo(cx, gy - bh - 70f * k); lineTo(cx + side, gy - bh - 78f * k); lineTo(cx + bw / 2 - 18f * k + side, gy - bh - 52f * k); lineTo(cx + bw / 2 - 18f * k, gy - bh - 44f * k); close()
    }, pal.shade(pal.roof, .15f))
    drawPath(Path().apply {
        moveTo(cx - bw / 2 - 6f * k, gy - bh + 4f * k); lineTo(cx - bw / 2 + 18f * k, gy - bh - 44f * k); lineTo(cx, gy - bh - 70f * k)
        lineTo(cx + bw / 2 - 18f * k, gy - bh - 44f * k); lineTo(cx + bw / 2 + 6f * k, gy - bh + 4f * k)
    }, pal.roof, style = Stroke(12f * k, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    // Big doors with a pale cross brace.
    val trim = pal.haze(lerp(TRIM, red, .15f), .1f)
    val dw = 70f * k; val dh = 72f * k
    val doorTL = Offset(cx - dw / 2, gy - dh)
    drawRect(pal.shade(red, .18f), doorTL, Size(dw, dh))
    val brace = Stroke(4f * k)
    drawRect(trim, doorTL, Size(dw, dh), style = brace)
    drawLine(trim, doorTL, Offset(cx + dw / 2, gy), 4f * k)
    drawLine(trim, Offset(cx + dw / 2, gy - dh), Offset(cx - dw / 2, gy), 4f * k)
    drawLine(trim, Offset(cx, gy - dh), Offset(cx, gy), 4f * k)
    b.panes.forEach { drawRect(trim, it.r.topLeft, it.r.size, style = Stroke(3f * k)) }
}

private val LIT_GLASS = Color(0xFFF6C985)

/** Windows: dark glass by day, a warm glow at night that goes out one window at a time. */
private fun DrawScope.drawPanes(list: List<Pane>, pal: Pal, iv: Float) {
    val look = pal.look
    val glass = lerp(Color(0xFF4E5A6A), look.far, .25f + .5f * pal.night)
    list.forEach { w ->
        val r = w.r
        drawRect(glass, r.topLeft, r.size)
        if (w.lit) {
            val bedtime = ((w.seed * 2654435761L) % 1000L) / 1000f
            val out = ((look.lightsOut - bedtime) / .03f).coerceIn(0f, 1f)
            val a = ((iv - w.delay) / .3f).coerceIn(0f, 1f) * look.windows * (1f - out)
            if (a > 0f) {
                drawCircle(w.glow, w.glowR, r.center, alpha = a)
                drawRect(LIT_GLASS, r.topLeft, r.size, alpha = a)
            }
        }
    }
}

/* ---------------------------------------------------------------- the porch rail */

/** Tall posts at the screen ends and either side of the screen-time panel (which spans at most x 426–1496). */
private val RAIL_POSTS = listOf(46f, 386f, 1536f, 1874f)

/** The porch rail in dark painted wood: a cap rail on slim spindles, posts framing the view, a lit top edge. */
internal fun DrawScope.drawPorchRail(look: SkyLook) {
    val wood = lerp(Color(0xFF5A4434), Color(0xFF1A1426), look.night)
    val lit = lerp(Color(0xFFA07A58), Color(0xFF3A2B3F), look.night)
    val dark = lerp(wood, Color.Black, .35f)
    val top = 1046f
    val cap = 14f
    var x = 96f
    while (x < DW) {
        if (RAIL_POSTS.none { kotlin.math.abs(it - x) < 30f }) {
            drawRect(dark, Offset(x - 8f, top + cap), Size(16f, DH - top))
            drawRect(lit.copy(alpha = .35f), Offset(x - 8f, top + cap), Size(4f, DH - top))
        }
        x += 92f
    }
    drawRect(wood, Offset(-10f, top), Size(DW + 20f, cap))
    drawRect(lit, Offset(-10f, top), Size(DW + 20f, 3f))
    RAIL_POSTS.forEach { px ->
        val y0 = top - 28f
        drawRect(wood, Offset(px - 14f, y0), Size(28f, DH - y0))
        drawRect(lit.copy(alpha = .6f), Offset(px - 14f, y0), Size(5f, DH - y0))
        drawRect(lit, Offset(px - 16f, y0 - 6f), Size(32f, 6f))
    }
}

/* ---------------------------------------------------------------- sun, moon and clouds */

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
