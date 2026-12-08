package app.screenporch.tv.sky

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/*
 * The view from the porch, drawn like the time's-up DAY scene: two sweeping hills, one big tree,
 * and a few houses far off on the hill among small trees, seen over the porch rail. Everything is a
 * flat wash with an ink line, in three pen weights: the full pen up close (near hill, big tree, rail),
 * a middle pen for the far hill and the sky, and a fine pen for everything far off on the hill.
 * Houses are drawn in three-quarter view (gable end lit by the sun on the left, long side receding
 * in shade) so they read as buildings, not stamps. At night their windows glow and go out one by one.
 */

internal val PORCH_INK = Color(0xFF2B2542)

/** The three pens. */
private const val PEN_NEAR = 4.5f
private const val PEN_MID = 3f
private const val PEN_FAR = 1.5f

/** How a piece is coloured, resolved against the current sky each draw. */
internal fun interface Wash { fun color(p: Pal): Color }

/**
 * One drawn piece: a [fill] wash, then a line [line] wide: in ink at [ink] strength, or in [edge]'s colour.
 * [open] paths are only ever stroked.
 */
internal class Piece(
    val path: Path,
    val fill: Wash?,
    line: Float = 0f,
    val ink: Float = 0f,
    val open: Boolean = false,
    val edge: Wash? = null,
    /** A building's windows, drawn with it so whatever stands in front also hides them. */
    val panes: List<Pane> = emptyList(),
) {
    val stroke = if (line > 0f) Stroke(line, cap = StrokeCap.Round, join = StrokeJoin.Round) else null
}

/** A window. [steady] ones (a barn's) never light up and are never picked to flip. */
internal class Pane(val r: Rect, var lit: Boolean, val delay: Float, val steady: Boolean = false) {
    /** Fixes this window's bedtime when the lights go out one by one. */
    val seed = (r.left * 31 + r.top * 7).toInt()
    /** The soft glow round a lit window: about half again the window's height, built once. */
    val glowR = r.height * 1.5f
    val glow = Brush.radialGradient(listOf(Color(0x66FFC77E), Color(0x00FFC77E)), r.center, glowR)
}

internal class Town(val pieces: List<Piece>, val panes: List<Pane>, val lamps: List<Offset>) {
    /** Windows that can go on and off. */
    val flippable = panes.filter { !it.steady }
}

/** Colours for one draw, from the sky look: far things take on the far hill's light, and sink into it at night. */
internal class Pal(val look: SkyLook) {
    val night = look.night
    val ink = lerp(PORCH_INK, Color(0xFFF3E6CF), night)
    val inkK = 1f - .75f * night
    /** How far things sink into the far hill's colour: a little by day, a touch more at dawn and dusk, mostly at night. */
    private val dim = maxOf(night * .9f, look.windows * .25f)
    fun haze(c: Color, k: Float = .16f) = lerp(c, look.far, k + (1f - k) * .8f * dim)
    fun shade(c: Color, k: Float = .2f) = lerp(c, Color(0xFF5B4B6E), k)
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
    fun edge() = Path().apply { moveTo(-20f, y(-20f)); var x = -20f; while (x < 1940f) { x += 12f; lineTo(x, y(x)) } }
    /** The hill's wash, closed at [bottom] (the far hill stops just under the near one). */
    fun fill(bottom: Float = DH) = edge().apply { lineTo(1940f, bottom); lineTo(-20f, bottom); close() }
}

private val FAR = Hill(-20f, 842f, 360f, 806f, 860f, 858f, 1380f, 826f, 1720f, 772f, 1940f, 790f)
private val NEAR = Hill(-20f, 900f, 260f, 872f, 720f, 930f, 1180f, 904f, 1560f, 932f, 1940f, 884f)

private fun poly(vararg pts: Float) = Path().apply {
    moveTo(pts[0], pts[1])
    var i = 2
    while (i < pts.size) { lineTo(pts[i], pts[i + 1]); i += 2 }
    close()
}
private fun poly(pts: List<Offset>) = Path().apply {
    moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) }; close()
}
private fun rect(x0: Float, y0: Float, x1: Float, y1: Float) = Path().apply { addRect(Rect(x0, y0, x1, y1)) }

