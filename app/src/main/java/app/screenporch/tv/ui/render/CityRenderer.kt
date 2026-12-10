package app.screenporch.tv.ui.render

import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.PERSON_COLORS
import app.screenporch.tv.data.Person
import app.screenporch.tv.sky.DH
import app.screenporch.tv.sky.DW
import app.screenporch.tv.sky.HORIZON
import app.screenporch.tv.sky.LocalSky
import app.screenporch.tv.sky.SceneLook
import app.screenporch.tv.sky.SkyLook
import app.screenporch.tv.ui.INK
import app.screenporch.tv.ui.NeonText
import app.screenporch.tv.ui.PANEL
import app.screenporch.tv.ui.QUIET
import app.screenporch.tv.ui.Themes
import app.screenporch.tv.ui.CalmScene
import app.screenporch.tv.ui.TimeUpPalette
import app.screenporch.tv.ui.Words
import app.screenporch.tv.ui.drawPenTimeUpScene
import app.screenporch.tv.ui.focusGlow
import app.screenporch.tv.ui.neon
import app.screenporch.tv.ui.rememberBaked
import app.screenporch.tv.ui.u
import app.screenporch.tv.ui.us
import kotlin.math.abs
import kotlin.math.pow
import kotlin.random.Random

/** Neon-city renderer for the City Lights style: dark glass panels, glowing tubes, city skyline. */
object CityRenderer : ThemeRenderer {

    @Composable
    override fun FocusBox(
        color: Color,
        modifier: Modifier,
        fr: FocusRequester?,
        selected: Boolean,
        shape: RoundedCornerShape,
        dashed: Boolean,
        fill: Color?,
        onClick: () -> Unit,
        content: @Composable BoxScope.(focused: Boolean) -> Unit,
    ) {
        val src = remember { MutableInteractionSource() }
        val focused by src.collectIsFocusedAsState()
        // A settled lift + luminous halo in the card's colour (no extra box drawn around it).
        val s by animateFloatAsState(if (focused) 1.08f else 1f, spring(dampingRatio = .8f, stiffness = 380f), label = "focus")
        val edge = when {
            focused -> color
            selected -> color.copy(alpha = .8f)
            else -> color.copy(alpha = if (dashed) .55f else .35f)
        }
        val insetPx = with(LocalDensity.current) { 7.u.toPx() }
        val ringPx = with(LocalDensity.current) { 2.u.toPx() }
        Box(
            modifier
                .graphicsLayer { scaleX = s; scaleY = s }
                .focusGlow(focused, color, shape, 34.u, alpha = .75f)
                .clip(shape)
                .background(PANEL)
                .background(if (focused) color.copy(alpha = .1f) else if (selected) color.copy(alpha = .08f) else Color.Transparent)
                .border(if (focused) 4.u else 2.u, edge, shape)
                // A thin white inner ring on focus: the cue that holds against any sky.
                .drawWithContent {
                    drawContent()
                    if (focused) {
                        val inset = insetPx
                        val r = (shape.topStart.toPx(size, this) - inset).coerceAtLeast(0f)
                        drawRoundRect(
                            Color.White.copy(alpha = .3f),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - 2 * inset, size.height - 2 * inset),
                            cornerRadius = CornerRadius(r),
                            style = Stroke(ringPx),
                        )
                    }
                }
                .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
                .clickable(interactionSource = src, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { content(focused) }
    }

    @Composable
    override fun Pill(
        text: String,
        color: Color,
        modifier: Modifier,
        fr: FocusRequester?,
        strong: Boolean,
        onClick: () -> Unit,
    ) {
        val src = remember { MutableInteractionSource() }
        val focused by src.collectIsFocusedAsState()
        val s by animateFloatAsState(if (focused) 1.07f else 1f, spring(dampingRatio = .8f, stiffness = 380f), label = "pill")
        val shape = RoundedCornerShape(Themes.current.buttonRadius.u)
        val fill = when {
            strong && focused -> color
            strong -> color.copy(alpha = .18f)
            focused -> color.copy(alpha = .16f)
            else -> PANEL.copy(alpha = .7f)
        }
        val textColor = when {
            strong && focused -> Themes.current.onAccent
            strong || focused -> INK
            else -> QUIET
        }
        Box(
            modifier
                .graphicsLayer { scaleX = s; scaleY = s }
                .focusGlow(focused, color, shape, 24.u, alpha = .65f)
                .clip(shape)
                .background(fill)
                .border(2.u, if (focused) color else color.copy(alpha = if (strong) .7f else .4f), shape)
                .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
                .clickable(interactionSource = src, indication = null, onClick = onClick)
                .heightIn(min = 76.u)
                .padding(horizontal = 64.u, vertical = 18.u),
            contentAlignment = Alignment.Center,
        ) { BasicText(text, style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 32.us, color = textColor)) }
    }

