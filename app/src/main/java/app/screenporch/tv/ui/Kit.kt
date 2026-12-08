package app.screenporch.tv.ui

import android.view.KeyEvent as AndroidKey
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import app.screenporch.tv.data.Person
import app.screenporch.tv.sky.LocalSky

val INK get() = Themes.current.ink
val QUIET get() = Themes.current.quiet
/** The theme's accent: pink in City lights, porch-light amber on the porch. */
val PINK get() = Themes.current.accent
/** Cards and panels: nearly opaque, so the sky never bleeds through behind words. */
val PANEL get() = Themes.current.panel

/**
 * Plain words. The neon face is for screen titles, folder names, the clock and PIN digits;
 * everything else is the system sans at medium weight, never smaller than 26 design px,
 * with a soft shadow so it holds over a bright sky.
 */
@Composable
fun Words(
    text: String,
    size: Int,
    color: Color = INK,
    modifier: Modifier = Modifier,
    neonFace: Boolean = false,
    bold: Boolean = false,
    center: Boolean = false,
    lines: Int = 1,
) = Words(androidx.compose.ui.text.AnnotatedString(text), size, color, modifier, neonFace, bold, center, lines)

/** [Words] with styled spans, e.g. a button's name in bold. */
@Composable
fun Words(
    text: androidx.compose.ui.text.AnnotatedString,
    size: Int,
    color: Color = INK,
    modifier: Modifier = Modifier,
    neonFace: Boolean = false,
    bold: Boolean = false,
    center: Boolean = false,
    lines: Int = 1,
) = BasicText(
    text, modifier,
    style = TextStyle(
        fontFamily = if (neonFace) Themes.current.display else Themes.current.body,
        fontWeight = if (neonFace && Themes.current.displayBold) FontWeight.SemiBold else if (bold) FontWeight.SemiBold else FontWeight.Medium,
        fontSize = (if (neonFace) size else size.coerceAtLeast(26)).us,
        color = color,
        letterSpacing = if (Themes.current.bodyTracking != 0f) Themes.current.bodyTracking.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
        textAlign = if (center) TextAlign.Center else TextAlign.Unspecified,
        shadow = if (Themes.current.textShadow) androidx.compose.ui.graphics.Shadow(Themes.current.shadow, androidx.compose.ui.geometry.Offset(0f, 2f), Themes.current.textShadowBlur) else null,
    ),
    maxLines = lines, overflow = TextOverflow.Ellipsis,
)

/** A headline in tube light. */
@Composable
fun Headline(text: String, color: Color = PINK, size: Int = 84, modifier: Modifier = Modifier) {
    val sky = LocalSky.current
    NeonText(text, color, size.us, modifier, daylit = sky.look.daylit)
}

/** Something you can land on with the remote: lifts and lights in its colour when focused. */
@Composable
fun FocusBox(
    color: Color,
    modifier: Modifier = Modifier,
    fr: FocusRequester? = null,
    selected: Boolean = false,
    shape: RoundedCornerShape = RoundedCornerShape(28.u),
    dashed: Boolean = false,
    /** Porch only: the card's paper colour (default the theme's panel). */
    fill: Color? = null,
    onClick: () -> Unit,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) = Themes.current.renderer.FocusBox(color, modifier.semantics { if (selected) stateDescription = "Selected" }, fr, selected, shape, dashed, fill, onClick, content)