// The calm scene's tree, line for line: trunk from (520,770) up to (520,612), canopy above it. Parsed once.
private val TRUNK by lazy { PathParser().parsePathString("M520 770 C 514 720, 526 660, 520 612").toPath() }
private val CANOPY by lazy {
    PathParser().parsePathString("M520 612 c -78 4 -120 -50 -96 -104 c -44 -46 4 -122 70 -108 c 24 -56 122 -54 142 2 c 66 -8 96 66 52 108 c 22 56 -22 106 -100 102 z").toPath()
}
private fun placed(src: Path, x: Float, base: Float, kx: Float, ky: Float) = Path().apply {
    addPath(src)
    transform(Matrix().apply { translate(x, base); scale(kx, ky); translate(-520f, -770f) })
}

// House colours (day hues; the sky look hazes and darkens them).
private val CREAM = Color(0xFFF7ECDA)
private val STONE = Color(0xFFD6DCE6)
private val BUTTER = Color(0xFFF3E0B4)
private val BARN = Color(0xFFD38A76)
private val SLATE = Color(0xFF8D97B5)
private val CLAY = Color(0xFFD39A82)
private val SAGE = Color(0xFF8DB5AE)
private val BRICK = Color(0xFFB9826E)
private val TRIM = Color(0xFFFBF6EC)

private class Builder {
    val pieces = mutableListOf<Piece>()
    val panes = mutableListOf<Pane>()
    val lamps = mutableListOf<Offset>()
    private var n = 0

    fun hill(h: Hill, fill: Wash, line: Float, ink: Float, bottom: Float = DH) {
        pieces += Piece(h.fill(bottom), fill)
        pieces += Piece(h.edge(), null, line, ink, open = true)
    }

    /** The calm tree at scale [k]: far trees get the fine pen, the near one the full pen. */
    fun tree(x: Float, base: Float, k: Float, near: Boolean = false, flip: Boolean = false, bush: Boolean = false) {
        val ink = if (near) .9f else .5f
        val sx = if (flip) -k else k
        // Far off, the trunk mostly hides in the grass: the canopy sits low on a short stub (none for a bush).
        val drop = if (near) 0f else if (bush) 150f * k else 84f * k
        if (!bush) pieces += Piece(placed(TRUNK, x, base, sx, if (near) k else k * .48f), null, if (near) PEN_NEAR + .5f else PEN_FAR + .2f, ink, open = true)
        val leaf = if (near) {
            // By day a sunny green; at night it lifts toward the far hill so it never turns into a black hole.
            Wash { lerp(lerp(it.look.mid, Color.White, .14f * (1f - it.night)), lerp(it.look.far, Color.White, .12f), .55f * it.night) }
        } else {
            Wash { it.haze(it.look.mid, .08f) }
        }
        pieces += Piece(placed(CANOPY, x, base + drop, sx, k), leaf, if (near) PEN_NEAR else PEN_FAR, ink)
    }

    /** A soft shadow cast away from the sun, where a building meets the hill. */
    private fun ground(x0: Float, x1: Float, base: Float, h: Float) {
        pieces += Piece(Path().apply { addOval(Rect(x0 + 2f, base - 2.5f, x1 + h * .6f, base + 4f)) }, { it.ink.copy(alpha = .18f * it.inkK) })
    }

    private fun window(x: Float, y: Float, w: Float = 5.5f, h: Float = 8f, steady: Boolean = false) {
        // A window the near hill hides is never drawn, so it can never be the one that flips.
        if (y + h > NEAR.y(x + w / 2) - 1f) return
        n++
        panes += Pane(Rect(x, y, x + w, y + h), !steady && n % 3 != 1, .6f + (n % 7) * .22f, steady)
    }

    enum class Kind { COTTAGE, CAPE, SALTBOX, BARN }

    /**
     * A building in three-quarter view. The gable end ([g] wide, walls [h] high, ridge [r] above them) faces
     * left into the sun; the long side ([s] deep) recedes to the right in shade, foreshortened, under the roof.
     */
    fun building(kind: Kind, x: Float, base: Float, g: Float, h: Float, r: Float, s: Float, wall: Color, roof: Color, line: Float = PEN_FAR) {
        val first = panes.size
        shell(kind, x, base, g, h, r, s, wall, roof, line)
        pieces += Piece(Path(), null, panes = panes.subList(first, panes.size).toList())
    }

