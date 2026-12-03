package app.screenporch.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import app.screenporch.tv.data.Family

private val CODE = Color(0xFFFFD23D)

/**
 * A caretaker forgot their PIN. Only the household's recovery code gets them a new one: there's
 * deliberately no "reset Screen Porch" button, because a kid could press it too.
 */
@Composable
fun RecoverScreen(family: Family, onOk: () -> Unit, onCancel: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Column(Modifier.align(Alignment.TopCenter).padding(top = 90.u), horizontalAlignment = Alignment.CenterHorizontally) {
            PinPad("Enter your recovery code", CODE, PinMode.Enter("recovery") { family.checkRecovery(it) }, onOk, onCancel, titleSize = 56, length = 8)
            Spacer(Modifier.height(36.u))
            Column(Modifier.width(1100.u), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.u)) {
                Words("It's the 8-digit code Screen Porch showed when the first caretaker PIN was set.", 28, QUIET, center = true)
                Words("Lost it too? Then only a factory reset of the TV gets you back in. That's on purpose, so kids can't do it.", 28, QUIET, lines = 2, center = true)
            }
        }
    }
}

/** The recovery code, shown once. It can't be shown again, only replaced. */
@Composable
fun RecoveryCodeScreen(code: String, onDone: () -> Unit) {
    val ok = remember { FocusRequester() }
    RequestInitialFocus(ok)
    BackHandler { } // read it before leaving: it isn't shown again
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 150.u).width(1300.u),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.u),
        ) {
            Headline("Your recovery code", size = 72)
            Words("If a caretaker PIN is ever forgotten, this code sets a new one. Write it down or take a photo, and keep it away from the kids.", 30, QUIET, lines = 2, center = true)
            Spacer(Modifier.height(20.u))
            NeonText(code.chunked(4).joinToString("  "), CODE, 120.us)
            Spacer(Modifier.height(20.u))
            Words("Screen Porch shows it only this once.", 28, QUIET)
            Spacer(Modifier.height(16.u))
            Pill("I've saved it", fr = ok, onClick = onDone)
        }
    }
}
