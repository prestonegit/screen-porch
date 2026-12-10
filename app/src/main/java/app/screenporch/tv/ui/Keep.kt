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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import app.screenporch.tv.data.Plan
import app.screenporch.tv.data.Standing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the Household Key screen says, for where the household stands. */
data class KeepWords(val title: String, val body: String, val aside: String?)

/**
 * The Household Key screen. After the free month (or when someone wants a household feature after it)
 * a caretaker chooses: get the key on Google Play (here or from their phone), or go down to the free
 * home screen. Nothing about the house rules changes while this is up. [onLater] is "Remind me
 * tomorrow" in the week to choose and "Not now" when nobody has to choose yet; once the days to
 * choose are over it's null, so a family can't wave it away forever.
 */
@Composable
fun KeepHousehold(
    words: KeepWords,
    recap: String?,
    onGetKey: () -> Unit,
    onGoFree: (() -> Unit)?,
    laterLabel: String?,
    onLater: (() -> Unit)?,
) {
    var confirming by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    RequestInitialFocus(first, confirming)
    BackHandler {
        when {
            confirming -> confirming = false
            onLater != null -> onLater()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scrim()
        if (confirming && onGoFree != null) {
            Column(
                Modifier.align(Alignment.Center).width(1240.u).clip(RoundedCornerShape(32.u)).background(PANEL)
                    .border(2.u, INK.copy(alpha = .15f), RoundedCornerShape(32.u)).padding(Gap.XXL.u),
                verticalArrangement = Arrangement.spacedBy(Gap.M.u),
            ) {
                Words("Switch to the free home screen?", Size.HEADING, INK, neonFace = true, lines = 2)
                Words("Profiles, PINs, app limits and screen time turn off, and everyone's PINs and app lists are removed. Every app opens for whoever is watching.", Size.BODY, QUIET, lines = 3)
                Words("You can set up your household again any time with the Household Key.", Size.BODY, QUIET, lines = 2)
                Spacer(Modifier.height(Gap.S.u))
                Row(horizontalArrangement = Arrangement.spacedBy(Gap.L.u)) {
                    Pill("Go back", fr = first, onClick = { confirming = false })
                    Pill("Switch to free", color = QUIET, strong = false, onClick = onGoFree)
                }
            }
            return@Box
        }
        Row(
            Modifier.fillMaxSize().padding(start = PAGE_X.u, top = PAGE_TOP.u, end = PAGE_X.u),
            horizontalArrangement = Arrangement.spacedBy(Gap.XL.u),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Gap.M.u)) {
                Headline(words.title)
                // Their own numbers first: what the house rules have been doing for them.
                if (recap != null) Words(recap, Size.LEAD, INK, lines = 3)
                Words(listOfNotNull(words.body, words.aside).joinToString(" "), Size.BODY, if (recap != null) QUIET else INK, lines = 4)
                Spacer(Modifier.height(Gap.S.u))
                Row(horizontalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                    Pill("Get the Household Key", fr = first, onClick = onGetKey)
                    if (laterLabel != null && onLater != null) Pill(laterLabel, color = QUIET, strong = false, onClick = onLater)
                    if (onGoFree != null) Pill("Free version", color = QUIET, strong = false, onClick = { confirming = true })
                }
                Spacer(Modifier.height(Gap.XS.u))
                Column {
                    Words("The key is its own small app, so Screen Porch never goes online.", Size.CAPTION, QUIET, lines = 2)
                    Words("One purchase covers every TV on your Google account.", Size.CAPTION, QUIET, lines = 2)
                }
            }
            // Paying is easier on a phone than with a remote: the QR code is built on the TV, offline.
            Column(Modifier.width(320.u), verticalArrangement = Arrangement.spacedBy(Gap.M.u)) {
                val matrix = remember { encodeQrMatrix(Plan.KEY_WEB_URL) }
                QrCard(matrix, Modifier.size(320.u))
                Words("Or scan to buy it on your phone, then choose this TV.", Size.CAPTION, QUIET, lines = 3)
            }
        }
    }
}

/** A quiet line about the free month on a soft card, so it reads over any sky or rooftop. */
@Composable
internal fun FreeMonthNote(text: String, modifier: Modifier = Modifier) {
    val shape = themedCorners(24)
    Words(text, Size.CAPTION, INK, modifier.widthIn(max = 1240.u).clip(shape).background(PANEL).padding(horizontal = Gap.L.u, vertical = Gap.S.u), center = true, lines = 3)
}

private val dayFormat = DateTimeFormatter.ofPattern("MMMM d", Locale.getDefault())
private fun day(ms: Long, zone: ZoneId) = dayFormat.format(Instant.ofEpochMilli(ms).atZone(zone))
private fun days(n: Int) = if (n == 1) "1 more day" else "$n more days"

/** "Maya", "Maya and Leo", "Maya, Leo and Sam". */
internal fun andList(items: List<String>): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> items.dropLast(1).joinToString(", ") + " and " + items.last()
}