    private fun shell(kind: Kind, x: Float, base: Float, g: Float, h: Float, r: Float, s: Float, wall: Color, roof: Color, line: Float) {
        val ink = .5f
        val top = base - h
        val oh = 3f // roof overhang at gable and back
        val sd = s * .6f // the long side, foreshortened
        val dz = sd * .07f // how much its far end rises toward the vanishing point
        /** [p] carried [t] of the way back along the long side, rising toward the vanishing point (more up high). */
        fun back(p: Offset, t: Float = 1f) = Offset(p.x + sd * t, p.y - dz * t * (.4f + .6f * ((base - p.y) / (h + r)).coerceIn(0f, 1f)))
        val lit = Wash { it.haze(wall) }
        val dark = Wash { it.haze(it.shade(wall, .18f)) }
        val roofLit = Wash { it.haze(roof) }
        val roofDark = Wash { it.haze(it.shade(roof, .22f)) }

        // Gable outline, left eave → ridge → right eave.
        val rightWall = if (kind == Kind.SALTBOX) h * .55f else h
        val eR = Offset(x + g, base - rightWall)
        val eL = Offset(x, top)
        val gable: List<Offset> = when (kind) {
            Kind.BARN -> listOf(eL, Offset(x + g * .17f, top - r * .58f), Offset(x + g / 2, top - r), Offset(x + g * .83f, top - r * .58f), eR)
            Kind.SALTBOX -> listOf(eL, Offset(x + g * .36f, top - r), eR)
            else -> listOf(eL, Offset(x + g / 2, top - r), eR)
        }
        val ridgeAt = gable.indices.minBy { gable[it].y }
        val ridge = gable[ridgeAt]
        val bR = Offset(x + g, base)
        ground(x, back(bR).x, base, h)

        // Long side wall, in shade, with a strip of shadow under the eave.
        pieces += Piece(poly(listOf(eR, back(eR), back(bR), bR)), dark, line, ink)
        pieces += Piece(poly(listOf(eR, back(eR), back(eR).copy(y = back(eR).y + 2.5f), eR.copy(y = eR.y + 2.5f))), { it.haze(it.shade(wall, .45f)) })
        // Gable end, in sun, on a low stone footing.
        pieces += Piece(Path().apply {
            moveTo(x, base); gable.forEach { lineTo(it.x, it.y) }; lineTo(x + g, base); close()
        }, lit, line, ink)
        pieces += Piece(poly(listOf(Offset(x, base - 1.8f), Offset(x + g, base - 1.8f), back(bR.copy(y = base - 1.8f)), back(bR), Offset(x, base))), { it.haze(it.shade(STONE, .3f)) })

        // Roof planes: each slope right of the ridge, carried back along the long side.
        val slopes = gable.subList(ridgeAt, gable.size).zipWithNext()
        slopes.forEachIndexed { i, (p, q0) ->
            val q = if (i == slopes.size - 1) past(p, q0, 4f) else q0
            val tone = if (kind == Kind.BARN && i > 0) roofDark else roofLit
            val pb = back(p); val qb = back(q)
            pieces += Piece(poly(p.x - oh, p.y, pb.x + oh, pb.y, qb.x + oh, qb.y, q.x - oh, q.y), tone, line, ink)
        }
        // The verge: the roof's edge showing along the sunny gable, as a band just outside it.
        val up = gable.subList(0, ridgeAt + 1).reversed()
        pieces += Piece(Path().apply {
            moveTo(up[0].x, up[0].y - 1.2f); up.drop(1).forEach { lineTo(it.x - .6f, it.y - 1.2f) }
            past(up[up.size - 2], up.last(), 4f).let { lineTo(it.x - .6f, it.y - 1.2f) }
        }, null, 2.2f, open = true, edge = roofDark)

        /** A spot on the long side: [t] of the way back, [y] on the near corner. */
        fun side(t: Float, y: Float) = back(Offset(x + g, y), t)

        when (kind) {
            Kind.COTTAGE -> {
                // Porch along the long side: a shed roof on two slim posts, its shadow on the wall, the door and lamp beneath.
                val py = top + h * .46f
                val a = side(0f, py); val b = side(1f, py)
                pieces += Piece(poly(listOf(a, b, Offset(b.x + 4f, b.y + 8f), Offset(a.x + 2f, a.y + 8f))), roofLit, line, ink)
                pieces += Piece(poly(listOf(Offset(a.x, a.y + 8f), Offset(b.x, b.y + 8f), Offset(b.x, b.y + 11f), Offset(a.x, a.y + 11f))), { it.haze(it.shade(wall, .4f)) })
                listOf(.08f, .96f).forEach { t ->
                    val p = side(t, py + 8f)
                    pieces += Piece(rect(p.x + 2f - .7f, p.y, p.x + 2f + .7f, side(t, base).y), { it.haze(TRIM) })
                }
                val d = side(.3f, base - 12f)
                pieces += Piece(rect(d.x, d.y, d.x + 6f, d.y + 12f), { it.haze(it.shade(wall, .5f)) })
                lamps += Offset(d.x + 10f, d.y + 1f)
                side(.66f, base - 11f).let { window(it.x, it.y) }
                window(x + g / 2 - 2.75f, top + h * .3f)
                window(x + g / 2 - 2f, top - r * .45f, 4f, 5.5f)
                chimney(back(ridge, .74f))
            }
            Kind.CAPE -> {
                // The long side is a cape's front: centred door, windows either side, chimney in the middle.
                window(x + g * .28f - 2.75f, top + h * .28f)
                window(x + g * .72f - 2.75f, top + h * .28f)
                window(x + g / 2 - 2f, top - r * .5f, 4f, 5.5f)
                listOf(.16f, .33f, .67f, .84f).forEach { t -> side(t, top + h * .28f).let { window(it.x - 2.75f, it.y) } }
                val d = side(.5f, base - 13f)
                pieces += Piece(rect(d.x - 3.5f, d.y, d.x + 3.5f, d.y + 13f), { it.haze(it.shade(wall, .5f)) })
                chimney(back(ridge, .5f))
            }
            Kind.SALTBOX -> {
                window(x + g * .2f - 2.75f, top + h * .2f)
                window(x + g * .2f - 2.75f, top + h * .56f)
                window(x + g * .55f - 2.75f, top + h * .56f)
                listOf(.3f, .7f).forEach { t -> side(t, base - rightWall * .62f).let { window(it.x, it.y) } }
                chimney(back(ridge, .5f))
            }
            Kind.BARN -> {
                // Big doors in the gable end and a hayloft door above them. Barns stay dark at night.
                val dw = g * .44f
                val dl = x + g / 2 - dw / 2; val dr = x + g / 2 + dw / 2; val dt = base - h * .85f
                pieces += Piece(rect(dl, dt, dr, base), { it.haze(it.shade(wall, .35f)) }, line, ink)
                pieces += Piece(Path().apply { moveTo(dl, dt); lineTo(dr, base); moveTo(dr, dt); lineTo(dl, base) }, null, 1f, open = true, edge = { it.haze(TRIM) })
                window(x + g / 2 - 3f, top - r * .5f, 6f, 7f, steady = true)
                listOf(.3f, .7f).forEach { t -> side(t, top + h * .3f).let { window(it.x, it.y, steady = true) } }
            }
        }
    }

