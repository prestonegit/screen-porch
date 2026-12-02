package app.screenporch.tv.sky

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/*
 * The view from the porch, drawn like the time's-up scene: flat muted fills with a thin ink line.
 * Three layers (a far ridge with trees, a row of small houses, the near street), then the porch
 * rail. Every house is one of four kinds, and no two neighbours are the same kind.
 */

internal const val LAWN = 1010f
private const val MID_BASE = 955f
internal val PORCH_INK = Color(0xFF2B2542)

/** One drawn piece: filled, and outlined in ink when [ink]. [tone] darkens (+) or lightens (-) the layer colour. */
internal class Piece(val path: Path, val layer: Int, val tone: Float, val ink: Boolean, val tree: Boolean = false) {
    /** A house's door and windows ride on its last piece, so they're drawn with the house and a neighbour in front hides them. */
    var doors: List<Pair<Rect, Float>> = emptyList()
    var panes: List<Pane> = emptyList()
}

internal class Pane(val r: Rect, val layer: Int, var lit: Boolean, val delay: Float, val trim: Boolean) {
    /** Fixes this window's bedtime when the lights go out one by one. */
    val seed = (r.left * 31 + r.top * 7).toInt()
}

internal class Town(val ridge: Path, val pieces: List<Piece>, val panes: List<Pane>, val doors: List<Pair<Rect, Float>>, val lamps: List<Offset>)

private class Rnd(seed: Int) {
    private val r = Random(seed)
    fun f() = r.nextFloat()
    fun f(a: Float, b: Float) = a + (b - a) * r.nextFloat()
    fun chance(p: Float) = r.nextFloat() < p
}

private fun rect(x0: Float, y0: Float, x1: Float, y1: Float) = Path().apply { addRect(Rect(x0, y0, x1, y1)) }
private fun poly(vararg pts: Float) = Path().apply {
    moveTo(pts[0], pts[1])
    var i = 2
    while (i < pts.size) { lineTo(pts[i], pts[i + 1]); i += 2 }
    close()
}

