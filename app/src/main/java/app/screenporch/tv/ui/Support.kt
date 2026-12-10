package app.screenporch.tv.ui

import android.view.KeyEvent as AndroidKey
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.screenporch.tv.data.Family
import app.screenporch.tv.data.DiagState
import app.screenporch.tv.data.Diag
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.launch
import kotlin.math.ceil

/**
 * Generates a QR [BitMatrix] fully offline using ZXing core.
 * Uses error-correction level M for living-room scanning resilience, falling back to L if needed.
 */
internal fun encodeQrMatrix(content: String): BitMatrix? {
    val writer = QRCodeWriter()
    val hintsM = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.MARGIN to 0,
        EncodeHintType.CHARACTER_SET to "UTF-8",
    )
    return runCatching { writer.encode(content, BarcodeFormat.QR_CODE, 0, 0, hintsM) }
        .recoverCatching {
            val hintsL = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
                EncodeHintType.MARGIN to 0,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            writer.encode(content, BarcodeFormat.QR_CODE, 0, 0, hintsL)
        }
        .onFailure { Diag.fail("qr.encode", it) }
        .getOrNull()
}

/**
 * On-device support screen, reachable from Settings behind the caretaker PIN guard.
 * Shows a readable summary for phone support and an offline QR code for a phone to scan.
 */
private enum class SupportView { OVERVIEW, QR, DETAILS }

@Composable
fun SupportScreen(onFixLimits: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val state = remember { Diag.collectState(ctx) }
    val summary = remember(state) { Diag.snapshot(state) }
    val encoded = remember(state) { Diag.encodeSupport(state) }
    var view by remember { mutableStateOf(SupportView.OVERVIEW) }
    val back = { if (view != SupportView.OVERVIEW) view = SupportView.OVERVIEW else onBack() }
    BackHandler { back() }
    when (view) {
        SupportView.QR -> SupportQrView(encoded.url, encoded.payload, encoded.truncated,
            encoded.includedEntries, encoded.totalEntries, onBack = { view = SupportView.OVERVIEW })
        SupportView.DETAILS -> SupportDetailsView(summary,
            onShowQr = { view = SupportView.QR }, onBack = { view = SupportView.OVERVIEW })
        SupportView.OVERVIEW -> SupportOverview(state, Family.get(ctx).people.any { it.restricted },
            onShowQr = { view = SupportView.QR }, onDetails = { view = SupportView.DETAILS },
            onFixLimits = onFixLimits, onBack = onBack)
    }
}

@Composable
private fun SupportOverview(state: DiagState, needsLimits: Boolean, onShowQr: () -> Unit,
    onDetails: () -> Unit, onFixLimits: () -> Unit, onBack: () -> Unit) {
    val first = remember { FocusRequester() }
    RequestInitialFocus(first)
    val limitsReady = state.accessibilityEnabled && state.homeGuardRunning
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Column(Modifier.fillMaxSize().padding(horizontal = 220.u, vertical = 96.u)
            .verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.u)) {
            Headline("Help with Screen Porch", size = 72)
            Words("Open a support report on your phone. You choose what to share.",
                34, INK, center = true, lines = 3)
            Words("Names, PINs and viewing history aren't included.", 28, QUIET, center = true, lines = 2)
            Spacer(Modifier.height(16.u))
            if (needsLimits) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.u)) {
                    Words(if (limitsReady) "App limits are working" else "App limits aren't working", 30, INK)
                    if (!limitsReady) Pill("Fix app limits", color = QUIET, strong = false, onClick = onFixLimits)
                }
            }
            Spacer(Modifier.height(12.u))
            Row(horizontalArrangement = Arrangement.spacedBy(28.u)) {
                Pill("Show support code", fr = first, onClick = onShowQr)
                Pill("Back", color = QUIET, strong = false, onClick = onBack)
            }
            Pill("Technical details", color = QUIET, strong = false, onClick = onDetails)
        }
    }
}

