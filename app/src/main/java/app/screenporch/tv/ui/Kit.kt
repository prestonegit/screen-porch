package app.screenporch.tv.ui

import android.view.KeyEvent as AndroidKey
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.sp
import app.screenporch.tv.data.Person
import app.screenporch.tv.sky.LocalSky

val INK get() = Themes.current.ink
val QUIET get() = Themes.current.quiet
/** The theme's accent: pink in City lights, porch-light amber on the porch. */
val PINK get() = Themes.current.accent
/** Cards and panels: nearly opaque, so the sky never bleeds through behind words. */
val PANEL get() = Themes.current.panel
private val ON_PINK get() = Themes.current.onAccent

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
) = BasicText(
    text, modifier,
    style = TextStyle(
        fontFamily = if (neonFace) Themes.current.display else Themes.current.body,
        fontWeight = if (neonFace && Themes.current.displayBold) FontWeight.SemiBold else if (bold) FontWeight.SemiBold else FontWeight.Medium,
        fontSize = (if (neonFace) size else size.coerceAtLeast(26)).us,
        color = color,
        letterSpacing = if (Themes.current.style == ThemeStyle.PIXEL_8BIT) 1.5.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
        textAlign = if (center) TextAlign.Center else TextAlign.Unspecified,
        shadow = if (Themes.current.textShadow) androidx.compose.ui.graphics.Shadow(Color(0xCC0A0720), androidx.compose.ui.geometry.Offset(0f, 2f), if (Themes.current.style == ThemeStyle.PIXEL_8BIT) 0f else 12f) else null,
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
) = when (Themes.current.style) {
    ThemeStyle.PORCH -> PaperBox(modifier.semantics { if (selected) stateDescription = "Selected" }, fr, selected, shape, dashed, fill, onClick, content)
    ThemeStyle.CITY -> NeonBox(color, modifier.semantics { if (selected) stateDescription = "Selected" }, fr, selected, shape, dashed, onClick, content)
    ThemeStyle.PIXEL_8BIT -> PixelBox(color, modifier.semantics { if (selected) stateDescription = "Selected" }, fr, selected, dashed, onClick, content)
}

@Composable
private fun NeonBox(
    color: Color,
    modifier: Modifier,
    fr: FocusRequester?,
    selected: Boolean,
    shape: RoundedCornerShape,
    dashed: Boolean,
    onClick: () -> Unit,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    // A settled lift + luminous halo in the card's colour (no extra box drawn around it).
    val s by animateFloatAsState(if (focused) 1.07f else 1f, spring(dampingRatio = .8f, stiffness = 380f), label = "focus")
    val edge = when {
        focused -> color
        selected -> color.copy(alpha = .8f)
        else -> color.copy(alpha = if (dashed) .55f else .35f)
    }
    val halo = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val insetPx = with(androidx.compose.ui.platform.LocalDensity.current) { 7.u.toPx() }
    val ringPx = with(androidx.compose.ui.platform.LocalDensity.current) { 2.u.toPx() }
    Box(
        modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            .drawBehind {
                if (focused) {
                    halo.color = android.graphics.Color.TRANSPARENT
                    halo.setShadowLayer(if (Themes.current.glow) 46f else 32f, 0f, 0f, color.copy(alpha = if (Themes.current.glow) .75f else .4f).toArgb())
                    val r = shape.topStart.toPx(size, this)
                    drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, halo) }
                }
            }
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
                        Color.White.copy(alpha = .3f), topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r), style = androidx.compose.ui.graphics.drawscope.Stroke(ringPx),
                    )
                }
            }
            .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content(focused) }
}

/**
 * A rounded pill button. Primary ([strong]) pills are filled pink and go solid when focused;
 * secondary ones are outlined.
 */
@Composable
fun Pill(text: String, color: Color = PINK, modifier: Modifier = Modifier, fr: FocusRequester? = null, strong: Boolean = true, onClick: () -> Unit) =
    when (Themes.current.style) {
        ThemeStyle.PORCH -> PaperButton(text, modifier, fr, strong, onClick)
        ThemeStyle.CITY -> NeonPill(text, color, modifier, fr, strong, onClick)
        ThemeStyle.PIXEL_8BIT -> PixelButton(text, color, modifier, fr, strong, onClick)
    }