internal fun genTown(): Town {
    val rnd = Rnd(31)
    val pieces = mutableListOf<Piece>()
    val panes = mutableListOf<Pane>()
    val doors = mutableListOf<Pair<Rect, Float>>()
    val lamps = mutableListOf<Offset>()

    // Far: a rolling ridge with small rounded trees on it.
    val ridge = Path().apply {
        moveTo(-20f, DH)
        var x = -20f
        while (x <= 1940f) {
            val y = 880f + 14f * sin(x / 310f) + 9f * sin(x / 127f + 1.3f)
            lineTo(x, y); x += 20f
        }
        lineTo(1940f, DH); close()
        var t = 30f
        while (t < 1900f) {
            val y = 880f + 14f * sin(t / 310f) + 9f * sin(t / 127f + 1.3f)
            val r = rnd.f(22f, 34f)
            addOval(Rect(Offset(t, y - r * .6f), r))
            t += rnd.f(110f, 220f)
        }
    }

    fun house(kind: Int, x: Float, base: Float, k: Float, layer: Int, tone: Float, ink: Boolean): Float {
        // Returns the house's width. All sizes are at full scale, times k.
        val panes0 = panes.size; val doors0 = doors.size
        val w: Float; val wall: Float; val pitch: Float; val oh: Float; val side: Boolean
        when (kind) {
            0 -> { w = rnd.f(190f, 230f); wall = rnd.f(110f, 125f); pitch = rnd.f(.78f, .9f); oh = 16f; side = false } // gable cottage
            1 -> { w = rnd.f(280f, 330f); wall = 95f; pitch = rnd.f(.42f, .48f); oh = 22f; side = true }           // wide ranch
            2 -> { w = rnd.f(170f, 200f); wall = 175f; pitch = .67f; oh = 16f; side = false }                      // two storeys
            else -> { w = 220f; wall = 110f; pitch = 1f; oh = 16f; side = true }                                   // cottage with a dormer
        }
        val W = w * k; val H = wall * k; val O = oh * k
        val top = base - H
        val half = W / 2
        val rise = (if (side) .55f else 1f) * half * pitch
        val cx = x + W / 2
        val roofTone = tone + .14f

        // Chimney first, so the roof overlaps its foot and it can never float.
        if (rnd.chance(.5f)) {
            val cw = rnd.f(22f, 26f) * k
            val at = if (side) x + W * rnd.f(.22f, .3f) else cx + (if (rnd.chance(.5f)) 1 else -1) * half * rnd.f(.38f, .5f)
            val roofY = if (side) top - rise else top - rise * (1f - kotlin.math.abs(at - cx) / half)
            val up = rnd.f(34f, 46f) * k
            pieces += Piece(rect(at - cw / 2, roofY - up, at + cw / 2, roofY + 14f * k), layer, tone + .06f, ink)
            pieces += Piece(rect(at - cw / 2 - 4f * k, roofY - up - 5f * k, at + cw / 2 + 4f * k, roofY - up), layer, roofTone, ink)
        }
        if (kind == 1) { // attached garage with a flat roof
            val gw = 110f * k; val gh = 80f * k
            val gx = x + W - 2f // always on the right, inside this house's own width
            pieces += Piece(rect(gx, base - gh, gx + gw, base), layer, tone + .04f, ink)
            pieces += Piece(rect(gx - 6f * k, base - gh - 6f * k, gx + gw + 6f * k, base - gh), layer, roofTone, ink)
            if (layer == 2) doors += Rect(gx + 16f * k, base - 58f * k, gx + gw - 16f * k, base) to .22f
        }
        pieces += Piece(rect(x, top, x + W, base), layer, tone, ink)
        val roof = if (side) {
            val inset = rise * .9f
            poly(x - O, top + 4f * k, x + inset, top - rise, x + W - inset, top - rise, x + W + O, top + 4f * k)
        } else poly(x - O, top + 4f * k, cx, top - rise, x + W + O, top + 4f * k)
        pieces += Piece(roof, layer, roofTone, ink)
        if (kind == 3) { // dormer with its own small roof
            val dw = 44f * k; val dh = 40f * k
            val dx = cx - dw / 2; val dy = top - rise * .55f
            pieces += Piece(rect(dx, dy - dh / 2, dx + dw, dy + dh / 2), layer, tone, ink)
            pieces += Piece(poly(dx - 5f * k, dy - dh / 2 + 2f * k, cx, dy - dh / 2 - 14f * k, dx + dw + 5f * k, dy - dh / 2 + 2f * k), layer, roofTone, ink)
            panes += Pane(Rect(cx - 11f * k, dy - 12f * k, cx + 11f * k, dy + 14f * k), layer, rnd.chance(.5f), rnd.f(.7f, 2f), layer == 2)
        }

        // Door, its porch lamp, and windows spaced evenly around it.
        val doorX = if (kind == 1) x + W * .32f else cx
        val dw = 34f * k; val dh = 66f * k
        if (layer == 2) {
            doors += Rect(doorX - dw / 2, base - dh, doorX + dw / 2, base) to .25f
            lamps += Offset(doorX + dw / 2 + 12f * k, base - dh + 10f * k)
            if (kind == 2) { // a small porch roof over the door on two posts
                val py = base - dh - 12f * k
                pieces += Piece(rect(doorX - 45f * k, py - 8f * k, doorX + 45f * k, py), layer, roofTone, ink)
                pieces += Piece(rect(doorX - 40f * k, py, doorX - 36f * k, base), layer, tone + .1f, false)
                pieces += Piece(rect(doorX + 36f * k, py, doorX + 40f * k, base), layer, tone + .1f, false)
            }
        }
        val ww = 30f * k; val wh = 42f * k
        val pitchX = 66f * k
        val floors = if (kind == 2) listOf(.62f, .22f) else listOf(.38f)
        floors.forEachIndexed { fi, at ->
            val wy = top + H * (if (fi == 0 && kind == 2) .52f else at) - wh / 2
            val slots = when {
                kind == 1 -> listOf(-1f) // the ranch's other windows sit to the right, below
                fi == 0 -> listOf(-1f, 1f)
                else -> listOf(-1f, 0f, 1f)
            }
            for (s in slots) {
                val wx = doorX + s * pitchX * (if (kind == 1) 1.3f else 1f) - ww / 2
                if (wx < x + 10f * k || wx + ww > x + W - 10f * k) continue
                if (kind == 2 && fi == 0 && s == 0f) continue
                panes += Pane(Rect(wx, wy, wx + ww, wy + wh), layer, rnd.chance(.6f), .7f + kotlin.math.abs(wx - 960) / 960 * 1.1f + rnd.f() * .25f, layer == 2)
            }
        }
        if (kind == 1) { // the ranch's far windows
            for (s in listOf(.62f, .82f)) {
                val wx = x + W * s - ww / 2
                panes += Pane(Rect(wx, top + H * .3f, wx + ww, top + H * .3f + wh), layer, rnd.chance(.6f), rnd.f(.7f, 2f), layer == 2)
            }
        }
        pieces.last().doors = doors.subList(doors0, doors.size).toList()
        pieces.last().panes = panes.subList(panes0, panes.size).toList()
        return W + if (kind == 1) 110f * k else 0f
    }

    fun tree(kind: Int, tx: Float, layer: Int) {
        val tone = rnd.f(-.03f, .03f)
        when (kind) {
            0 -> { // round canopy of overlapping blobs, trunk in front
                val w = rnd.f(110f, 150f); val h = rnd.f(150f, 210f)
                val canopy = Path()
                val cy = LAWN - h + w * .45f
                repeat(6) { i ->
                    val a = i / 6f * 2 * PI.toFloat()
                    val r = w * rnd.f(.26f, .34f)
                    canopy.addOval(Rect(Offset(tx + kotlin.math.cos(a) * w * .22f, cy + sin(a) * w * .16f), r))
                }
                canopy.addOval(Rect(Offset(tx, cy), w * .32f))
                pieces += Piece(Path().apply { op(canopy, canopy, androidx.compose.ui.graphics.PathOperation.Union) }, layer, tone, true, tree = true)
                pieces += Piece(poly(tx - 7f, LAWN, tx - 4f, cy + w * .2f, tx + 4f, cy + w * .2f, tx + 7f, LAWN), layer, tone + .2f, true)
            }
            1 -> { // tall poplar
                val h = rnd.f(230f, 260f)
                val p = Path().apply {
                    moveTo(tx, LAWN - h)
                    quadraticTo(tx + 34f, LAWN - h * .55f, tx + 4f, LAWN - 34f)
                    lineTo(tx - 4f, LAWN - 34f)
                    quadraticTo(tx - 34f, LAWN - h * .55f, tx, LAWN - h)
                    close()
                }
                pieces += Piece(p, layer, tone, true, tree = true)
                pieces += Piece(rect(tx - 5f, LAWN - 40f, tx + 5f, LAWN), layer, tone + .2f, true)
            }
            else -> { // pine: stacked triangles
                val h = rnd.f(200f, 240f)
                val p = Path()
                for (i in 0 until 4) {
                    val ty = LAWN - h + i * h * .2f
                    val hw = 26f + i * 14f
                    p.addPath(poly(tx, ty, tx + hw, ty + h * .32f, tx - hw, ty + h * .32f))
                }
                pieces += Piece(Path().apply { op(p, p, androidx.compose.ui.graphics.PathOperation.Union) }, layer, tone, true, tree = true)
                pieces += Piece(rect(tx - 6f, LAWN - h * .2f, tx + 6f, LAWN), layer, tone + .2f, true)
            }
        }
    }

    // Mid row: small houses, no ink, set back.
    var x = -60f
    var last = -1
    while (x < 1960f) {
        var kind = (rnd.f() * 4).toInt().coerceAtMost(3)
        if (kind == last) kind = (kind + 1) % 4
        last = kind
        x += house(kind, x, MID_BASE + rnd.f(-6f, 6f), .62f, 1, rnd.f(-.04f, .04f), false) + rnd.f(40f, 140f)
    }

    // Near street: houses with trees between some of them. Trees are drawn behind their neighbours.
    val near = mutableListOf<() -> Unit>()
    x = -40f
    last = -1
    var treeKind = 0
    while (x < 1960f) {
        if (rnd.chance(.45f)) {
            val tx = x + rnd.f(30f, 60f)
            val k = treeKind
            near.add(0) { tree(k, tx, 2) } // behind
            treeKind = (treeKind + 1 + (rnd.f() * 2).toInt()) % 3
            x += rnd.f(80f, 120f)
        } else x += rnd.f(26f, 50f)
        var kind = (rnd.f() * 4).toInt().coerceAtMost(3)
        if (kind == last) kind = (kind + 1) % 4
        last = kind
        val hx = x
        val setback = rnd.f(-12f, 0f)
        val tone = rnd.f(-.04f, .04f)
        val start = pieces.size
        x += house(kind, hx, LAWN + setback, 1f, 2, tone, true)
        // keep the house's pieces in front of the trees queued so far
        val built = pieces.subList(start, pieces.size).toList()
        repeat(built.size) { pieces.removeAt(pieces.size - 1) }
        near.add { pieces.addAll(built) }
    }
    near.forEach { it() }
    return Town(ridge, pieces, panes, doors, lamps)
}

