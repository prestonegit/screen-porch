package app.screenporch.tv.ui

import android.os.SystemClock
import android.view.KeyEvent as AndroidKey
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.screenporch.tv.data.Family
import app.screenporch.tv.sky.LocalScene
import app.screenporch.tv.sky.LocalSky
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** Check an existing PIN, or make a new one (typed twice). */
sealed interface PinMode {
    /** [lock] names the wrong-guess counter: every caretaker PIN screen shares one, so hopping between them doesn't help. */
    class Enter(val lock: String = "pin", val check: (String) -> Boolean) : PinMode
    class Create(val onSet: (String) -> Unit) : PinMode
}

private enum class Stage { Enter, Create, Confirm }

private const val PIN_LEN = 4

/** Where "Forgot PIN?" goes from the PIN screen now showing, or null to leave it out. */
val LocalForgotPin = staticCompositionLocalOf<(() -> Unit)?> { null }
private const val MAX_TRIES = 5
private const val LOCKOUT_MS = 30_000L
private const val DEL = "⌫"

/** Rows of the pad. LEFT / OK / RIGHT enter the row's left / middle / right key. */
private val PAD = listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
    listOf(DEL, "0", ""),
)

/**
 * The onn / Google TV PIN pad: up and down pick a row, then LEFT, OK or RIGHT enters that row's
 * left, middle or right number. Only the row is ever highlighted and every press gets the same
 * pulse, so nobody on the couch can see which number went in. Remote number keys also work.
 * Down from the last row leaves the pad, so buttons placed below it can be reached.
 */