    /** [b] carried [by] further along the line from [a]. */
    private fun past(a: Offset, b: Offset, by: Float): Offset {
        val d = hypot(b.x - a.x, b.y - a.y)
        return Offset(b.x + (b.x - a.x) / d * by, b.y + (b.y - a.y) / d * by)
    }

    /** A slim brick chimney standing on the ridge at [at]. */
    private fun chimney(at: Offset) {
        pieces += Piece(rect(at.x - 2.5f, at.y - 6f, at.x + 2.5f, at.y + 5f), { it.haze(BRICK) }, PEN_FAR * .8f, .5f)
        pieces += Piece(rect(at.x - 3f, at.y - 7.5f, at.x + 3f, at.y - 5.5f), { it.haze(it.shade(BRICK, .3f)) })
    }

    fun silo(x: Float, base: Float, w: Float, h: Float) {
        ground(x, x + w, base, h * .4f)
        val dome = Rect(x, base - h - w / 2, x + w, base - h + w / 2)
        val body = Path().apply { moveTo(x, base); lineTo(x, base - h); arcTo(dome, 180f, 180f, false); lineTo(x + w, base); close() }
        pieces += Piece(body, { it.haze(it.shade(STONE, .28f)) })
        pieces += Piece(Path().apply {
            moveTo(x, base); lineTo(x, base - h); arcTo(dome, 180f, 60f, false); lineTo(x + w * .42f, base); close()
        }, { it.haze(STONE) })
        // A few faint hoops.
        pieces += Piece(Path().apply { listOf(.3f, .55f, .8f).forEach { moveTo(x, base - h * it); lineTo(x + w, base - h * it) } }, null, .8f, .3f, open = true)
        pieces += Piece(body, null, PEN_FAR * .8f, .5f)
    }
}