private fun shade(c: Color, t: Float) = if (t >= 0) lerp(c, Color(0xFF0B0E18), t.coerceAtMost(1f)) else lerp(c, Color.White, (-t).coerceAtMost(1f))

/** Draw the porch view. [iv] is the intro clock (windows come on one by one), [lightsOut] the share of windows switched off. */
internal fun DrawScope.drawTown(town: Town, look: SkyLook, iv: Float) {
    val inkColor = lerp(PORCH_INK.copy(alpha = .85f), Color(0xFFF3E6CF).copy(alpha = .22f), look.night)
    val line = Stroke(3f - .8f * look.night, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(town.ridge, look.far)
    val glass = lerp(Color(0xFF5E7A93), look.near, .45f * look.night + .2f)
    val trim = lerp(Color(0xFFEDE3D0), look.near, .55f + .3f * look.night)
    town.pieces.forEach { p ->
        val base = when (p.layer) { 0 -> look.far; 1 -> look.mid; else -> if (p.tree) lerp(look.near, look.lawn, .35f) else look.near }
        drawPath(p.path, shade(base, p.tone))
        if (p.ink) drawPath(p.path, inkColor, style = line)
        p.doors.forEach { (r, t) ->
            drawRect(shade(look.near, t), r.topLeft, r.size)
            drawRect(inkColor, r.topLeft, r.size, style = line)
        }
        drawPanes(p.panes, look, iv, glass, trim)
    }
    drawLawn(look)
}

/** A house's windows: glass, the warm light if someone's home, then frame, cross bars and sill. */
private fun DrawScope.drawPanes(list: List<Pane>, look: SkyLook, iv: Float, glass: Color, trim: Color) {
    list.forEach { w ->
        val i = w.seed
        val r = w.r
        drawRect(glass, r.topLeft, r.size)
        if (w.lit) {
            val bedtime = ((i * 2654435761L) % 1000L) / 1000f
            val out = ((look.lightsOut - bedtime) / .03f).coerceIn(0f, 1f)
            val a = ((iv - w.delay) / .3f).coerceIn(0f, 1f) * look.windows * (1f - out)
            if (a > 0f) {
                if (w.layer == 2) drawCircle(Color(0xFFF4C27A).copy(alpha = .18f * a), 26f, r.center)
                drawRect(Color(0xFFF4C27A).copy(alpha = a), r.topLeft, r.size)
                drawRect(Color(0xFFFFE3A8).copy(alpha = a), Offset(r.left + r.width * .25f, r.top + r.height * .2f), Size(r.width * .5f, r.height * .45f))
            }
        }
        if (w.trim) {
            drawRect(trim, r.topLeft, r.size, style = Stroke(3f))
            drawLine(trim, Offset(r.center.x, r.top), Offset(r.center.x, r.bottom), 1.5f)
            drawLine(trim, Offset(r.left, r.center.y), Offset(r.right, r.center.y), 1.5f)
            drawRect(trim, Offset(r.left - 3f, r.bottom), Size(r.width + 6f, 4f))
        }
    }
}

private fun DrawScope.drawLawn(look: SkyLook) {
    // Lawn: a gentle curve with a lighter lip.
    val lawn = Path().apply {
        moveTo(-20f, LAWN)
        var x = -20f
        while (x <= 1940f) { lineTo(x, LAWN + 5f * sin(x / 260f)); x += 20f }
        lineTo(1940f, DH); lineTo(-20f, DH); close()
    }
    drawPath(lawn, look.lawn)
    drawPath(Path().apply {
        moveTo(-20f, LAWN)
        var x = -20f
        while (x <= 1940f) { lineTo(x, LAWN + 5f * sin(x / 260f)); x += 20f }
    }, lerp(look.lawn, Color.White, .15f), style = Stroke(3f))
}

/** The porch rail: low, so it frames the bottom edge without crowding what sits above it. */
internal fun DrawScope.drawPorchRail(look: SkyLook) {
    val wood = lerp(look.near, PORCH_INK, .45f)
    val floor = lerp(look.near, Color(0xFF4A3A30), .5f)
    val top = 1034f
    drawRect(floor, Offset(0f, 1066f), Size(DW, DH - 1066f))
    drawRect(wood, Offset(0f, top), Size(DW, 6f))
    drawRect(wood, Offset(0f, top + 24f), Size(DW, 5f))
    var x = 13f
    var i = 0
    while (x < DW) {
        if (i % 8 == 0) drawRect(wood, Offset(x - 7f, top - 8f), Size(14f, 1066f - top + 8f))
        else drawRect(wood, Offset(x - 3f, top + 6f), Size(6f, 1066f - top - 6f))
        x += 26f; i++
    }
}

/** The porch sun by day: a pale disc with an ink line and short strokes, like the time's-up drawing. */
internal fun DrawScope.drawInkSun(c: Offset, a: Float, color: Color) {
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = .2f * a), Color.Transparent), c, 190f), 190f, c)
    drawCircle(color.copy(alpha = a), 64f, c)
    drawCircle(PORCH_INK.copy(alpha = .8f * a), 64f, c, style = Stroke(3f))
    for (i in 0 until 8) {
        val ang = i / 8f * 2 * PI.toFloat()
        val d = Offset(kotlin.math.cos(ang), sin(ang))
        drawLine(PORCH_INK.copy(alpha = .8f * a), c + d * 80f, c + d * 100f, 3f, cap = StrokeCap.Round)
    }
}

