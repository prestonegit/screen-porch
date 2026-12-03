package app.screenporch.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester

/**
 * The free days are over (or someone wants a second profile after them). A caretaker chooses:
 * get the Household Key on Google Play, or go down to one profile, which is free. Nothing about
 * the house rules changes while this is up. [onNotNow] is only offered when there's no household
 * to keep, so a family can't wave it away forever.
 */
@Composable
fun KeepHousehold(
    keepName: String?,
    household: Boolean,
    onGetKey: () -> Unit,
    onKeepOnly: () -> Unit,
    onNotNow: (() -> Unit)?,
) {
    var confirming by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    RequestInitialFocus(first, confirming)
    BackHandler {
        when {
            confirming -> confirming = false
            onNotNow != null -> onNotNow()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scrim()
        if (confirming && keepName != null) {
            Column(
                Modifier.align(Alignment.Center).width(1240.u).clip(RoundedCornerShape(32.u)).background(PANEL)
                    .border(2.u, INK.copy(alpha = .15f), RoundedCornerShape(32.u)).padding(56.u),
                verticalArrangement = Arrangement.spacedBy(22.u),
            ) {
                Words("Keep only $keepName?", 52, INK, neonFace = true)
                Words("Everyone else on this TV is removed, with their PINs and app lists. $keepName can open every app.", 30, QUIET, lines = 2)
                Words("You can add people again any time with the Household Key.", 30, QUIET)
                Spacer(Modifier.height(10.u))
                Row(horizontalArrangement = Arrangement.spacedBy(28.u)) {
                    Pill("Go back", fr = first, onClick = { confirming = false })
                    Pill("Keep only $keepName", color = QUIET, strong = false, onClick = onKeepOnly)
                }
            }
            return@Box
        }
        Column(Modifier.fillMaxSize().padding(start = 160.u, top = 130.u, end = 160.u), verticalArrangement = Arrangement.spacedBy(20.u)) {
            Headline(if (household) "Keep your household on Screen Porch" else "Add more people to this TV", size = 76)
            Words(
                if (household) "Profiles, PINs and timed sessions were free for 30 days. To keep them, get the Screen Porch Household Key: one purchase on Google Play, no subscription."
                else "Profiles for everyone, PINs and timed sessions come with the Screen Porch Household Key: one purchase on Google Play, no subscription.",
                32, INK, lines = 2,
            )
            if (household) Words("Until you choose, everyone's house rules stay exactly as they are.", 30, QUIET)
            Spacer(Modifier.height(16.u))
            Row(horizontalArrangement = Arrangement.spacedBy(28.u)) {
                Pill("Get the Household Key", fr = first, onClick = onGetKey)
                when {
                    household && keepName != null -> Pill("Switch to one profile (free)", color = QUIET, strong = false, onClick = { confirming = true })
                    onNotNow != null -> Pill("Not now", color = QUIET, strong = false, onClick = onNotNow)
                }
            }
            Spacer(Modifier.height(36.u))
            Column(
                Modifier.width(1400.u).clip(RoundedCornerShape(28.u)).background(PANEL).padding(40.u),
                verticalArrangement = Arrangement.spacedBy(14.u),
            ) {
                Words("Why is the unlock a separate app?", 34, INK, neonFace = true)
                Words(
                    "Paying inside an app needs Google's payment code, which connects to the internet and sends data to Google. Screen Porch never connects to the internet. So the unlock is its own app on Google Play: Screen Porch Household Key.",
                    28, QUIET, lines = 3,
                )
                Words("Buy it once. Install it on any TV signed into your Google account, at no extra cost, and Screen Porch there unlocks too.", 28, QUIET, lines = 2)
            }
        }
    }
}
