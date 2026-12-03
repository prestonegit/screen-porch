package app.screenporch.tv.ui

import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.screenporch.tv.sky.LocalScene
import kotlin.math.PI
import kotlin.math.sin

/**
 * The one interactive surface. It casts a shadow *away from the lamp*, and when focused
 * it lifts toward the light and picks up its glow.
 */
@Composable
fun SceneTile(
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    corner: Dp = 18.dp,
    liftScale: Float = 0.08f,
    bob: Boolean = false,
    tileColor: Color? = null,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val look = LocalScene.current
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val lift by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "lift",
    )
    var center by remember { mutableStateOf(Offset.Unspecified) }
    val bobState = if (bob && !look.reducedMotion) {
        rememberInfiniteTransition(label = "bob").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
            label = "bobT",
        )
    } else null
    val shadowPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val glowPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    var lastShadowRadius = remember { -1f }
    var lastGlowRadius = remember { -1f }
    val tileShape = when (Themes.current.style) {
        ThemeStyle.PORCH, ThemeStyle.CITY -> RoundedCornerShape(corner)
        ThemeStyle.PIXEL_8BIT -> RoundedCornerShape(0.dp)
    }

    Box(
        modifier
            .size(width, height)
            .onGloballyPositioned { center = it.boundsInRoot().center }
            .graphicsLayer {
                val s = 1f + liftScale * lift
                scaleX = s
                scaleY = s
                if (bobState != null) {
                    translationY = -5.dp.toPx() * lift * sin(bobState.value * 2f * PI.toFloat())
                }
            }
            .drawBehind {
                val cr = corner.toPx()
                when (Themes.current.style) {
                    ThemeStyle.PORCH -> { // paper and ink: flat shadow + warm terracotta glow on focus (no outer box)
                        if (lift > 0.01f) {
                            drawRoundRect(Color(0x402A2240), topLeft = Offset(0f, 8.dp.toPx() * lift), size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(cr))
                            glowPaint.color = PINK.copy(alpha = (0.65f * lift).coerceIn(0f, 1f)).toArgb()
                            val gr = 26.dp.toPx()
                            if (gr != lastGlowRadius) {
                                lastGlowRadius = gr
                                glowPaint.maskFilter = BlurMaskFilter(gr, BlurMaskFilter.Blur.NORMAL)
                            }
                            drawIntoCanvas {
                                it.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, cr, cr, glowPaint)
                            }
                        }
                    }
                    ThemeStyle.PIXEL_8BIT -> { // hard pixel drop shadow + bright gold outer glow (no outer box)
                        val drop = 6.dp.toPx() + 4.dp.toPx() * lift
                        drawRect(Color(0xCC090E1C), topLeft = Offset(drop, drop), size = size)
                        if (lift > 0.01f) {
                            glowPaint.color = PINK.copy(alpha = (0.78f * lift).coerceIn(0f, 1f)).toArgb()
                            val gr = 32.dp.toPx()
                            if (gr != lastGlowRadius) {
                                lastGlowRadius = gr
                                glowPaint.maskFilter = BlurMaskFilter(gr, BlurMaskFilter.Blur.NORMAL)
                            }
                            drawIntoCanvas {
                                it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, glowPaint)
                            }
                        }
                    }
                    ThemeStyle.CITY -> {
                        val dir = if (center.isSpecified) {
                            val v = center - look.lightPx
                            v / v.getDistance().coerceAtLeast(1f)
                        } else {
                            Offset(0f, 1f)
                        }
                        val o = dir * (8.dp.toPx() + 14.dp.toPx() * lift)
                        shadowPaint.color = Color.Black.copy(alpha = 0.22f + 0.18f * look.daylight).toArgb()
                        val sr = 14.dp.toPx() + 10.dp.toPx() * lift
                        if (sr != lastShadowRadius) {
                            lastShadowRadius = sr
                            shadowPaint.maskFilter = BlurMaskFilter(sr, BlurMaskFilter.Blur.NORMAL)
                        }
                        drawIntoCanvas {
                            it.nativeCanvas.drawRoundRect(o.x, o.y, size.width + o.x, size.height + o.y, cr, cr, shadowPaint)
                        }
                        if (lift > 0.01f) {
                            glowPaint.color = look.palette.light.copy(alpha = (0.72f * lift).coerceIn(0f, 1f)).toArgb()
                            val gr = 32.dp.toPx()
                            if (gr != lastGlowRadius) {
                                lastGlowRadius = gr
                                glowPaint.maskFilter = BlurMaskFilter(gr, BlurMaskFilter.Blur.NORMAL)
                            }
                            drawIntoCanvas {
                                it.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, cr, cr, glowPaint)
                            }
                        }
                    }
                }
            }
            .clip(tileShape)
            .background(tileColor ?: look.palette.tile)
            .then(
                when (Themes.current.style) {
                    ThemeStyle.PORCH -> if (lift > 0.01f) {
                        Modifier.border(3.dp * lift, PINK.copy(alpha = lift.coerceIn(0f, 1f)), tileShape)
                    } else {
                        Modifier
                    }
                    ThemeStyle.PIXEL_8BIT -> Modifier.border(3.dp, if (lift > 0.01f) PINK else INK.copy(alpha = .7f), tileShape)
                    ThemeStyle.CITY -> if (lift > 0.01f) {
                        Modifier.border(3.dp * lift, look.palette.light.copy(alpha = lift.coerceIn(0f, 1f)), tileShape)
                    } else {
                        Modifier
                    }
                }
            )
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content(focused)
    }
}