/** The lowest point of the far hill under [x0]..[x1], so a building stands on it rather than hanging off a slope. */
private fun ground(x0: Float, x1: Float): Float {
    var y = 0f
    var x = x0
    while (x <= x1) { y = maxOf(y, FAR.y(x)); x += 4f }
    return y
}

internal fun genTown(): Town {
    val b = Builder()
    // The far hill's wash stops just under the near hill's lowest point, so it never paints under the rail.
    b.hill(FAR, { it.look.far }, PEN_MID, .75f, bottom = 945f)

    // A barn and silo far off on the left of the hill, a tree either side. Furthest away, so the finest line.
    b.tree(566f, ground(556f, 576f) + 2f, .22f)
    b.silo(706f, ground(706f, 719f) + 2f, 13f, 62f)
    b.building(Builder.Kind.BARN, 630f, ground(630f, 720f) + 2f, 48f, 27f, 29f, 64f, BARN, SLATE, line = 1.2f)
    b.tree(780f, ground(770f, 790f) + 2f, .25f, flip = true)
    b.tree(806f, ground(796f, 816f) + 4f, .17f)

    // The neighbours: a small cluster in a copse on the right of the crest, a bush or two in front of them;
    // the saltbox below looks over the near hill's shoulder. Trees behind first, then houses, then what's in front.
    b.tree(1552f, ground(1542f, 1562f) + 2f, .27f)
    b.tree(1706f, ground(1696f, 1716f) - 8f, .3f, flip = true)
    b.tree(1866f, ground(1856f, 1876f) - 2f, .26f)
    b.building(Builder.Kind.CAPE, 1572f, ground(1569f, 1666f) + 2f, 44f, 20f, 21f, 80f, CREAM, SLATE)
    b.building(Builder.Kind.COTTAGE, 1748f, ground(1745f, 1830f) + 2f, 42f, 32f, 27f, 62f, BUTTER, CLAY)
    b.tree(1662f, ground(1655f, 1670f) + 5f, .15f, bush = true)
    b.tree(1744f, ground(1738f, 1750f) + 6f, .13f, bush = true)
    b.tree(1678f, 916f, .26f, flip = true)
    b.building(Builder.Kind.SALTBOX, 1700f, 917f, 46f, 40f, 30f, 52f, STONE, SAGE, line = 1.8f)
    b.tree(1836f, 922f, .19f, bush = true)

    b.hill(NEAR, { it.look.lawn }, PEN_NEAR, .85f)
    // The big tree on the near hill, as in the calm scene, its crown kept clear of the tiles.
    b.tree(168f, NEAR.y(168f) + 16f, .74f, near = true)
    return Town(b.pieces, b.panes, b.lamps)
}

/** Draw the porch view. [iv] is the intro clock (windows come on one by one). */
internal fun DrawScope.drawTown(town: Town, look: SkyLook, iv: Float) {
    val pal = Pal(look)
    town.pieces.forEach { p ->
        if (!p.open) p.fill?.let { drawPath(p.path, it.color(pal)) }
        p.stroke?.let { stroke ->
            val c = p.edge?.color(pal) ?: pal.ink.copy(alpha = p.ink * pal.inkK)
            if (c.alpha > 0f) drawPath(p.path, c, style = stroke)
        }
        if (p.panes.isNotEmpty()) drawPanes(p.panes, pal, iv)
    }
}

private val LIT_GLASS = Color(0xFFF6C985)