@Composable
private fun SupportDetailsView(
    summary: String,
    onShowQr: () -> Unit,
    onBack: () -> Unit,
) {
    val qrFr = remember { FocusRequester() }
    RequestInitialFocus(qrFr)
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val boxSrc = remember { MutableInteractionSource() }
    val boxFocused by boxSrc.collectIsFocusedAsState()

    Box(Modifier.fillMaxSize()) {
        Scrim()
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 96.u, vertical = 56.u),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Headline("Technical details", size = 72)
            Spacer(Modifier.height(10.u))
            Words(
                "Only needed if someone helping you asks for them.",
                28,
                QUIET,
                center = true,
                lines = 2,
            )
            Spacer(Modifier.height(30.u))

            val shape = RoundedCornerShape(28.u)
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(shape)
                    .background(PANEL)
                    .border(
                        if (boxFocused) 4.u else 2.u,
                        if (boxFocused) PINK else INK.copy(alpha = .2f),
                        shape,
                    )
                    .onKeyEvent { ev ->
                        if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
                        when (ev.nativeKeyEvent.keyCode) {
                            AndroidKey.KEYCODE_DPAD_DOWN -> if (scroll.value < scroll.maxValue) {
                                scope.launch { scroll.animateScrollTo((scroll.value + 160).coerceAtMost(scroll.maxValue)) }
                                true
                            } else false
                            AndroidKey.KEYCODE_DPAD_UP -> if (scroll.value > 0) {
                                scope.launch { scroll.animateScrollTo((scroll.value - 160).coerceAtLeast(0)) }
                                true
                            } else false
                            else -> false
                        }
                    }
                    .focusable(interactionSource = boxSrc)
                    .verticalScroll(scroll)
                    .padding(horizontal = 40.u, vertical = 32.u),
            ) {
                BasicText(
                    text = summary,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        fontSize = 28.us,
                        lineHeight = 40.us,
                        color = INK,
                    ),
                )
            }

            Spacer(Modifier.height(32.u))
            Row(horizontalArrangement = Arrangement.spacedBy(28.u)) {
                Pill("Show support code", fr = qrFr, onClick = onShowQr)
                Pill("Back", color = QUIET, strong = false, onClick = onBack)
            }
        }
    }
}

@Composable
private fun SupportQrView(
    url: String,
    payload: String,
    truncated: Boolean,
    includedEntries: Int,
    totalEntries: Int,
    onBack: () -> Unit,
) {
    val backFr = remember { FocusRequester() }
    RequestInitialFocus(backFr)
    val matrix = remember(url) { encodeQrMatrix(url) }
    val fallbackCode = remember(payload) { Diag.formatFallbackCode(payload) }
    var showFallback by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Scrim()
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 96.u, vertical = 52.u),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Headline("Scan this with your phone", size = 72)
            Spacer(Modifier.height(28.u))

            Row(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(56.u, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QrCard(matrix = matrix, modifier = Modifier.size(560.u))

                Column(
                    Modifier.width(860.u),
                    verticalArrangement = Arrangement.spacedBy(18.u),
                ) {
                    Words(
                        "Open your phone's camera and point it at this code. Tap the link that appears.",
                        32,
                        INK,
                        bold = true,
                        lines = 2,
                    )
                    Words(
                        "The report opens on your phone. You choose whether to share it. Names, PINs and viewing history are left out.",
                        26,
                        QUIET,
                        lines = 3,
                    )
                    if (truncated) Words("Some older troubleshooting details were left out to fit the code.", 24, QUIET, lines = 2)
                    Pill(if (showFallback) "Hide typed code" else "Camera won't scan?", color = QUIET, strong = false) {
                        showFallback = !showFallback
                    }

                    Spacer(Modifier.height(6.u))
                    val codeShape = RoundedCornerShape(22.u)
                    if (showFallback) Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(codeShape)
                            .background(PANEL)
                            .border(2.u, INK.copy(alpha = .18f), codeShape)
                            .padding(horizontal = 24.u, vertical = 18.u),
                        verticalArrangement = Arrangement.spacedBy(10.u),
                    ) {
                        Words("Type this on the support page instead", 24, QUIET, bold = true)
                        BasicText(
                            text = fallbackCode,
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                                fontSize = 20.us,
                                lineHeight = 28.us,
                                color = INK,
                            ),
                            maxLines = 8,
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.u))
            Pill("Back", fr = backFr, onClick = onBack)
        }
    }
}

/** High-contrast dark modules on a solid white rounded card with a generous quiet zone. */
@Composable
internal fun QrCard(matrix: BitMatrix?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(28.u)
    Box(
        modifier
            .clip(shape)
            .background(Color.White)
            .border(3.u, Color(0x33000000), shape)
            .padding(32.u),
        contentAlignment = Alignment.Center,
    ) {
        if (matrix == null) {
            BasicText(
                "Could not build QR code",
                style = TextStyle(fontSize = 28.us, color = Color.Black, fontWeight = FontWeight.SemiBold),
            )
        } else {
            Canvas(Modifier.fillMaxSize()) {
                val cols = matrix.width
                val rows = matrix.height
                if (cols <= 0 || rows <= 0) return@Canvas
                val cell = minOf(size.width / cols, size.height / rows)
                val ox = (size.width - cell * cols) / 2f
                val oy = (size.height - cell * rows) / 2f
                val drawSize = ceil(cell.toDouble()).toFloat().coerceAtLeast(cell)
                for (y in 0 until rows) {
                    for (x in 0 until cols) {
                        if (matrix.get(x, y)) {
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(ox + x * cell, oy + y * cell),
                                size = Size(drawSize, drawSize),
                            )
                        }
                    }
                }
            }
        }
    }
}