    @Composable
    override fun Avatar(p: Person, size: Dp, lit: Float) {
        val sky = LocalSky.current
        val color = Color(p.neon)
        val glyph = Themes.current.icons.avatar(p.avatar)
        val baked = rememberBaked(glyph, size * .56f, color, sky.look.daylit, onSpot = false)
        Box(
            Modifier.size(size).clip(CircleShape).background(PANEL).border(5.u, color.copy(alpha = .5f + .5f * lit), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(size * .56f).neon(baked) { .6f + .4f * lit })
        }
    }

    override fun DrawScope.drawTileBehind(
        lift: Float,
        corner: Dp,
        center: Offset,
        look: SceneLook,
        state: TileChromeState,
    ) {
        val cr = corner.toPx()
        val dir = if (center.isSpecified) {
            val v = center - look.lightPx
            v / v.getDistance().coerceAtLeast(1f)
        } else {
            Offset(0f, 1f)
        }
        val o = dir * (8.dp.toPx() + 14.dp.toPx() * lift)
        state.shadowPaint.color = Color.Black.copy(alpha = 0.22f + 0.18f * look.daylight).toArgb()
        val sr = 14.dp.toPx() + 10.dp.toPx() * lift
        if (sr != state.lastShadowRadius) {
            state.lastShadowRadius = sr
            state.shadowPaint.maskFilter = BlurMaskFilter(sr, BlurMaskFilter.Blur.NORMAL)
        }
        drawIntoCanvas {
            it.nativeCanvas.drawRoundRect(o.x, o.y, size.width + o.x, size.height + o.y, cr, cr, state.shadowPaint)
        }
        if (lift > 0.01f) {
            state.glowPaint.color = look.palette.light.copy(alpha = (0.72f * lift).coerceIn(0f, 1f)).toArgb()
            val gr = 32.dp.toPx()
            if (gr != state.lastGlowRadius) {
                state.lastGlowRadius = gr
                state.glowPaint.maskFilter = BlurMaskFilter(gr, BlurMaskFilter.Blur.NORMAL)
            }
            drawIntoCanvas {
                it.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, cr, cr, state.glowPaint)
            }
        }
    }

    @Composable
    override fun tileBorder(lift: Float, shape: RoundedCornerShape, lightColor: Color): Modifier =
        if (lift > 0.01f) {
            Modifier.border(3.dp * lift, lightColor.copy(alpha = lift.coerceIn(0f, 1f)), shape)
        } else {
            Modifier
        }

    @Composable
    override fun FolderSign(f: Folder, fr: FocusRequester?, k: Float, onClick: () -> Unit) {
        // A folder as a neon sign; its name lights when you land on it.
        val sky = LocalSky.current
        val color = Color(f.neon)
        val baked = rememberBaked(Themes.current.icons.folder(f), 180.u, color, sky.look.daylit)
        val src = remember { MutableInteractionSource() }
        val focused by src.collectIsFocusedAsState()
        val s by animateFloatAsState(if (focused) 1.15f else 1f, spring(dampingRatio = .55f, stiffness = 380f), label = "sign")
        val lit by animateFloatAsState(if (focused) 1f else .85f, tween(250), label = "lit")
        Column(Modifier.width(240.u), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(240.u).graphicsLayer { scaleX = s; scaleY = s }
                    .clip(RoundedCornerShape(40.u)).background(PANEL)
                    .border(4.u, color.copy(alpha = .3f + .7f * lit), RoundedCornerShape(40.u))
                    .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
                    .clickable(interactionSource = src, indication = null, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(180.u).neon(baked) { lit }) }
            Spacer(Modifier.height(24.u))
            NeonText(f.label, color, 44.us, Modifier.wrapContentWidth(unbounded = true), daylit = sky.look.daylit, alpha = .55f + .45f * lit)
        }
    }

    @Composable
    override fun MinutesLeftBadge(minutesLeft: Long) {
        Words(
            "$minutesLeft min left",
            26,
            Themes.current.badge,
            Modifier.clip(RoundedCornerShape(999.u)).background(Color(0xFFFFD166).copy(alpha = .16f))
                .padding(horizontal = 20.u, vertical = 6.u),
            bold = true,
        )
    }

    // The person's own colour first, then two that can never repeat it or each other.
    override fun screenTimeRankColors(person: Person): List<Color> =
        (listOf(person.neon) + listOf(0xFF8B7BFF, 0xFFFFD23D, 0xFFFF8AD6).filter { it != person.neon }.take(2)).map { Color(it) }

    @Composable
    override fun screenTimePanelBorder(): Pair<Dp, Color> = 2.u to INK.copy(alpha = .12f)

    override val topIconIdleAlpha: Float = .65f

    @Composable
    override fun topIconFocusChrome(focused: Boolean): Modifier = Modifier

    override val pinRowDimAlpha: Float = 0.42f

    @Composable
    override fun pinActiveRowModifier(active: Boolean): Modifier = Modifier

    override fun DrawScope.drawPinDot(fillFraction: Float, color: Color) {
        val r = size.minDimension / 2
        if (fillFraction > 0f) {
            drawCircle(color.copy(alpha = 0.25f * fillFraction), radius = r * 2.2f)
            drawCircle(color.copy(alpha = 0.45f * fillFraction), radius = r * 1.4f)
            drawCircle(lerp(color, Color.White, .4f).copy(alpha = fillFraction), radius = r)
        }
        drawCircle(color.copy(alpha = 0.6f * (1f - fillFraction)), radius = r - 1.5.dp.toPx(), style = Stroke(3.dp.toPx()))
    }

    override val showMiddayRays: Boolean = true
    override val showFireflies: Boolean = false
    override val showPlane: Boolean = true

    override fun createHorizonWorld(): HorizonWorld {
        val city = genCity()
        return object : HorizonWorld {
            override fun flipRandomWindow() {
                city.wins[Random.nextInt(city.wins.size)].let { it.lit = !it.lit }
            }

            override fun DrawScope.drawHorizon(look: SkyLook, introProgress: Float) {
                drawPath(city.far, look.far)
                drawPath(city.mid, lerp(look.far, look.near, .45f))
                // Blocks at a corner: the front catches the sky's light, the side stays in shade.
                drawPath(city.near, lerp(look.near, look.far, .2f))
                drawPath(city.shade, look.near)
                drawPath(city.rim, cityRim(look), style = RIM)
                city.wins.forEachIndexed { i, w ->
                    if (!w.lit) return@forEachIndexed
                    // Lights out: each window has its own bedtime, so they go dark one by one in no order.
                    val bedtime = ((i * 2654435761L) % 1000L) / 1000f
                    val out = ((look.lightsOut - bedtime) / .03f).coerceIn(0f, 1f)
                    val a = ((introProgress - w.delay) / .3f).coerceIn(0f, 1f) * look.windows * (1f - out)
                    if (a > 0f) drawRect(lerp(w.color, Color(0xFFDDF2FF), look.winTint).copy(alpha = a), w.r.topLeft, w.r.size)
                }
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, look.ground), startY = DH - 200f, endY = DH),
                    Offset(0f, DH - 200f),
                    Size(DW, 200f),
                )
            }

            override fun DrawScope.drawHorizonLights(look: SkyLook, tickMs: Long) {
                val p = (tickMs % 2200L) / 2200f
                val a = if (tickMs == 0L) .6f else if (p in .62f..0.8f) 1f else .2f
                city.beacons.forEach {
                    drawCircle(Color(0xFFFF4040).copy(alpha = .25f * a), 8f, it)
                    drawCircle(Color(0xFFFF4040).copy(alpha = a), 4f, it)
                }
            }
        }
    }

    override fun DrawScope.drawMoonAndHighSun(look: SkyLook) {
        if (look.moon > 0f) drawMoon(look.moon)
        if (look.sol > 0f) drawSol(look.sol)
    }

    override fun DrawScope.drawLowSuns(look: SkyLook) {
        if (look.dawnSun > 0f) drawStripedSun(DW * .30f, .8f, look.dawnSun, Color(0xFFFFF3C4), Color(0xFFFFA38A))
        if (look.duskSun > 0f) drawStripedSun(DW * .72f, 1f, look.duskSun, Color(0xFFFFE08A), Color(0xFFFF6A7A))
    }

    override fun DrawScope.drawCloud(x: Float, y: Float, w: Float, h: Float, color: Color) {
        // A cloud as four overlapping puffs with a flattish bottom.
        val puffs = floatArrayOf(.18f, .62f, .30f, .38f, .38f, .42f, .62f, .45f, .38f, .82f, .65f, .28f)
        var i = 0
        while (i < puffs.size) {
            val cx = x + w * puffs[i]
            val cy = y + h * puffs[i + 1]
            val rad = h * puffs[i + 2] * 2.4f
            drawCircle(
                Brush.radialGradient(0f to color, .6f to color.copy(alpha = color.alpha * .7f), 1f to Color.Transparent, center = Offset(cx, cy), radius = rad),
                rad,
                Offset(cx, cy),
            )
            i += 3
        }
    }

    override fun DrawScope.drawTimeUpScene(show: Float, scene: CalmScene, palette: TimeUpPalette, seconds: Float) {
        drawPenTimeUpScene(show, scene, palette, seconds)
    }
}