@Composable
fun PinPad(title: String, color: Color, mode: PinMode, onSuccess: () -> Unit, onCancel: () -> Unit, titleSize: Int = 84, takeFocus: Boolean = true, length: Int = PIN_LEN) {
    val family = Family.get(LocalContext.current)
    val lock = (mode as? PinMode.Enter)?.lock
    val forgot = if (mode is PinMode.Enter) LocalForgotPin.current else null
    val scope = rememberCoroutineScope()
    var stage by remember { mutableStateOf(if (mode is PinMode.Enter) Stage.Enter else Stage.Create) }
    var firstPin by remember { mutableStateOf("") }
    var entered by remember { mutableStateOf("") }
    var row by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var mismatch by remember { mutableStateOf(false) }
    var lockedUntil by remember { mutableLongStateOf(lock?.let { family.lockedUntil(it) } ?: 0L) }
    var nowMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val wrong = remember { Animatable(0f) }
    val pulse = remember { Animatable(1f) }
    val padFr = remember { FocusRequester() }
    if (takeFocus) RequestInitialFocus(padFr)

    LaunchedEffect(lockedUntil) {
        while (SystemClock.elapsedRealtime() < lockedUntil) {
            nowMs = SystemClock.elapsedRealtime()
            delay(250)
        }
        nowMs = SystemClock.elapsedRealtime()
    }
    val locked = nowMs < lockedUntil
    val reducedMotion = LocalScene.current.reducedMotion

    suspend fun miss() {
        if (!reducedMotion) {
            wrong.snapTo(0f)
            wrong.animateTo(1f, tween(480, easing = LinearEasing))
            wrong.snapTo(0f)
        }
        entered = ""
    }

    fun submit(pin: String) {
        busy = true
        scope.launch {
            delay(160)
            when (stage) {
                Stage.Enter -> if ((mode as PinMode.Enter).check(pin)) {
                    family.passed(mode.lock)
                    onSuccess()
                } else {
                    val until = family.fail(mode.lock, MAX_TRIES, LOCKOUT_MS)
                    if (until > 0) lockedUntil = until
                    miss()
                }
                Stage.Create -> { firstPin = pin; entered = ""; mismatch = false; stage = Stage.Confirm }
                Stage.Confirm -> if (pin == firstPin) {
                    (mode as PinMode.Create).onSet(pin)
                    onSuccess()
                } else {
                    miss(); firstPin = ""; mismatch = true; stage = Stage.Create
                }
            }
            busy = false
        }
    }

    fun press(key: String) {
        if (busy || locked) return
        if (!reducedMotion) {
            scope.launch {
                pulse.snapTo(0.94f)
                pulse.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 700f))
            }
        }
        when (key) {
            "" -> Unit
            DEL -> entered = entered.dropLast(1)
            else -> { entered += key; if (entered.length == length) submit(entered) }
        }
    }

    fun back() {
        if (busy) return
        if (entered.isEmpty()) onCancel() else entered = entered.dropLast(1)
    }

    BackHandler { back() }

    val sky = LocalSky.current
    val delBaked = rememberBaked(Themes.current.icons.backspace, 56.u, color, sky.look.daylit)
    val shown = when {
        stage == Stage.Confirm -> "Once more"
        mismatch -> "Those didn't match. Try again."
        else -> title
    }
    val w = wrong.value
    val shakeX = if (w > 0f) sin(w * PI.toFloat() * 6f) * (1f - w) * 26f else 0f

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        NeonText(shown, color, titleSize.us, Modifier.wrapContentSize(unbounded = true), daylit = sky.look.daylit)
        Spacer(Modifier.height(24.u))
        Row(Modifier.graphicsLayer { translationX = shakeX * density }, horizontalArrangement = Arrangement.spacedBy(46.u)) {
            repeat(length) { i -> Dot(on = i < entered.length, color = color) }
        }
        Spacer(Modifier.height(26.u))
        Column(
            Modifier
                .focusRequester(padFr)
                .semantics {
                    contentDescription = "PIN keypad. Up and down choose a row; left, OK and right enter its numbers."
                    stateDescription = if (locked) {
                        val secs = ((lockedUntil - nowMs) / 1000) + 1
                        "Locked for $secs seconds."
                    } else {
                        "${entered.length} of $length digits entered. Row ${row + 1}."
                    }
                }
                .onKeyEvent { ev ->
                    if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (val code = ev.nativeKeyEvent.keyCode) {
                        AndroidKey.KEYCODE_DPAD_UP -> if (row > 0) { row--; true } else false
                        AndroidKey.KEYCODE_DPAD_DOWN -> if (row < PAD.lastIndex) { row++; true } else false
                        AndroidKey.KEYCODE_DPAD_LEFT -> { press(PAD[row][0]); true }
                        AndroidKey.KEYCODE_DPAD_CENTER, AndroidKey.KEYCODE_ENTER, AndroidKey.KEYCODE_NUMPAD_ENTER -> { press(PAD[row][1]); true }
                        AndroidKey.KEYCODE_DPAD_RIGHT -> { press(PAD[row][2]); true }
                        AndroidKey.KEYCODE_DEL -> { back(); true }
                        in AndroidKey.KEYCODE_0..AndroidKey.KEYCODE_9 -> { press((code - AndroidKey.KEYCODE_0).toString()); true }
                        in AndroidKey.KEYCODE_NUMPAD_0..AndroidKey.KEYCODE_NUMPAD_9 -> { press((code - AndroidKey.KEYCODE_NUMPAD_0).toString()); true }
                        else -> false
                    }
                }
                .focusable(),
            verticalArrangement = Arrangement.spacedBy(4.u),
        ) {
            PAD.forEachIndexed { i, keys ->
                val on = i == row && !locked
                val renderer = Themes.current.renderer
                val a by animateFloatAsState(if (on) 1f else renderer.pinRowDimAlpha, tween(160), label = "row")
                Row(
                    Modifier.graphicsLayer {
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                        alpha = a
                        if (on) { scaleX = pulse.value; scaleY = pulse.value }
                    }.then(renderer.pinActiveRowModifier(on)),
                ) {
                    keys.forEach { k ->
                        val digitSize = displaySize(72).us
                        Box(Modifier.width(130.u).heightIn(min = 80.u), contentAlignment = Alignment.Center) {
                            when {
                                k == DEL -> Box(Modifier.size(52.u).neon(delBaked) { if (on) 1f else .8f })
                                on -> NeonText(k, color, digitSize, Modifier.wrapContentSize(unbounded = true), daylit = sky.look.daylit)
                                else -> Txt(k, TextStyle(fontFamily = Themes.current.display, fontSize = digitSize, color = INK), Modifier.wrapContentSize(unbounded = true))
                            }
                        }
                    }
                }
            }
        }
        if (locked) {
            Spacer(Modifier.height(18.u))
            NeonText("${((lockedUntil - nowMs) / 1000) + 1}s", color, 40.us, Modifier.wrapContentSize(unbounded = true), daylit = sky.look.daylit)
        }
        if (forgot != null) {
            Spacer(Modifier.height(18.u))
            // A quiet way out, not a second call to action: the theme's button at a little over half size.
            Box(Modifier.shrunk(.6f)) { Pill("Forgot PIN?", color = QUIET, strong = false, onClick = forgot) }
        }
    }
}

@Composable
private fun Dot(on: Boolean, color: Color) {
    val f by animateFloatAsState(if (on) 1f else 0f, tween(140), label = "dot")
    val renderer = Themes.current.renderer
    Box(
        Modifier
            .size(30.u)
            .drawBehind {
                with(renderer) { drawPinDot(f, color) }
            }
    )
}

/** Lays the content out at [k] of its size (unlike a plain scale, which leaves the full-size gap). */
private fun Modifier.shrunk(k: Float) = layout { m, c ->
    val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
    val w = (p.width * k).toInt(); val h = (p.height * k).toInt()
    layout(w, h) { p.placeWithLayer((w - p.width) / 2, (h - p.height) / 2) { scaleX = k; scaleY = k } }
}
