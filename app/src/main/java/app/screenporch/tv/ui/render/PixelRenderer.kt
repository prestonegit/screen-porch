package app.screenporch.tv.ui.render

import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.PERSON_COLORS
import app.screenporch.tv.data.Person
import app.screenporch.tv.sky.DW
import app.screenporch.tv.sky.LocalSky
import app.screenporch.tv.sky.SceneLook
import app.screenporch.tv.sky.SkyLook
import app.screenporch.tv.sky.drawPixelCloud
import app.screenporch.tv.sky.drawPixelMoon
import app.screenporch.tv.sky.drawPixelSun
import app.screenporch.tv.sky.drawPixelWorld
import app.screenporch.tv.sky.genPixelWorld
import app.screenporch.tv.ui.INK
import app.screenporch.tv.ui.PANEL
import app.screenporch.tv.ui.PINK
import app.screenporch.tv.ui.Themes
import app.screenporch.tv.ui.CalmScene
import app.screenporch.tv.ui.TimeUpPalette
import app.screenporch.tv.ui.Words
import app.screenporch.tv.ui.focusGlow
import app.screenporch.tv.ui.label
import app.screenporch.tv.ui.neon
import app.screenporch.tv.ui.rememberBaked
import app.screenporch.tv.ui.u
import app.screenporch.tv.ui.us
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/** Retro 8-bit renderer for the PIXEL_8BIT style: square RPG panels, hard pixel shadows, blocky horizon. */
object PixelRenderer : ThemeRenderer {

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
        val s by animateFloatAsState(if (focused) 1.08f else 1f, spring(dampingRatio = .75f, stiffness = 380f), label = "pixelBox")
        val edge = when {
            focused -> PINK
            selected -> color
            dashed -> INK.copy(alpha = .55f)
            else -> INK.copy(alpha = .85f)
        }
        Box(
            modifier
                .graphicsLayer { scaleX = s; scaleY = s }
                .focusGlow(focused, PINK, RoundedCornerShape(0.u), 30.u, alpha = .80f, dropColor = Themes.current.shadow, dropOffset = if (focused) 10.u else 6.u, dropX = true)
                .background(PANEL)
                .background(if (focused) color.copy(alpha = .16f) else if (selected) color.copy(alpha = .1f) else Color.Transparent)
                .border(if (focused) 5.u else 4.u, edge)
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
        val s by animateFloatAsState(if (focused) 1.07f else 1f, spring(dampingRatio = .75f, stiffness = 380f), label = "pixelBtn")
        val filled = strong || focused
        val bg = when {
            focused -> PINK
            strong -> color
            else -> PANEL
        }
        val fg = if (filled) Themes.current.onAccent else INK
        Box(
            modifier
                .graphicsLayer { scaleX = s; scaleY = s }
                .focusGlow(focused, PINK, RoundedCornerShape(0.u), 24.u, alpha = .75f, dropColor = Themes.current.shadow, dropOffset = if (focused) 8.u else 5.u, dropX = true)
                .background(bg)
                .border(4.u, if (focused) INK else if (strong) PINK else INK.copy(alpha = .8f))
                .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
                .clickable(interactionSource = src, indication = null, onClick = onClick)
                .heightIn(min = 84.u)
                .padding(horizontal = 44.u, vertical = 18.u),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                label(text),
                style = TextStyle(
                    fontFamily = Themes.current.body,
                    fontWeight = FontWeight.Medium,
                    fontSize = 30.us,
                    color = fg,
                    letterSpacing = 1.5.sp,
                ),
            )
        }
    }

    @Composable
    override fun Avatar(p: Person, size: Dp, lit: Float) {
        val sky = LocalSky.current
        val color = Color(p.neon)
        val glyph = Themes.current.icons.avatar(p.avatar)
        val baked = rememberBaked(glyph, size * .56f, color, sky.look.daylit, onSpot = false)
        Box(
            Modifier.size(size).background(PANEL).border(4.u, color),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(size * .56f).neon(baked) { 1f })
        }
    }

    override fun DrawScope.drawTileBehind(
        lift: Float,
        corner: Dp,
        center: Offset,
        look: SceneLook,
        state: TileChromeState,
    ) {
        // Hard pixel drop shadow + bright gold outer glow (no outer box).
        val drop = 6.dp.toPx() + 4.dp.toPx() * lift
        drawRect(Themes.current.shadow, topLeft = Offset(drop, drop), size = size)
        if (lift > 0.01f) {
            state.glowPaint.color = PINK.copy(alpha = (0.78f * lift).coerceIn(0f, 1f)).toArgb()
            val gr = 32.dp.toPx()
            if (gr != state.lastGlowRadius) {
                state.lastGlowRadius = gr
                state.glowPaint.maskFilter = BlurMaskFilter(gr, BlurMaskFilter.Blur.NORMAL)
            }
            drawIntoCanvas {
                it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, state.glowPaint)
            }
        }
    }

    @Composable
    override fun tileBorder(lift: Float, shape: RoundedCornerShape, lightColor: Color): Modifier =
        Modifier.border(3.dp, if (lift > 0.01f) PINK else INK.copy(alpha = .7f), shape)

    @Composable
    override fun FolderSign(f: Folder, fr: FocusRequester?, k: Float, onClick: () -> Unit) {
        // Retro 8-bit folder: a sharp RPG menu card with a coloured pixel icon and crisp label.
        val color = Color(f.neon)
        val big = rememberBaked(Themes.current.icons.folder(f), (130 * k).u, color, LocalSky.current.look.daylit)
        FocusBox(
            color,
            Modifier.width((280 * k).u).heightIn(min = (320 * k).u),
            fr = fr,
            selected = false,
            shape = RoundedCornerShape(0.u),
            dashed = false,
            fill = null,
            onClick = onClick,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size((130 * k).u).neon(big) { 1f })
                Spacer(Modifier.height((30 * k).u))
                Words(label(f.label), (32 * k).toInt(), color, neonFace = true)
            }
        }
    }

    @Composable
    override fun MinutesLeftBadge(minutesLeft: Long) {
        Words(
            label("$minutesLeft min left"),
            26,
            Themes.current.badge,
            Modifier.background(PANEL).border(3.u, PINK).padding(horizontal = 20.u, vertical = 6.u),
            bold = true,
        )
    }

    // The person's own colour first, then two that can never repeat it or each other.
    override fun screenTimeRankColors(person: Person): List<Color> =
        (listOf(person.neon) + listOf(0xFFFF77A8, 0xFFFFEC27, 0xFF00E436).filter { it != person.neon }.take(2)).map { Color(it) }

    @Composable
    override fun screenTimePanelBorder(): Pair<Dp, Color> = 4.u to INK.copy(alpha = .85f)

    override val topIconIdleAlpha: Float = 1f

    @Composable
    override fun topIconFocusChrome(focused: Boolean): Modifier =
        if (focused) Modifier.background(PANEL).border(4.u, PINK) else Modifier

    override val pinRowDimAlpha: Float = .55f

    @Composable
    override fun pinActiveRowModifier(active: Boolean): Modifier =
        if (active) Modifier.background(PANEL).border(4.u, PINK) else Modifier

    override fun DrawScope.drawPinDot(fillFraction: Float, color: Color) {
        // Square pixel block, hollow until filled.
        val side = size.minDimension * .72f
        val pad = (size.minDimension - side) / 2f
        val boxSize = Size(side, side)
        val tl = Offset(pad, pad)
        if (fillFraction > 0f) drawRect(color.copy(alpha = fillFraction), topLeft = tl, size = boxSize)
        drawRect(if (fillFraction > 0f) PINK else INK.copy(alpha = .75f), topLeft = tl, size = boxSize, style = Stroke(3.dp.toPx()))
    }

    override val showMiddayRays: Boolean = false
    override val showFireflies: Boolean = false
    override val showPlane: Boolean = true

    override fun createHorizonWorld(ctx: android.content.Context): HorizonWorld {
        val pixelWorld = genPixelWorld()
        return object : HorizonWorld {
            override fun flipRandomWindow() {
                pixelWorld.windows[Random.nextInt(pixelWorld.windows.size)].let { it.lit = !it.lit }
            }

            override fun DrawScope.drawHorizon(look: SkyLook, introProgress: Float) {
                drawPixelWorld(pixelWorld, look, introProgress)
            }

            override fun DrawScope.drawHorizonLights(look: SkyLook, tickMs: Long) {
                // Flickering 8-bit village torches as dusk falls.
                val lit = (.2f + .8f * look.night).coerceAtMost(1f) * (1f - look.lightsOut * .5f)
                val flicker = ((tickMs / 240L) % 2L == 0L)
                pixelWorld.torches.forEachIndexed { i, pos ->
                    val flame = if (flicker xor (i % 2 == 0)) Color(0xFFFFEC27) else Color(0xFFFFA300)
                    drawRect(flame.copy(alpha = lit), Offset(pos.x - 4f, pos.y - 8f), Size(8f, 8f))
                }
            }
        }
    }

    override fun DrawScope.drawMoonAndHighSun(look: SkyLook) {
        if (look.moon > 0f) drawPixelMoon(Offset(285f, 175f), look.moon)
        if (look.sol > 0f) drawPixelSun(Offset(300f, 170f), look.sol, look.sun)
    }

    override fun DrawScope.drawLowSuns(look: SkyLook) {
        if (look.dawnSun > 0f) drawPixelSun(Offset(DW * .30f, 830f), look.dawnSun, look.sun)
        if (look.duskSun > 0f) drawPixelSun(Offset(DW * .72f, 830f), look.duskSun, look.sun)
    }

    override fun DrawScope.drawCloud(x: Float, y: Float, w: Float, h: Float, color: Color) {
        drawPixelCloud(x, y - h * .25f, w * .65f, h, color)
    }

    override fun DrawScope.drawTimeUpScene(show: Float, scene: CalmScene, palette: TimeUpPalette, seconds: Float) {
        drawPixelTimeUpScene(show, scene, palette)
    }
}