/** Morning and evening: a plain disc low in the sky, half behind the far ridge. */
internal fun DrawScope.drawLowPorchSun(cx: Float, a: Float, color: Color) {
    val c = Offset(cx, 870f)
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = .3f * a), Color.Transparent), c, 260f), 260f, c)
    drawCircle(color.copy(alpha = a), 92f, c)
}

/** A crescent moon in cream with a soft ink line. */
internal fun DrawScope.drawInkMoon(c: Offset, a: Float) {
    val moon = Path().apply { addOval(Rect(c, 52f)) }
    val bite = Path().apply { addOval(Rect(Offset(c.x + 22f, c.y - 16f), 50f)) }
    val crescent = Path().apply { op(moon, bite, androidx.compose.ui.graphics.PathOperation.Difference) }
    drawCircle(Brush.radialGradient(listOf(Color(0x33F3EAD3).copy(alpha = .2f * a), Color.Transparent), c, 140f), 140f, c)
    drawPath(crescent, Color(0xFFF3EAD3).copy(alpha = a))
    drawPath(crescent, PORCH_INK.copy(alpha = .5f * a), style = Stroke(2.5f))
}

/** A flat cloud with an ink line, like the time's-up cloud. */
internal fun DrawScope.drawInkCloud(x: Float, y: Float, w: Float, h: Float, color: Color) {
    val p = Path().apply {
        addOval(Rect(Offset(x + w * .25f, y + h * .55f), h * .45f))
        addOval(Rect(Offset(x + w * .45f, y + h * .35f), h * .6f))
        addOval(Rect(Offset(x + w * .68f, y + h * .5f), h * .5f))
        addRect(Rect(x + w * .25f, y + h * .55f, x + w * .68f, y + h))
    }
    val outline = Path().apply { op(p, p, androidx.compose.ui.graphics.PathOperation.Union) }
    drawPath(outline, color)
    drawPath(outline, PORCH_INK.copy(alpha = .45f * color.alpha), style = Stroke(2.5f))
}
