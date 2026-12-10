package app.screenporch.tv.ui.render

import android.graphics.BlurMaskFilter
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.PERSON_COLORS
import app.screenporch.tv.data.Person
import app.screenporch.tv.sky.DW
import app.screenporch.tv.sky.LocalSky
import app.screenporch.tv.sky.SceneLook
import app.screenporch.tv.sky.SkyLook
import app.screenporch.tv.sky.drawInkCloud
import app.screenporch.tv.sky.drawInkMoon
import app.screenporch.tv.sky.drawInkSun
import app.screenporch.tv.sky.drawLowPorchSun
import app.screenporch.tv.sky.drawPorchRail
import app.screenporch.tv.sky.drawTown
import app.screenporch.tv.sky.drawSkyGrain
import app.screenporch.tv.sky.genTown
import app.screenporch.tv.ui.INK
import app.screenporch.tv.ui.PANEL
import app.screenporch.tv.ui.PINK
import app.screenporch.tv.ui.SPOT_INK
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
import kotlin.random.Random

private const val INK_LINE = 3

/** Paper-and-ink renderer for the Porch style: cream/plum cards, ink outlines, flat shadows, town horizon. */
object PorchRenderer : ThemeRenderer {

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
        val s by animateFloatAsState(if (focused) 1.08f else 1f, spring(dampingRatio = .8f, stiffness = 380f), label = "paper")
        val edge = if (fill != null) SPOT_INK else Themes.current.edge
        Box(
            modifier
                .graphicsLayer { scaleX = s; scaleY = s }
                .focusGlow(focused, PINK, shape, 26.u, alpha = .60f, dropColor = Themes.current.shadow, dropOffset = if (focused) 10.u else Dp(0f))
                .clip(shape)
                .background(fill ?: PANEL)
                .border(if (focused) 5.u else INK_LINE.u, if (focused || selected) PINK else edge.copy(alpha = edge.alpha * if (dashed) .45f else 1f), shape)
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
        val s by animateFloatAsState(if (focused) 1.07f else 1f, spring(dampingRatio = .8f, stiffness = 380f), label = "button")
        val shape = RoundedCornerShape(Themes.current.buttonRadius.u)
        val filled = strong || focused
        Box(
            modifier
                .graphicsLayer { scaleX = s; scaleY = s }
                .focusGlow(focused, INK, shape, 20.u, alpha = .45f, dropColor = Themes.current.shadow, dropOffset = if (focused) 6.u else Dp(0f))
                .clip(shape)
                .background(if (filled) PINK else PANEL)
                .border(INK_LINE.u, if (filled) PINK else INK, shape)
                .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
                .clickable(interactionSource = src, indication = null, onClick = onClick)
                .heightIn(min = 88.u)
                .padding(horizontal = 44.u, vertical = 20.u),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text,
                style = TextStyle(
                    fontFamily = Themes.current.body,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 32.us,
                    color = if (filled) Themes.current.onAccent else INK,
                ),
            )
        }
    }

    @Composable
    override fun Avatar(p: Person, size: Dp, lit: Float) {
        val sky = LocalSky.current
        val color = Color(p.neon)
        val glyph = Themes.current.icons.avatar(p.avatar)
        // A pastel spot with the drawing in ink, outlined like the time's-up scene.
        val baked = rememberBaked(glyph, size * .56f, color, sky.look.daylit, onSpot = true)
        Box(
            Modifier.size(size).clip(CircleShape).background(color).border(3.u, Themes.current.edge, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Box(Modifier.size(size * .56f).neon(baked) { 1f }) }
    }

    override fun DrawScope.drawTileBehind(
        lift: Float,
        corner: Dp,
        center: Offset,
        look: SceneLook,
        state: TileChromeState,
    ) {
        // Paper and ink: flat shadow + warm terracotta glow on focus (no outer box).
        if (lift > 0.01f) {
            val cr = corner.toPx()
            drawRoundRect(
                Themes.current.shadow,
                topLeft = Offset(0f, 8.dp.toPx() * lift),
                size = size,
                cornerRadius = CornerRadius(cr),
            )
            state.glowPaint.color = PINK.copy(alpha = (0.65f * lift).coerceIn(0f, 1f)).toArgb()
            val gr = 26.dp.toPx()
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
            Modifier.border(3.dp * lift, PINK.copy(alpha = lift.coerceIn(0f, 1f)), shape)
        } else {
            Modifier
        }

    @Composable
    override fun FolderSign(f: Folder, fr: FocusRequester?, k: Float, onClick: () -> Unit) {
        // On the porch: the card is the pastel, the folder drawn and named in ink. One shape, told apart by drawing and name.
        val big = rememberBaked(Themes.current.icons.folder(f), (130 * k).u, INK, LocalSky.current.look.daylit, onSpot = true)
        FocusBox(
            INK,
            Modifier.width((280 * k).u).heightIn(min = (320 * k).u),
            fr = fr,
            selected = false,
            shape = RoundedCornerShape((36 * k).u),
            dashed = false,
            fill = Color(f.neon),
            onClick = onClick,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size((130 * k).u).neon(big) { 1f })
                Spacer(Modifier.height((34 * k).u))
                Words(f.label, (42 * k).toInt(), SPOT_INK, neonFace = true)
            }
        }
    }

    @Composable
    override fun MinutesLeftBadge(minutesLeft: Long) {
        Words(
            "$minutesLeft min left",
            26,
            INK,
            Modifier.clip(RoundedCornerShape(999.u)).background(PANEL).border(3.u, INK, RoundedCornerShape(999.u))
                .padding(horizontal = 20.u, vertical = 6.u),
            bold = true,
        )
    }

    override fun screenTimeRankColors(person: Person): List<Color> =
        listOf(Color(PERSON_COLORS[0]), Color(PERSON_COLORS[3]), Color(PERSON_COLORS[2]))

    @Composable
    override fun screenTimePanelBorder(): Pair<Dp, Color> = 3.u to INK

    override val topIconIdleAlpha: Float = 1f

    @Composable
    override fun topIconFocusChrome(focused: Boolean): Modifier =
        if (focused) Modifier.clip(CircleShape).background(PANEL).border(4.u, PINK, CircleShape) else Modifier

    override val pinRowDimAlpha: Float = .62f

    @Composable
    override fun pinActiveRowModifier(active: Boolean): Modifier =
        // On the porch the live row sits on a paper strip with a terracotta edge: clear from the couch,
        // and still only the row shows, never which number.
        if (active) {
            Modifier.clip(RoundedCornerShape(20.u)).background(PANEL).border(3.u, PINK, RoundedCornerShape(20.u))
        } else {
            Modifier
        }

    override fun DrawScope.drawPinDot(fillFraction: Float, color: Color) {
        // An ink dot, filled once a digit is in.
        val r = size.minDimension / 2
        drawCircle(INK, radius = r * .62f, style = Stroke(3.dp.toPx()))
        if (fillFraction > 0f) drawCircle(INK.copy(alpha = fillFraction), radius = r * .62f)
    }

    override val showMiddayRays: Boolean = false
    override val showFireflies: Boolean = true
    override val showPlane: Boolean = false

    override fun createHorizonWorld(): HorizonWorld {
        val town = genTown()
        val lampGlow = town.lamps.map { Brush.radialGradient(listOf(Color(0x66FFC27A), Color.Transparent), it, 14f) }
        return object : HorizonWorld {
            override fun flipRandomWindow() {
                town.flippable.let { if (it.isNotEmpty()) it[Random.nextInt(it.size)].let { w -> w.lit = !w.lit } }
            }

            override fun DrawScope.drawHorizon(look: SkyLook, introProgress: Float) {
                drawTown(town, look, introProgress)
                drawPorchRail(look)
            }

            override fun DrawScope.drawHorizonLights(look: SkyLook, tickMs: Long) {
                // Porch lamps: steady, warmer as it gets dark.
                val lit = (.25f + .75f * look.night).coerceAtMost(1f) * (1f - look.lightsOut * .5f)
                town.lamps.forEachIndexed { i, it ->
                    drawCircle(lampGlow[i], 14f, it, alpha = lit)
                    drawCircle(Color(0xFFFFE2B0).copy(alpha = lit), 2f, it)
                }
            }
        }
    }

    override fun DrawScope.drawMoonAndHighSun(look: SkyLook) {
        if (look.moon > 0f) drawInkMoon(Offset(285f, 175f), look.moon)
        if (look.sol > 0f) drawInkSun(Offset(300f, 170f), look.sol, look.sun)
    }

    override fun DrawScope.drawLowSuns(look: SkyLook) {
        // Drawn last in the sky layer, so the brush grain lies over the sky, sun and moon alike.
        drawSkyGrain()
        if (look.dawnSun > 0f) drawLowPorchSun(DW * .5f, look.dawnSun, look.sun)
        if (look.duskSun > 0f) drawLowPorchSun(DW * .72f, look.duskSun, look.sun)
    }

    override fun DrawScope.drawCloud(x: Float, y: Float, w: Float, h: Float, color: Color) {
        // Lots of air: just two long, thin streaks low in the sky, catching the light.
        when {
            w < 500f -> Unit
            x < 600f -> drawInkCloud(240f, 650f, 440f, color)
            else -> drawInkCloud(1230f, 690f, 480f, color)
        }
    }

    override fun DrawScope.drawTimeUpScene(show: Float, scene: CalmScene, palette: TimeUpPalette, seconds: Float) {
        drawPenTimeUpScene(show, scene, palette, seconds)
    }
}