@Composable
private fun NeonPill(text: String, color: Color, modifier: Modifier, fr: FocusRequester?, strong: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val s by animateFloatAsState(if (focused) 1.04f else 1f, spring(dampingRatio = .8f, stiffness = 380f), label = "pill")
    val shape = RoundedCornerShape(Themes.current.buttonRadius.u)
    val fill = when {
        strong && focused -> color
        strong -> color.copy(alpha = .18f)
        focused -> color.copy(alpha = .16f)
        else -> PANEL.copy(alpha = .7f)
    }
    val text_ = when {
        strong && focused -> ON_PINK
        strong || focused -> INK
        else -> QUIET
    }
    Box(
        modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            .clip(shape)
            .background(fill)
            .border(2.u, if (focused) color else color.copy(alpha = if (strong) .7f else .4f), shape)
            .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .heightIn(min = 76.u)
            .padding(horizontal = 64.u, vertical = 18.u),
        contentAlignment = Alignment.Center,
    ) { BasicText(text, style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 32.us, color = text_)) }
}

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
    Box(
        Modifier.semantics { stateDescription = if (on) "On" else "Off" }.size(76.u, 44.u).clip(RoundedCornerShape(999.u))
            .background(if (on) color else Color.Transparent)
            .border(4.u, if (on) color else QUIET.copy(alpha = .5f), RoundedCornerShape(999.u))
    ) {
        Box(
            Modifier.align(if (on) Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal = 6.u)
                .size(30.u).clip(CircleShape).background(if (on) Color(0xFF0A0720) else QUIET.copy(alpha = .6f))
        )
    }
}

/** A person's round neon avatar. */
@Composable
fun Avatar(p: Person, size: Dp, lit: Float = 1f) {
    val sky = LocalSky.current
    val color = Color(p.neon)
    val glyph = Themes.current.icons.avatar(p.avatar)
    when (Themes.current.style) {
        ThemeStyle.PORCH -> {
            // A pastel spot with the drawing in ink, outlined like the time's-up scene.
            val baked = rememberBaked(glyph, size * .56f, color, sky.look.daylit, onSpot = true)
            Box(
                Modifier.size(size).clip(CircleShape).background(color).border(3.u, INK, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(size * .56f).neon(baked) { 1f }) }
        }
        ThemeStyle.CITY -> {
            val baked = rememberBaked(glyph, size * .56f, color, sky.look.daylit, onSpot = false)
            Box(
                Modifier.size(size).clip(CircleShape).background(PANEL).border(5.u, color.copy(alpha = .5f + .5f * lit), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(size * .56f).neon(baked) { .6f + .4f * lit })
            }
        }
        ThemeStyle.PIXEL_8BIT -> {
            val baked = rememberBaked(glyph, size * .56f, color, sky.look.daylit, onSpot = false)
            Box(
                Modifier.size(size).background(PANEL).border(4.u, color),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(size * .56f).neon(baked) { 1f })
            }
        }
    }
}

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
/** [onDone] set: the picker is always live and OK means "this length" (used before the grown-up PIN). */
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
        Box(
            Modifier.width(420.u).height(96.u).clip(RoundedCornerShape(24.u))
                .background(color.copy(alpha = if (live) .28f else if (focused) .18f else .1f))
                .border(if (focused) 4.u else 2.u, color.copy(alpha = if (focused) 1f else .5f), RoundedCornerShape(22.u))
                .padding(vertical = 14.u),
            contentAlignment = Alignment.Center,
        ) { Words(lengthText(minutes), 56, if (Themes.current.coloredText) Color(0xFFFFF6D6) else INK, neonFace = true) }
        Words(if (live && minutes < 480) "▼  " + lengthText(step(1)) else " ", 28, QUIET)
    }
}

/** "1 app", "3 apps". */
fun appCount(n: Int) = if (n == 1) "1 app" else "$n apps"

/* ---------------------------------------------------------------- paper and ink (the porch) */

private val INK_LINE = 3

/**
 * The focus cue on the porch: the card grows a little, a terracotta ring floats just outside it,
 * and it casts a flat ink shadow. No glow. Unmistakable from the couch, quiet everywhere else.
 */
fun Modifier.paperFocus(focused: Boolean, shape: RoundedCornerShape, ring: Color, ringPx: Float, gapPx: Float, liftPx: Float): Modifier = drawBehind {
    if (!focused) return@drawBehind
    val r = shape.topStart.toPx(size, this)
    drawRoundRect(
        Color(0x402A2240), topLeft = androidx.compose.ui.geometry.Offset(0f, liftPx), size = size,
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r),
    )
    val o = gapPx + ringPx / 2
    drawRoundRect(
        ring, topLeft = androidx.compose.ui.geometry.Offset(-o, -o),
        size = androidx.compose.ui.geometry.Size(size.width + 2 * o, size.height + 2 * o),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r + o), style = androidx.compose.ui.graphics.drawscope.Stroke(ringPx),
    )
}