/** What the house rules have done so far, in the household's own numbers; null when there's nothing yet. */
internal fun recapLine(names: List<String>, sessions: Int, onTime: Int, blocked: Int): String? {
    val parts = buildList {
        if (sessions > 0) {
            add((if (sessions == 1) "timed 1 session" else "timed $sessions sessions") + (if (names.isNotEmpty()) " for ${andList(names)}" else ""))
            if (onTime > 0) add("ended ${if (onTime == sessions) (if (sessions == 1) "it" else "every one") else "$onTime"} on time")
        }
        if (blocked > 0) add(if (blocked == 1) "stopped 1 app that wasn't on someone's list" else "stopped $blocked apps that weren't on someone's list")
    }
    if (parts.isEmpty()) return null
    return "So far, Screen Porch has ${andList(parts)}."
}

private const val FREE_LINE = "Screen Porch is free as a simple home screen. The Household Key adds profiles, PINs, app limits and screen time."

/**
 * The quiet line about the free month on "who's watching?" and (with [settings]) in Settings; null when
 * there's nothing to say. [household]: profiles, PINs or app limits are in use.
 */
internal fun freeMonthNote(standing: Standing, household: Boolean, trialEndsAt: Long, chooseBy: Long, now: Long, zone: ZoneId, settings: Boolean): String? = when (standing) {
    Standing.KEY -> null
    Standing.TRIAL -> when {
        !settings -> null
        household -> "Your household is free until ${day(trialEndsAt, zone)}."
        else -> "Profiles, PINs and screen time are free until ${day(trialEndsAt, zone)}."
    }
    Standing.ENDING -> when {
        household -> "Your household is free for ${days(Plan.daysLeft(trialEndsAt, now))}."
        settings -> "Profiles, PINs and screen time are free for ${days(Plan.daysLeft(trialEndsAt, now))}."
        else -> null
    }
    Standing.GRACE -> when {
        household -> "Your free month is over. Choose by ${day(chooseBy, zone)}."
        settings -> FREE_LINE
        else -> null
    }
    Standing.OVER -> if (settings && !household) FREE_LINE else null
}

/** The Household Key line's value in Settings: where things stand, in a few words. Null when the key is in. */
internal fun keyStatus(standing: Standing, household: Boolean, trialEndsAt: Long, chooseBy: Long, now: Long, zone: ZoneId): String? = when (standing) {
    Standing.KEY -> null
    Standing.TRIAL -> "Free until ${day(trialEndsAt, zone)}"
    Standing.ENDING -> "Free for ${days(Plan.daysLeft(trialEndsAt, now))}"
    Standing.GRACE -> if (household) "Choose by ${day(chooseBy, zone)}" else "Free version"
    Standing.OVER -> if (household) "Needed for profiles" else "Free version"
}

/** Under "Set up a household" on the first screen: how it's free, if it isn't already unlocked. */
internal fun welcomeHouseholdNote(standing: Standing, trialEndsAt: Long, zone: ZoneId): String? = when (standing) {
    Standing.KEY -> null
    Standing.TRIAL, Standing.ENDING -> "Free until ${day(trialEndsAt, zone)}"
    Standing.GRACE, Standing.OVER -> "With the Household Key"
}

/** Said while setting up a new TV, so the free month's end is never a surprise. */
internal fun setupNote(trialEndsAt: Long, zone: ZoneId) =
    "Profiles, PINs, app limits and screen time are free until ${day(trialEndsAt, zone)}. After that, Screen Porch stays free as a simple home screen, or the Household Key keeps everything: one purchase, no subscription."

/** [household]: profiles, PINs or app limits are in use, so there's something to keep. */
internal fun keepWords(standing: Standing, household: Boolean, trialEndsAt: Long, chooseBy: Long, zone: ZoneId): KeepWords {
    val price = "one purchase on Google Play, no subscription"
    val keep = "To keep profiles, PINs, app limits and screen time, get the Screen Porch Household Key: $price."
    return when {
        !household -> KeepWords(
            "The Household Key",
            "Profiles, PINs, app limits, timed sessions and screen time come with the Screen Porch Household Key: $price.",
            if (Plan.mayStart(standing)) "They're free to try until ${day(trialEndsAt, zone)}." else null,
        )
        standing == Standing.GRACE -> KeepWords("Your free month is over", keep, "Everything keeps working until ${day(chooseBy, zone)}.")
        standing == Standing.OVER -> KeepWords(
            "Keep your household",
            "Your free month ended on ${day(trialEndsAt, zone)}. $keep",
            "Until you choose, everyone's house rules stay exactly as they are.",
        )
        else -> KeepWords(
            "Keep your household",
            "Your household is free until ${day(trialEndsAt, zone)}. Get the Screen Porch Household Key whenever you're ready: $price.",
            null,
        )
    }
}
