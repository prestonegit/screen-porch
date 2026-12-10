package app.screenporch.tv.ui

import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected as semanticsSelected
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
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.Spacer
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

/** The spacing scale, in design px (1920 wide). Every gap and margin is one of these. */
object Gap {
    const val XS = 8
    const val S = 16
    const val M = 24
    const val L = 32
    const val XL = 48
    const val XXL = 64
    const val PAGE = 96
}

/**
 * The type scale, in design px. Words never go below [CAPTION]: anything smaller can't be read from the couch.
 * Display sizes go through [displaySize] so wide faces (8-bit) stay in proportion.
 */
object Size {
    const val CAPTION = 26
    const val BODY = 30
    const val LEAD = 34
    const val LARGE = 40
    const val HEADING = 48
    const val TITLE = 72
    const val DISPLAY = 96
}

/** The page frame: every screen's side margin, and where its title sits (below the step bar). */
const val PAGE_X = Gap.PAGE
const val PAGE_TOP = 140

/** Corner of every panel (PIN, apps, a person's apps), before the theme's corner scale. */
const val PANEL_CORNER = 28

/** Height of a Settings line. */
const val ROW_H = 96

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
fun Headline(text: String, color: Color = PINK, size: Int = Size.TITLE, modifier: Modifier = Modifier) {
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
) = Themes.current.renderer.FocusBox(color, modifier.semantics { if (selected) semanticsSelected = true }, fr, selected, shape, dashed, fill, onClick, content)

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

/**
 * The full setup's step numbers (1 to 6) this setup actually goes through, when it's shorter than the
 * full household setup: "Just a home screen" is Layout, Folders and Finish (3, 4 and 6). Null: all six.
 */
val LocalSetupSteps = staticCompositionLocalOf<List<Int>?> { null }

/** Setup progress: "Step 2 of 6 · PINs" beside six short marks, top left, clear of the moon. */
@Composable
fun StepBar(fullStep: Int, label: String, fullTotal: Int = 6) {
    val steps = LocalSetupSteps.current
    val step = steps?.indexOf(fullStep)?.takeIf { it >= 0 }?.plus(1) ?: fullStep
    val total = steps?.size ?: fullTotal
    Row(
        Modifier.padding(start = PAGE_X.u, top = Gap.XL.u),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Gap.M.u),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Gap.XS.u)) {
            repeat(total) { i ->
                Box(
                    Modifier.width(48.u).height(6.u).clip(RoundedCornerShape(3.u)).background(
                        when {
                            i < step -> PINK
                            else -> INK.copy(alpha = .18f)
                        }
                    )
                )
            }
        }
        Words(label("Step $step of $total  ·  $label"), Size.CAPTION, QUIET)
    }
}

/** One line of Settings: what it is on the left, where it stands on the right. OK acts on it. */
@Composable
fun SettingRow(
    label: String,
    value: String? = null,
    modifier: Modifier = Modifier,
    color: Color = PINK,
    fr: FocusRequester? = null,
    hint: String? = null,
    valueInk: Color = QUIET,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    FocusBox(color, modifier.fillMaxWidth().height(ROW_H.u), fr = fr, shape = RoundedCornerShape(22.u), onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Gap.L.u), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Words(label, Size.BODY, INK)
                if (hint != null) Words(hint, Size.CAPTION, QUIET)
            }
            if (value != null) Words(value, Size.BODY, valueInk, Modifier.padding(start = Gap.M.u))
            if (trailing != null) {
                Spacer(Modifier.width(Gap.M.u))
                trailing()
            }
        }
    }
}

/** A Settings line for a length: OK starts changing it, up and down step by 15 minutes, OK or Back keeps it. */
@Composable
fun LengthRow(label: String, minutes: Int, color: Color, onChange: (Int) -> Unit, modifier: Modifier = Modifier, allowNoLimit: Boolean = true) {
    val min = if (allowNoLimit) 0 else 15
    StepRow(label, lengthText(minutes), color, "Up for longer, down for shorter", modifier) { d -> onChange((minutes + d * 15).coerceIn(min, 480)) }
}