@Composable
private fun PaperBox(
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
    val s by animateFloatAsState(if (focused) 1.06f else 1f, tween(150), label = "paper")
    val edge = if (fill != null) SPOT_INK else INK
    val d = androidx.compose.ui.platform.LocalDensity.current
    Box(
        modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            .paperFocus(focused, shape, PINK, with(d) { 6.u.toPx() }, with(d) { 5.u.toPx() }, with(d) { 10.u.toPx() })
            .clip(shape)
            .background(fill ?: PANEL)
            .border(INK_LINE.u, if (selected && !focused) PINK else edge.copy(alpha = if (dashed) .45f else 1f), shape)
            .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content(focused) }
}

@Composable
private fun PaperButton(text: String, modifier: Modifier, fr: FocusRequester?, primary: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val s by animateFloatAsState(if (focused) 1.05f else 1f, tween(150), label = "button")
    val shape = RoundedCornerShape(Themes.current.buttonRadius.u)
    val filled = primary || focused
    val d = androidx.compose.ui.platform.LocalDensity.current
    Box(
        modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            // A button turns terracotta when focused, so its ring is ink: it never melts into the fill.
            .paperFocus(focused, shape, INK, with(d) { 4.u.toPx() }, with(d) { 6.u.toPx() }, with(d) { 6.u.toPx() })
            .clip(shape)
            .background(if (filled) PINK else PANEL)
            .border(INK_LINE.u, if (filled) PINK else INK, shape)
            .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .heightIn(min = 88.u)
            .padding(horizontal = 44.u, vertical = 20.u),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = TextStyle(fontFamily = Themes.current.body, fontWeight = FontWeight.SemiBold, fontSize = 32.us, color = if (filled) Themes.current.onAccent else INK))
    }
}

/** Words in a colour when the theme uses coloured text; plain ink otherwise. */
val Color.forText: Color get() = if (Themes.current.coloredText) this else INK

/* ---------------------------------------------------------------- retro 8-bit chrome */

private val PIXEL_SHADOW = Color(0xCC090E1C)

/** Hard pixel offset shadow + luminous outer glow on focus (no extra box drawn around the box). */
private fun Modifier.pixelFocusGlow(focused: Boolean, glowColor: Color, dropPx: Float, halo: android.graphics.Paint): Modifier = drawBehind {
    drawRect(PIXEL_SHADOW, topLeft = androidx.compose.ui.geometry.Offset(dropPx, dropPx), size = size)
    if (!focused) return@drawBehind
    halo.color = android.graphics.Color.TRANSPARENT
    halo.setShadowLayer(42f, 0f, 0f, glowColor.copy(alpha = .8f).toArgb())
    drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, halo) }
}

@Composable
private fun PixelBox(
    color: Color,
    modifier: Modifier,
    fr: FocusRequester?,
    selected: Boolean,
    dashed: Boolean,
    onClick: () -> Unit,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val s by animateFloatAsState(if (focused) 1.08f else 1f, spring(dampingRatio = .75f, stiffness = 380f), label = "pixelBox")
    val halo = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val edge = when {
        focused -> PINK
        selected -> color
        dashed -> INK.copy(alpha = .55f)
        else -> INK.copy(alpha = .85f)
    }
    val d = androidx.compose.ui.platform.LocalDensity.current
    Box(
        modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            .pixelFocusGlow(focused, PINK, with(d) { (if (focused) 10 else 6).u.toPx() }, halo)
            .background(PANEL)
            .background(if (focused) color.copy(alpha = .16f) else if (selected) color.copy(alpha = .1f) else Color.Transparent)
            .border(if (focused) 5.u else 4.u, edge)
            .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content(focused) }
}

@Composable
private fun PixelButton(text: String, color: Color, modifier: Modifier, fr: FocusRequester?, strong: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val s by animateFloatAsState(if (focused) 1.07f else 1f, spring(dampingRatio = .75f, stiffness = 380f), label = "pixelBtn")
    val halo = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val filled = strong || focused
    val bg = when {
        focused -> PINK
        strong -> color
        else -> PANEL
    }
    val fg = if (filled) Themes.current.onAccent else INK
    val d = androidx.compose.ui.platform.LocalDensity.current
    Box(
        modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            .pixelFocusGlow(focused, PINK, with(d) { (if (focused) 8 else 5).u.toPx() }, halo)
            .background(bg)
            .border(4.u, if (focused) INK else if (strong) PINK else INK.copy(alpha = .8f))
            .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .heightIn(min = 84.u)
            .padding(horizontal = 44.u, vertical = 18.u),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text.uppercase(),
            style = TextStyle(fontFamily = Themes.current.body, fontWeight = FontWeight.Medium, fontSize = 30.us, color = fg, letterSpacing = 1.5.sp),
        )
    }
}