/* ---------------------------------------------------------------- city skyline & sky helpers */

private val RIM = androidx.compose.ui.graphics.drawscope.Stroke(2.5f)

/** Light along the blocks' sunny edges: warm by day and at dusk, a soft neon violet at night. */
private fun cityRim(look: SkyLook) =
    lerp(lerp(look.far, Color(0xFFFFE2C2), .55f), Color(0xFF9C84FF), look.night).copy(alpha = .55f - .15f * look.night)

internal class CityWin(val r: Rect, val color: Color, var lit: Boolean, val delay: Float)

/**
 * The home skyline in three depths: a hazy far band, a few slender mid towers rising out of it, and the near
 * blocks. Near blocks are seen at a corner: [near] is the whole block, [shade] its side face away from the sun,
 * and [rim] the light catching its sunny edge and roofline.
 */
internal class CitySkyline(
    val far: Path,
    val near: Path,
    val wins: List<CityWin>,
    val beacons: List<Offset>,
    val mid: Path = Path(),
    val shade: Path = Path(),
    val rim: Path = Path(),
)

/** The seeded home skyline; the night calm scene paints the same rooftops and windows. */
internal fun genCity(): CitySkyline {
    val rnd = Random(11)
    fun r() = rnd.nextFloat()
    val wl = DH
    // Far band: wide, even blocks behind the roofs; never taller than 200 near the screen edges.
    val far = Path()
    var x = -20f
    while (x < 1940f) {
        val w = 90 + r() * 90
        val e = abs(x + w / 2 - 960) / 960
        var h = (190 + r() * 70 + 40 * e).coerceAtMost(270f)
        if (x < 120 || x + w > 1800) h = h.coerceAtMost(200f)
        far.addRect(Rect(x, wl - h, x + w, wl))
        x += w - 6
    }
    // Mid towers: a handful of slim towers, each with its own crown, between the far band and the near roofs.
    val mid = Path()
    data class Tower(val cx: Float, val h: Float, val w: Float, val crown: Int)
    listOf(Tower(250f, 330f, 70f, 1), Tower(690f, 380f, 84f, 0), Tower(1010f, 290f, 96f, 3), Tower(1290f, 360f, 64f, 2), Tower(1660f, 320f, 90f, 1))
        .forEach { (cx, h, w, crown) ->
            val top = wl - h
            mid.addRect(Rect(cx - w / 2, top, cx + w / 2, wl))
            when (crown) {
                0 -> { // stepped crown and a spire
                    mid.addRect(Rect(cx - w * .32f, top - 22, cx + w * .32f, top + 1))
                    mid.addRect(Rect(cx - w * .14f, top - 40, cx + w * .14f, top - 21))
                    mid.addRect(Rect(cx - 2, top - 66, cx + 2, top - 39))
                }
                1 -> { // flat roof, a plant room and a mast
                    mid.addRect(Rect(cx - w * .3f, top - 14, cx + w * .1f, top + 1))
                    mid.addRect(Rect(cx + w * .22f, top - 46, cx + w * .22f + 3, top + 1))
                }
                2 -> { // a sloped glass top
                    mid.moveTo(cx - w / 2, top + 1); mid.lineTo(cx - w / 2, top - 34); mid.lineTo(cx + w / 2, top - 4); mid.lineTo(cx + w / 2, top + 1); mid.close()
                }
                else -> { // two broad setbacks
                    mid.addRect(Rect(cx - w * .38f, top - 18, cx + w * .38f, top + 1))
                    mid.addRect(Rect(cx - w * .2f, top - 32, cx + w * .2f, top - 17))
                }
            }
        }
    val near = Path()
    val shade = Path()
    val rim = Path()
    near.addRect(Rect(-20f, wl - 120f, 1940f, wl)) // street level: no sky shows through at the bottom
    val wins = mutableListOf<CityWin>()
    val beacons = mutableListOf<Offset>()
    val suns = floatArrayOf(DW * .30f, DW * .72f) // keep antennas off the rising and setting sun
    /** One block seen at its corner: a lit front, a side in shade, light along its sunny edge and roof. */
    fun block(x0: Float, top: Float, x1: Float, side: Float, from: Float = wl - 120) {
        near.addRect(Rect(x0, top, x1, wl))
        shade.addRect(Rect(x1 - side, top + 3, x1, wl))
        rim.moveTo(x0 + 1.5f, from); rim.lineTo(x0 + 1.5f, top + 1.5f); rim.lineTo(x1 - side, top + 1.5f)
    }
    x = -10f
    var idx = 0
    while (x < 1940f) {
        // Fewer, broader blocks than a row of boxes: widths from a narrow walk-up to a wide slab.
        var w = 84 + r().pow(1.3f) * 150
        if (x + w > 1880f) w = 1950f - x // last building runs off the edge
        val e = abs(x + w / 2 - 960) / 960
        var h = 140 + r() * (70 + 100 * e)
        if (idx % 6 == 3) h += 100 // a landmark tower now and then
        val top = wl - h
        val side = (w * .24f).coerceIn(14f, 40f)
        val k = r()
        block(x, top, x + w, side)
        val ax = x + (w - side) * .6f
        if (h > 300 && w > 100) { // landmark: two setbacks and a crown
            block(x + w * .14f, top - 34, x + w * .86f, side * .8f, top)
            block(x + w * .28f, top - 60, x + w * .72f, side * .6f, top - 34)
            near.addRect(Rect(x + w * .5f - 3, top - 100, x + w * .5f + 1, top - 59))
            if (ax in 200f..1700f && suns.none { abs(it - ax) < 140 }) beacons += Offset(x + w * .5f - 1, top - 102)
        } else if (k < .15f && w > 90) { // water tower, centred, on legs with a crossbar
            val tw = 34f
            val tx = x + (w - side) * .5f - tw / 2
            near.addRect(Rect(tx, top - 38, tx + tw, top - 12))
            near.moveTo(tx - 3, top - 38); near.lineTo(tx + tw / 2, top - 52); near.lineTo(tx + tw + 3, top - 38); near.close()
            shade.addRect(Rect(tx + tw * .62f, top - 37, tx + tw, top - 12))
            near.addRect(Rect(tx + 3, top - 12, tx + 7, top))
            near.addRect(Rect(tx + tw - 7, top - 12, tx + tw - 3, top))
            near.addRect(Rect(tx + 3, top - 7, tx + tw - 3, top - 5))
        } else if (k < .32f && ax in 200f..1700f && suns.none { abs(it - ax) < 140 }) { // antenna + beacon
            val ah = 40 + r() * 40
            near.addRect(Rect(ax - 3, top - 6, ax + 7, top))
            near.addRect(Rect(ax, top - ah, ax + 4, top))
            beacons += Offset(ax + 2f, top - ah - 2)
        } else if (k < .55f && w > 70) { // one setback
            block(x + w * .18f, top - 26, x + w * .82f, side * .7f, top)
        } else { // a parapet lip and a stair housing
            near.addRect(Rect(x - 3, top - 5, x + w + 1, top + 1))
            block(x + (w - side) * .62f, top - 16, x + (w - side) * .62f + 20, 7f, top)
        }
        // Windows on the lit front only: columns centred, stopping above the street shadow; whole floors light up.
        val face = w - side
        val cols = ((face - 16) / 16).toInt().coerceAtLeast(1)
        val gx = (face - (cols - 1) * 16 - 8) / 2
        val p = .18f + r() * .4f
        var wy = top + 16
        while (wy < wl - 90) {
            val floorLit = r() < .16f
            for (c in 0 until cols) {
                val wx = x + gx + c * 16
                if (floorLit && r() < .85f || !floorLit && r() < p) {
                    val col = if (r() < .8f) Color(0xFFFFC66E) else if (r() < .5f) Color(0xFF86DCFF) else Color(0xFFFF8AD6)
                    val delay = .7f + abs(wx - 960) / 960 * 1.1f + r() * .25f
                    wins += CityWin(Rect(wx, wy, wx + 8, wy + 11), col, r() < .7f, delay)
                }
            }
            wy += 20
        }
        // Blocks touch; now and then an alley wide enough to read as one, so a side face shows in full.
        x += if (r() < .25f) w + 30 else w - 2
        idx++
    }
    return CitySkyline(far, near, wins, beacons, mid, shade, rim)
}