/** A Settings line with a value to change: OK starts changing it, up and down step it ([onStep] gets +1 or -1), OK or Back keeps it. */
@Composable
fun StepRow(label: String, value: String, color: Color, howTo: String, modifier: Modifier = Modifier, onStep: (Int) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    SettingRow(
        label, value,
        modifier
            .onFocusChanged { if (!it.isFocused) editing = false }
            .onPreviewKeyEvent { ev ->
                if (!editing || ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    AndroidKey.KEYCODE_DPAD_UP -> { onStep(1); true }
                    AndroidKey.KEYCODE_DPAD_DOWN -> { onStep(-1); true }
                    AndroidKey.KEYCODE_BACK -> { editing = false; true }
                    AndroidKey.KEYCODE_DPAD_LEFT, AndroidKey.KEYCODE_DPAD_RIGHT -> true
                    else -> false
                }
            }
            .semantics { stateDescription = if (editing) "Changing. $howTo." else value },
        color = color,
        hint = if (editing) "$howTo, OK to keep" else null,
        valueInk = if (editing) INK else QUIET,
        onClick = { editing = !editing },
    )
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

/** A drawn tick on a disc of [color]: "chosen". */
@Composable
fun CheckBadge(color: Color, modifier: Modifier = Modifier) {
    val knob = Themes.current.knob
    androidx.compose.foundation.Canvas(modifier.size(36.u).clip(themedCorners(999)).background(color).semantics { stateDescription = "Chosen" }) {
        val w = size.width
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * .28f, w * .52f); lineTo(w * .44f, w * .67f); lineTo(w * .73f, w * .36f)
        }
        drawPath(path, knob, style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * .11f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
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
            Modifier.widthIn(min = 420.u).heightIn(min = 96.u).clip(pickerShape)
                .background(color.copy(alpha = if (live) .28f else if (focused) .18f else .1f))
                .border(if (focused) 4.u else 2.u, color.copy(alpha = if (focused) 1f else .5f), pickerShape)
                .padding(horizontal = 24.u, vertical = 14.u),
            contentAlignment = Alignment.Center,
        ) { Words(lengthText(minutes), displaySize(56), Themes.current.valueInk, neonFace = true) }
        Words(if (live && minutes < 480) "▼  " + lengthText(step(1)) else " ", 28, QUIET)
    }
}

/** "1 app", "3 apps". */
fun appCount(n: Int) = if (n == 1) "1 app" else "$n apps"

/** Words in a colour when the theme uses coloured text; plain ink otherwise. */
val Color.forText: Color get() = if (Themes.current.coloredText) this else INK

/**
 * The panel for one focused question (a PIN, how long): who and why on the left, the answer on the
 * right, centred on the screen on its own opaque panel so the scenery never sits behind the words.
 */
@Composable
fun Sheet(words: @Composable ColumnScope.() -> Unit, answer: @Composable ColumnScope.() -> Unit) =
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.clip(themedCorners(PANEL_CORNER)).background(PANEL).padding(Gap.XXL.u),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Gap.PAGE.u),
        ) {
            Column(Modifier.width(SHEET_WORDS_W.u), content = words)
            Column(horizontalAlignment = Alignment.CenterHorizontally, content = answer)
        }
    }

/** A Sheet's words: their picture, the question, what it's for, and a line for what just happened. */
@Composable
fun SheetWords(title: String, color: Color, note: String? = null, who: Person? = null, status: String? = null, statusInk: Color = INK, keepStatusLine: Boolean = false) {
    if (who != null) {
        Avatar(who, 112.u)
        Spacer(Modifier.height(Gap.L.u))
    }
    NeonText(title, color, displaySize(SHEET_TITLE).us, Modifier.wrapContentSize(unbounded = true, align = Alignment.CenterStart), daylit = LocalSky.current.look.daylit)
    if (note != null) {
        Spacer(Modifier.height(Gap.S.u))
        Words(note, Size.BODY, QUIET, lines = 4)
    }
    // On a PIN the line is always there, so nothing jumps when "didn't match" appears.
    if (status != null || keepStatusLine) {
        Spacer(Modifier.height(Gap.L.u))
        Words(status ?: " ", Size.BODY, statusInk, lines = 2)
    }
}

const val SHEET_WORDS_W = 620
const val SHEET_TITLE = 56