@Composable
internal fun Modifier.focusGlow(
    focused: Boolean,
    color: Color,
    shape: RoundedCornerShape,
    radius: Dp,
    alpha: Float = .75f,
    dropColor: Color? = null,
    dropOffset: Dp = Dp(0f),
    dropX: Boolean = false,
): Modifier {
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    var lastRadius = remember { -1f }
    return drawBehind {
        val r = shape.topStart.toPx(size, this)
        if (dropColor != null && dropOffset.value > 0f) {
            val d = dropOffset.toPx()
            val tl = androidx.compose.ui.geometry.Offset(if (dropX) d else 0f, d)
            if (r <= 0f) drawRect(dropColor, topLeft = tl, size = size)
            else drawRoundRect(dropColor, topLeft = tl, size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
        }
        if (!focused) return@drawBehind
        val gr = radius.toPx().coerceAtLeast(1f)
        if (gr != lastRadius) {
            lastRadius = gr
            paint.maskFilter = android.graphics.BlurMaskFilter(gr, android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        paint.color = color.copy(alpha = alpha).toArgb()
        drawIntoCanvas {
            if (r <= 0f) it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
            else it.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint)
        }
    }
}

/**
 * A rounded pill button. Primary ([strong]) pills are filled pink and go solid when focused;
 * secondary ones are outlined.
 */
@Composable
fun Pill(text: String, color: Color = PINK, modifier: Modifier = Modifier, fr: FocusRequester? = null, strong: Boolean = true, onClick: () -> Unit) =
    Themes.current.renderer.Pill(text, color, modifier, fr, strong, onClick)

/** Setup progress: "STEP 2 OF 6 · PINS" above a thin bar across the whole width. */
@Composable
fun StepBar(step: Int, label: String, total: Int = 6) {
    Column(Modifier.fillMaxWidth().padding(start = 96.u, end = 96.u, top = 48.u), verticalArrangement = Arrangement.spacedBy(14.u)) {
        BasicText(
            label("Step $step of $total  ·  $label"),
            style = TextStyle(fontSize = 24.us, fontWeight = FontWeight.Medium, color = QUIET, letterSpacing = if (Themes.current.capsLabels) 2.sp else 0.sp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.u)) {
            repeat(total) { i ->
                Box(
                    Modifier.weight(1f).height(4.u).clip(RoundedCornerShape(2.u)).background(
                        when {
                            i < step - 1 -> PINK
                            i == step - 1 -> PINK.copy(alpha = .6f)
                            else -> INK.copy(alpha = .14f)
                        }
                    )
                )
            }
        }
    }
}

/** A switch drawn as a small pill. */
@Composable
fun Switch(on: Boolean, color: Color) {
    val trackShape = themedCorners(999)
    val knobShape = RoundedCornerShape(percent = (50 * Themes.current.cornerScale).toInt())
    Box(
        Modifier.semantics { stateDescription = if (on) "On" else "Off" }.size(76.u, 44.u).clip(trackShape)
            .background(if (on) color else Color.Transparent)
            .border(4.u, if (on) color else QUIET.copy(alpha = .5f), trackShape)
    ) {
        Box(
            Modifier.align(if (on) Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal = 6.u)
                .size(30.u).clip(knobShape).background(if (on) Themes.current.knob else QUIET.copy(alpha = .6f))
        )
    }
}

/** A person's avatar in the current theme's style. */
@Composable
fun Avatar(p: Person, size: Dp, lit: Float = 1f) = Themes.current.renderer.Avatar(p, size, lit)

fun lengthText(min: Int): String = when {
    min <= 0 -> "No limit"
    min < 60 -> "$min min"
    min % 60 == 0 -> "${min / 60} h"
    else -> "${min / 60} h ${min % 60} min"
}

fun durText(ms: Long): String {
    val m = ms / 60_000
    return if (m < 60) "${m}m" else if (m % 60 == 0L) "${m / 60}h" else "${m / 60}h ${m % 60}m"
}

/**
 * A scrolling list of lengths in 15-minute steps, up to 8 hours (0 = no limit). Press OK to start
 * changing it, up and down to scroll, OK again to keep it, so it never traps the remote.
 */
@Composable
/** [onDone] set: the picker is always live and OK means "this length" (used before the caretaker PIN). */
fun LengthPicker(minutes: Int, color: Color, onChange: (Int) -> Unit, modifier: Modifier = Modifier, fr: FocusRequester? = null, allowNoLimit: Boolean = true, startEditing: Boolean = false, onDone: (() -> Unit)? = null) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    var editing by remember { mutableStateOf(startEditing || onDone != null) }
    LaunchedEffect(focused) { if (!focused && onDone == null) editing = false }
    val min = if (allowNoLimit) 0 else 15
    fun step(d: Int) = (minutes + d * 15).coerceIn(min, 480)
    val live = focused && editing
    Column(
        modifier
            .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
            .onKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    AndroidKey.KEYCODE_DPAD_CENTER, AndroidKey.KEYCODE_ENTER, AndroidKey.KEYCODE_NUMPAD_ENTER -> { if (onDone != null) onDone() else editing = !editing; true }
                    AndroidKey.KEYCODE_BACK -> if (editing && onDone == null) { editing = false; true } else false
                    AndroidKey.KEYCODE_DPAD_UP -> if (editing) { onChange(step(-1)); true } else false
                    AndroidKey.KEYCODE_DPAD_DOWN -> if (editing) { onChange(step(1)); true } else false
                    else -> false
                }
            }
            .focusable(interactionSource = src),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.u),
    ) {
        Words(if (live && minutes > min) "▲  " + lengthText(step(-1)) else " ", 28, QUIET)
        val pickerShape = themedCorners(24)
        Box(
            Modifier.width(420.u).height(96.u).clip(pickerShape)
                .background(color.copy(alpha = if (live) .28f else if (focused) .18f else .1f))
                .border(if (focused) 4.u else 2.u, color.copy(alpha = if (focused) 1f else .5f), pickerShape)
                .padding(vertical = 14.u),
            contentAlignment = Alignment.Center,
        ) { Words(lengthText(minutes), displaySize(56), Themes.current.valueInk, neonFace = true) }
        Words(if (live && minutes < 480) "▼  " + lengthText(step(1)) else " ", 28, QUIET)
    }
}

/** "1 app", "3 apps". */
fun appCount(n: Int) = if (n == 1) "1 app" else "$n apps"

/** Words in a colour when the theme uses coloured text; plain ink otherwise. */
val Color.forText: Color get() = if (Themes.current.coloredText) this else INK