private fun DrawScope.drawMoon(a: Float) {
    val c = Offset(285f, 175f)
    drawCircle(Brush.radialGradient(listOf(Color(0x40BE96FF).copy(alpha = .35f * a), Color.Transparent), c, 170f), 170f, c)
    drawCircle(Brush.radialGradient(listOf(Color(0x8CFFECC8).copy(alpha = .5f * a), Color.Transparent), c, 90f), 90f, c)
    val moon = Path().apply { addOval(Rect(c, 55f)) }
    val bite = Path().apply { addOval(Rect(Offset(c.x + 24f, c.y - 18f), 53f)) }
    val crescent = Path().apply { op(moon, bite, PathOperation.Difference) }
    drawPath(crescent, Color(0xFFFFF1D6).copy(alpha = a))
}

private fun DrawScope.drawSol(a: Float) {
    val c = Offset(300f, 170f)
    drawCircle(Brush.radialGradient(listOf(Color(0x73FFFAE1).copy(alpha = .45f * a), Color.Transparent), c, 300f), 300f, c)
    drawCircle(Brush.radialGradient(listOf(Color(0xE6FFF4BE).copy(alpha = .9f * a), Color.Transparent), c, 140f), 140f, c)
    drawCircle(Brush.radialGradient(0f to Color(0xFFFFFEF5), .55f to Color(0xFFFFFEF5), 1f to Color(0xFFFFF1B8), center = c, radius = 70f), 70f, c, alpha = a)
}

/** Retro striped half-sun sitting on the horizon, behind the city. */
private fun DrawScope.drawStripedSun(cx: Float, scale: Float, a: Float, top: Color, bottom: Color) {
    val r = 230f * scale
    val base = HORIZON - 40f // sits up out of the roofs so the stripes show
    val bands = floatArrayOf(0f, .5f, .56f, .66f, .72f, .8f, .86f, .93f, .96f, 1f)
    val clip = Path()
    var i = 0
    while (i + 1 < bands.size) { // solid parts are bands[0..1], [2..3], ...
        clip.addRect(Rect(cx - r, base - r + bands[i] * r, cx + r, base - r + bands[i + 1] * r))
        i += 2
    }
    val disc = Path().apply { addOval(Rect(Offset(cx, base), r)) }
    clipPath(disc) {
        clipPath(clip) {
            drawCircle(Brush.verticalGradient(listOf(top, bottom), startY = base - r, endY = base), r, Offset(cx, base), alpha = a)
        }
    }
}