/* ---------------------------------------------------------------- crisp 8-bit time's-up scene */

private const val SCENE_PX = 12f
private fun snapPx(v: Float): Float = floor(v / SCENE_PX) * SCENE_PX

/**
 * Crisp 8-bit pixel-art version of the time's-up scene (1920×1080 design space, snapped to 12-px grid):
 * stepped pixel wipe, then blocky day (hills, sun, pine tree, kite, cloud, birds), sunset beach
 * (banded sky, sea, setting sun, shimmer bars, waves, stepped sand, shell, birds), or night
 * (crescent moon, pixel stars, easel + pixel painting, wooden palette + dabs + brush).
 */
private fun DrawScope.drawPixelTimeUpScene(show: Float, scene: CalmScene, palette: TimeUpPalette) {
    val night = scene == CalmScene.NIGHT
    val paper = if (night) palette.paperNight else palette.paperDay
    val ink = if (night) palette.inkNight else palette.inkDay
    val erase = (show / .16f).coerceIn(0f, 1f)
    val reveal = FastOutSlowInEasing.transform(((show - .18f) / .76f).coerceIn(0f, 1f))

    // Stepped pixel-curtain wipe from left to right.
    val wipeX = snapPx(size.width * erase + SCENE_PX).coerceAtMost(size.width)
    if (wipeX > 0f) {
        if (scene == CalmScene.SUNSET) {
            // Chunky horizontal PICO-8 sunset sky bands snapped to the pixel grid.
            val bands = palette.paperSunset
            val bandStep = (size.height / 1080f) * SCENE_PX
            val horizonY = size.height * (624f / 1080f)
            bands.forEachIndexed { i, (stop, color) ->
                val rawTop = if (i == 0) 0f else stop * horizonY
                val rawBottom = if (i == bands.lastIndex) size.height else bands[i + 1].first * horizonY
                val top = floor(rawTop / bandStep) * bandStep
                val bottom = if (i == bands.lastIndex) size.height else floor(rawBottom / bandStep) * bandStep
                if (bottom > top) {
                    drawRect(color, Offset(0f, top), Size(wipeX, bottom - top))
                }
            }
        } else {
            drawRect(paper, Offset.Zero, Size(wipeX, size.height))
        }
    }
    if (erase < 1f) return

    scale(size.width / 1920f, size.height / 1080f, pivot = Offset.Zero) {
        fun pxRect(x: Float, y: Float, w: Float, h: Float, color: Color) {
            drawRect(color, Offset(snapPx(x), snapPx(y)), Size(snapPx(w).coerceAtLeast(SCENE_PX), snapPx(h).coerceAtLeast(SCENE_PX)))
        }

        fun pxBorder(x: Float, y: Float, w: Float, h: Float, color: Color) {
            val sx = snapPx(x); val sy = snapPx(y)
            val sw = snapPx(w); val sh = snapPx(h)
            drawRect(color, Offset(sx, sy), Size(sw, SCENE_PX))
            drawRect(color, Offset(sx, sy + sh - SCENE_PX), Size(sw, SCENE_PX))
            drawRect(color, Offset(sx, sy), Size(SCENE_PX, sh))
            drawRect(color, Offset(sx + sw - SCENE_PX, sy), Size(SCENE_PX, sh))
        }

        fun pxBird(b: Offset) {
            drawRect(ink, b, Size(SCENE_PX, SCENE_PX))
            drawRect(ink, Offset(b.x + SCENE_PX, b.y + SCENE_PX), Size(SCENE_PX, SCENE_PX))
            drawRect(ink, Offset(b.x + 2 * SCENE_PX, b.y), Size(SCENE_PX, SCENE_PX))
            drawRect(ink, Offset(b.x + 3 * SCENE_PX, b.y + SCENE_PX), Size(SCENE_PX, SCENE_PX))
            drawRect(ink, Offset(b.x + 4 * SCENE_PX, b.y), Size(SCENE_PX, SCENE_PX))
        }

        when (scene) {
        CalmScene.DAY -> {
            // Day: stepped pixel hills
            if (reveal > 0.05f) {
                var hx = 0f
                val step = SCENE_PX * 4f
                while (hx < 1920f) {
                    val farY = snapPx(744f + 36f * sin(hx / 260f))
                    drawRect(palette.hillFar, Offset(hx, farY), Size(step, 1080f - farY))
                    drawRect(ink, Offset(hx, farY), Size(step, SCENE_PX))
                    val nearY = snapPx(840f + 28f * sin(hx / 220f + 1.4f))
                    drawRect(palette.hillNear, Offset(hx, nearY), Size(step, 1080f - nearY))
                    drawRect(ink, Offset(hx, nearY), Size(step, SCENE_PX))
                    hx += step
                }
            }
            // Pixel sun + rays
            if (reveal > 0.25f) {
                drawPixelSun(Offset(1584f, 300f), 1f, palette.sun)
                val rays = listOf(
                    Offset(1572f, 168f) to Size(24f, 36f),
                    Offset(1572f, 396f) to Size(24f, 36f),
                    Offset(1452f, 288f) to Size(36f, 24f),
                    Offset(1680f, 288f) to Size(36f, 24f),
                    Offset(1488f, 204f) to Size(24f, 24f),
                    Offset(1656f, 204f) to Size(24f, 24f),
                    Offset(1488f, 372f) to Size(24f, 24f),
                    Offset(1656f, 372f) to Size(24f, 24f),
                )
                rays.forEach { (pos, sz) -> drawRect(palette.sun, pos, sz) }
            }
            // Pixel cloud
            if (reveal > 0.35f) {
                drawPixelCloud(684f, 192f, 264f, 96f, palette.cloud)
            }
            // Pixel tree (stacked tiers + trunk)
            if (reveal > 0.45f) {
                pxRect(504f, 624f, 36f, 144f, ink)
                pxRect(408f, 528f, 228f, 96f, palette.tree)
                pxBorder(408f, 528f, 228f, 96f, ink)
                pxRect(444f, 444f, 156f, 96f, palette.tree)
                pxBorder(444f, 444f, 156f, 96f, ink)
                pxRect(480f, 372f, 84f, 84f, palette.tree)
                pxBorder(480f, 372f, 84f, 84f, ink)
            }
            // Pixel diamond kite + tail + stepped string
            if (reveal > 0.65f) {
                val kx = 1236f; val ky = 300f
                val rows = listOf(1, 3, 5, 7, 9, 7, 5, 3, 1)
                rows.forEachIndexed { r, cols ->
                    val w = cols * SCENE_PX
                    drawRect(palette.kite, Offset(kx - w / 2f, ky + r * SCENE_PX), Size(w, SCENE_PX))
                }
                // Cross spars
                drawRect(ink, Offset(kx - SCENE_PX / 2f, ky), Size(SCENE_PX, rows.size * SCENE_PX))
                drawRect(ink, Offset(kx - 4 * SCENE_PX, ky + 4 * SCENE_PX), Size(8 * SCENE_PX, SCENE_PX))
                // Stepped kite string
                for (i in 0 until 20) {
                    drawRect(ink, Offset(kx - i * SCENE_PX * .75f, ky + (rows.size + i) * SCENE_PX), Size(SCENE_PX, SCENE_PX))
                }
            }
            // Pixel birds
            if (reveal > 0.8f) {
                listOf(Offset(300f, 252f), Offset(384f, 216f)).forEach(::pxBird)
            }
        }
        CalmScene.SUNSET -> {
            val horizon = 624f
            // Sea + horizon line
            if (reveal > 0.05f) {
                drawRect(palette.sea, Offset(0f, horizon), Size(1920f, 1080f - horizon))
                drawRect(ink, Offset(0f, horizon), Size(1920f, SCENE_PX))
            }
            // Stepped pixel beach
            if (reveal > 0.15f) {
                var bx = 0f
                val step = SCENE_PX * 4f
                while (bx < 1920f) {
                    val sandY = snapPx(852f + 24f * sin(bx / 280f + 0.5f))
                    drawRect(palette.sand, Offset(bx, sandY), Size(step, 1080f - sandY))
                    drawRect(ink, Offset(bx, sandY), Size(step, SCENE_PX))
                    bx += step
                }
            }
            // Setting half-sun on the horizon (stepped semicircle with ink arc)
            if (reveal > 0.30f) {
                val cx = 1368f
                val halfWidths = listOf(4, 7, 9, 10, 11, 11, 12, 12, 12, 12)
                val rows = halfWidths.size
                halfWidths.forEachIndexed { r, hw ->
                    val y = horizon - (rows - r) * SCENE_PX
                    val x = cx - hw * SCENE_PX
                    val w = hw * 2f * SCENE_PX
                    drawRect(palette.sunsetSun, Offset(x, y), Size(w, SCENE_PX))
                    if (r == 0) {
                        drawRect(ink, Offset(x, y - SCENE_PX), Size(w, SCENE_PX))
                    } else {
                        val prevHw = halfWidths[r - 1]
                        if (hw > prevHw) {
                            val capW = (hw - prevHw) * SCENE_PX
                            drawRect(ink, Offset(x, y - SCENE_PX), Size(capW, SCENE_PX))
                            drawRect(ink, Offset(cx + prevHw * SCENE_PX, y - SCENE_PX), Size(capW, SCENE_PX))
                        }
                    }
                    drawRect(ink, Offset(x - SCENE_PX, y), Size(SCENE_PX, SCENE_PX))
                    drawRect(ink, Offset(x + w, y), Size(SCENE_PX, SCENE_PX))
                }
            }
            // Sun shimmer bars + stepped pixel wave lines on the water
            if (reveal > 0.50f) {
                pxRect(1308f, 660f, 120f, SCENE_PX, palette.foam)
                pxRect(1272f, 696f, 192f, SCENE_PX, palette.foam)
                pxRect(1224f, 732f, 288f, SCENE_PX, palette.foam)
                // Gentle pixel wave lines
                pxRect(120f, 708f, 216f, SCENE_PX, ink)
                pxRect(336f, 696f, 240f, SCENE_PX, ink)
                pxRect(576f, 708f, 216f, SCENE_PX, ink)
                pxRect(792f, 696f, 228f, SCENE_PX, ink)
                pxRect(480f, 780f, 264f, SCENE_PX, ink)
                pxRect(744f, 768f, 312f, SCENE_PX, ink)
                pxRect(1056f, 780f, 360f, SCENE_PX, ink)
                pxRect(1416f, 768f, 336f, SCENE_PX, ink)
                pxRect(168f, 804f, 336f, SCENE_PX, ink)
                pxRect(1140f, 804f, 384f, SCENE_PX, ink)
            }
            // Pixel scallop shell on the sand (9×6 pixel grid)
            if (reveal > 0.70f) {
                val sx = 336f; val sy = 888f
                val shellGrid = listOf(
                    "..XXXXX..",
                    ".XWWXWWX.",
                    "XWWWXWWWX",
                    "XWXWXWXWX",
                    ".XXWWWXX.",
                    "...XXX...",
                )
                shellGrid.forEachIndexed { r, row ->
                    row.forEachIndexed { c, ch ->
                        when (ch) {
                            'X' -> drawRect(ink, Offset(sx + c * SCENE_PX, sy + r * SCENE_PX), Size(SCENE_PX, SCENE_PX))
                            'W' -> drawRect(palette.shell, Offset(sx + c * SCENE_PX, sy + r * SCENE_PX), Size(SCENE_PX, SCENE_PX))
                        }
                    }
                }
            }
            // Pixel birds in the sunset sky
            if (reveal > 0.82f) {
                listOf(Offset(540f, 324f), Offset(696f, 276f)).forEach(::pxBird)
            }
        }
        CalmScene.NIGHT -> {
            // Night: pixel crescent moon + pixel plus stars
            if (reveal > 0.1f) {
                drawPixelMoon(Offset(324f, 264f), 1f)
                val stars = listOf(Offset(552f, 180f), Offset(1488f, 156f), Offset(1692f, 324f))
                stars.forEach { st ->
                    drawRect(palette.moon, Offset(st.x, st.y - SCENE_PX), Size(SCENE_PX, SCENE_PX * 3f))
                    drawRect(palette.moon, Offset(st.x - SCENE_PX, st.y), Size(SCENE_PX * 3f, SCENE_PX))
                }
            }
            // Pixel easel
            if (reveal > 0.3f) {
                // Top mast & crossbar
                pxRect(948f, 408f, 24f, 48f, ink)
                pxRect(924f, 408f, 72f, 12f, ink)
                // Legs
                for (i in 0 until 18) {
                    drawRect(ink, Offset(828f - i * 3f, 720f + i * SCENE_PX), Size(SCENE_PX, SCENE_PX))
                    drawRect(ink, Offset(1080f + i * 3f, 720f + i * SCENE_PX), Size(SCENE_PX, SCENE_PX))
                }
                pxRect(948f, 720f, 24f, 204f, ink)
                // Canvas frame & shelf
                pxRect(780f, 456f, 360f, 264f, palette.easelCanvas)
                pxBorder(780f, 456f, 360f, 264f, ink)
                pxRect(756f, 708f, 408f, 24f, ink)
            }
            // Pixel painting inside the easel: hills, sun, pixel pine, bird
            if (reveal > 0.55f) {
                var px = 792f
                while (px < 1128f) {
                    val hy = snapPx(648f + 16f * sin((px - 792f) / 60f))
                    drawRect(palette.paintingHill, Offset(px, hy), Size(SCENE_PX * 2f, 708f - hy))
                    px += SCENE_PX * 2f
                }
                pxRect(1032f, 492f, 48f, 48f, palette.paintingSun)
                pxRect(876f, 624f, 48f, 60f, palette.paintingTree)
                pxRect(888f, 600f, 24f, 24f, palette.paintingTree)
                pxRect(840f, 552f, 12f, 12f, ink)
                pxRect(852f, 564f, 12f, 12f, ink)
                pxRect(864f, 552f, 12f, 12f, ink)
            }
            // Pixel painter's palette + 4 paint dabs + brush
            if (reveal > 0.75f) {
                pxRect(1248f, 804f, 240f, 144f, palette.woodPalette)
                pxBorder(1248f, 804f, 240f, 144f, ink)
                pxRect(1284f, 888f, 36f, 36f, paper) // thumb hole
                pxRect(1320f, 828f, 36f, 36f, palette.dab1)
                pxRect(1380f, 828f, 36f, 36f, palette.dab2)
                pxRect(1428f, 864f, 36f, 36f, palette.dab3)
                pxRect(1404f, 900f, 36f, 36f, palette.dab4)
                // Stepped brush handle + tip
                for (i in 0 until 20) {
                    drawRect(ink, Offset(1212f + i * SCENE_PX, 984f - i * SCENE_PX), Size(SCENE_PX * 1.5f, SCENE_PX))
                }
                pxRect(1452f, 744f, 48f, 36f, palette.dab1)
            }
        }
        }
    }
}