/** Windows: barely there by day, a warm glow at night that goes out one window at a time. */
private fun DrawScope.drawPanes(list: List<Pane>, pal: Pal, iv: Float) {
    val look = pal.look
    val glass = pal.ink.copy(alpha = .15f * (1f - pal.night) + .12f * pal.night)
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

private val RAIL_PEN = Stroke(3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
/** Tall posts at the screen ends and either side of the screen-time panel (which spans at most x 426–1496). */
private val RAIL_POSTS = listOf(46f, 386f, 1536f, 1874f)

/** The porch rail, in the calm scenes' pen: a cap rail on spindles, posts framing the view, washed in warm wood. */
internal fun DrawScope.drawPorchRail(look: SkyLook) {
    val pal = Pal(look)
    val wood = lerp(Color(0xFFE6D2BA), Color(0xFF2C2A42), look.night * .7f)
    val ink = pal.ink.copy(alpha = .9f * pal.inkK)
    val top = 1046f
    val cap = 12f
    // Spindles every 68px, hanging from the cap rail to the bottom edge; none where a post stands.
    var x = 12f
    while (x < DW) {
        if (RAIL_POSTS.none { kotlin.math.abs(it - x) < 30f }) {
            drawRect(wood, Offset(x - 6f, top + cap), Size(12f, DH - top))
            drawRect(ink, Offset(x - 6f, top + cap), Size(12f, DH - top + 10f), style = RAIL_PEN)
        }
        x += 68f
    }
    drawRect(wood, Offset(-10f, top), Size(DW + 20f, cap))
    drawRect(ink, Offset(-10f, top), Size(DW + 20f, cap), style = RAIL_PEN)
    RAIL_POSTS.forEach { px ->
        val y0 = top - 26f
        drawRect(wood, Offset(px - 13f, y0), Size(26f, DH - y0 + 10f))
        drawRect(ink, Offset(px - 13f, y0), Size(26f, DH - y0 + 10f), style = RAIL_PEN)
        drawLine(ink, Offset(px - 13f, y0 + 6f), Offset(px + 13f, y0 + 6f), 2.5f)
    }
}

private val SUN_GLOW_PEN = Stroke(PEN_MID)

/** The porch sun by day: the calm scene's sun, a pale disc with an ink line and eight short strokes. */
internal fun DrawScope.drawInkSun(c: Offset, a: Float, color: Color) {
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = .14f * a), Color.Transparent), c, 170f), 170f, c)
    drawCircle(color.copy(alpha = a), 64f, c)
    drawCircle(PORCH_INK.copy(alpha = .85f * a), 64f, c, style = SUN_GLOW_PEN)
    for (i in 0 until 8) {
        val ang = i / 8f * 2 * PI.toFloat()
        val d = Offset(cos(ang), sin(ang))
        drawLine(PORCH_INK.copy(alpha = .85f * a), c + d * 84f, c + d * 112f, PEN_MID, cap = StrokeCap.Round)
    }
}

/** Morning and evening: a big low disc half behind the far hill, with a soft ink line. */
internal fun DrawScope.drawLowPorchSun(cx: Float, a: Float, color: Color) {
    val c = Offset(cx, 820f)
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = .3f * a), Color.Transparent), c, 260f), 260f, c)
    drawCircle(color.copy(alpha = a), 92f, c)
    drawCircle(PORCH_INK.copy(alpha = .4f * a), 92f, c, style = SUN_GLOW_PEN)
}

/** A crescent moon in cream with a soft ink line. */
internal fun DrawScope.drawInkMoon(c: Offset, a: Float) {
    val moon = Path().apply { addOval(Rect(c, 52f)) }
    val bite = Path().apply { addOval(Rect(Offset(c.x + 22f, c.y - 16f), 50f)) }
    val crescent = Path().apply { op(moon, bite, androidx.compose.ui.graphics.PathOperation.Difference) }
    drawCircle(Brush.radialGradient(listOf(Color(0xFFF3EAD3).copy(alpha = .08f * a), Color.Transparent), c, 120f), 120f, c)
    drawPath(crescent, Color(0xFFF3EAD3).copy(alpha = a))
    drawPath(crescent, PORCH_INK.copy(alpha = .5f * a), style = SUN_GLOW_PEN)
}

// The calm scene's cloud: two humps and a flat base, about 200×80 from the origin.
private val CLOUD = PathParser().parsePathString("M40 30 c 30 -40 90 -40 110 0 c 40 -10 70 30 40 50 h -170 c -30 -20 -10 -60 20 -50").toPath()

/** The calm scene's cloud, [w] wide with its top left at ([x], [y]). */
internal fun DrawScope.drawInkCloud(x: Float, y: Float, w: Float, color: Color) {
    val k = w / 200f
    withTransform({ translate(x, y); scale(k, k, Offset.Zero) }) {
        drawPath(CLOUD, color)
        drawPath(CLOUD, PORCH_INK.copy(alpha = .8f * color.alpha), style = Stroke(PEN_MID / k, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
