package app.screenporch.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.screenporch.tv.data.Family
import app.screenporch.tv.data.limitsHold
import app.screenporch.tv.data.possessive
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.Person
import app.screenporch.tv.data.PinFree
import app.screenporch.tv.data.TvApp

/**
 * Settings, on one page a caretaker can read from the couch: everyone in the household (OK opens
 * everything about that person), then the TV's own choices. Back leaves. Nothing here is a wizard:
 * every change is one press away from where it shows.
 */
@Composable
fun SettingsScreen(
    family: Family,
    tvReady: Boolean,
    keyStatus: String?,
    onPerson: (Person) -> Unit,
    onAdd: () -> Unit,
    onFolders: () -> Unit,
    onTv: () -> Unit,
    onSupport: () -> Unit,
    onHouseholdKey: (() -> Unit)?,
    onPinFree: () -> Unit = {},
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val first = remember { FocusRequester() }
    RequestInitialFocus(first)
    BackHandler { onBack() }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        // Scrolls as focus moves down, and ends a page margin above the bottom, so no row sits on the TV's edge.
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = PAGE_TOP.u, bottom = Gap.PAGE.u)) {
            Headline("Settings", modifier = Modifier.padding(start = PAGE_X.u))
            Spacer(Modifier.height(Gap.L.u))
            // Everyone, then a way to add someone. Room either side for a focused card to lift.
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(Gap.L.u),
                contentPadding = PaddingValues(horizontal = PAGE_X.u, vertical = Gap.M.u),
            ) {
                items(family.people, key = { it.id }) { p ->
                    val isFirst = family.people.firstOrNull()?.id == p.id
                    PersonCard(p, personSummary(family, p), if (isFirst) first else null) { onPerson(p) }
                }
                item {
                    FocusBox(PINK, Modifier.size(PERSON_CARD_W.u, PERSON_CARD_H.u), dashed = true, onClick = onAdd) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                            Words("+", 88, PINK, neonFace = true)
                            Words("Add person", Size.BODY, INK)
                        }
                    }
                }
            }
            Spacer(Modifier.height(Gap.L.u))
            Row(Modifier.padding(horizontal = PAGE_X.u), horizontalArrangement = Arrangement.spacedBy(Gap.XL.u)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                    SettingRow("Look", Themes.current.label, trailing = { LookDots() }, onClick = { Themes.next(ctx) })
                    val folders = family.layout == "folders"
                    SettingRow("Home screen", if (folders) "Folders" else "One grid", onClick = { family.chooseLayout(if (folders) "grid" else "folders") })
                    if (folders) {
                        val shown = Folder.entries.count { it.key !in family.hidden }
                        SettingRow("Folders", "$shown of ${Folder.entries.size} shown", onClick = onFolders)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                    SettingRow("TV permissions", if (tvReady) "All set" else "Needs attention", valueInk = if (tvReady) QUIET else PINK, onClick = onTv)
                    if (family.people.any { family.hasPin(it.id) }) SettingRow("PIN-free hours", pinFreeText(family.pinFree, ctx), onClick = onPinFree)
                    SettingRow("Help and support", onClick = onSupport)
                    if (onHouseholdKey != null) SettingRow("Household Key", keyStatus, onClick = onHouseholdKey)
                }
            }
        }
    }
}

private const val PERSON_CARD_W = 260
private const val PERSON_CARD_H = 300

/** "Every app", "Caretaker", "4 apps · 45 min". */
private fun personSummary(family: Family, p: Person): String = when {
    family.isCaretaker(p) -> "Caretaker"
    p.allApps -> "Every app"
    p.needsGrownUp -> "${appCount(p.apps.size)} · ${lengthText(p.sessionMin)}"
    else -> appCount(p.apps.size)
}

@Composable
private fun PersonCard(p: Person, summary: String, fr: FocusRequester?, onClick: () -> Unit) {
    FocusBox(Color(p.neon), Modifier.size(PERSON_CARD_W.u, PERSON_CARD_H.u), fr = fr, onClick = onClick) { f ->
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
            Avatar(p, 128.u, if (f) 1f else .7f)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Words(p.name, Size.LARGE, INK, neonFace = true)
                Words(summary, Size.CAPTION, QUIET)
            }
        }
    }
}

/** Which of the looks is on: one mark per look, the current one filled. */
@Composable
private fun LookDots() {
    val current = Themes.current.key
    Row(horizontalArrangement = Arrangement.spacedBy(Gap.XS.u), verticalAlignment = Alignment.CenterVertically) {
        Themes.all.forEach { t ->
            Box(Modifier.size(12.u).clip(CircleShape).background(if (t.key == current) INK else INK.copy(alpha = .25f)))
        }
    }
}

/**
 * Everything about one person on one page: name and picture, PIN, which apps, and whether a caretaker
 * starts their time and for how long. Changes save as they're made. [householdOpen] false: this TV is a
 * free home screen, so PINs and app lists ask for the Household Key first ([onNeedKey]).
 */
@Composable
fun PersonSettingsScreen(
    family: Family,
    p: Person,
    apps: List<TvApp>?,
    householdOpen: Boolean,
    onEdit: () -> Unit,
    onPin: () -> Unit,
    onRemove: (() -> Unit)?,
    onNeedKey: () -> Unit,
    onBack: () -> Unit,
) {
    val c = Color(p.neon)
    val first = remember(p.id) { FocusRequester() }
    RequestInitialFocus(first, p.id)
    BackHandler { onBack() }
    fun save(q: Person) = family.upsert(q)
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Row(Modifier.padding(start = PAGE_X.u, top = PAGE_TOP.u), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap.M.u)) {
            Avatar(p, 96.u)
            Headline(p.name, c)
        }
        Row(
            Modifier.fillMaxSize().padding(start = PAGE_X.u, end = PAGE_X.u, top = 290.u, bottom = Gap.XXL.u),
            horizontalArrangement = Arrangement.spacedBy(Gap.XL.u),
        ) {
            Column(Modifier.width(680.u), verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                SettingRow("Name, picture and colour", color = c, fr = first, onClick = onEdit)
                SettingRow(
                    "PIN", if (family.hasPin(p.id)) "On" else "Off", color = c,
                    hint = if (p.allApps) "A caretaker's PIN starts other people's time" else null,
                    onClick = { if (householdOpen) onPin() else onNeedKey() },
                )
                // Limits need a caretaker's PIN behind them, so the last one can't be turned into a kid.
                var refused by remember(p.id) { mutableStateOf(false) }
                val flipped = p.copy(allApps = !p.allApps)
                val holds = limitsHold(family.people.map { if (it.id == p.id) flipped else it }, family::hasPin)
                SettingRow("Every app", color = c, hint = if (refused && !holds) "First give another caretaker a PIN" else null, trailing = { Switch(p.allApps, c) }, onClick = {
                    if (p.allApps && !householdOpen) onNeedKey() else if (holds) save(flipped) else refused = true
                })
                if (p.restricted) {
                    SettingRow("Needs a caretaker to start", color = c, trailing = { Switch(p.needsGrownUp, c) }, onClick = { save(p.copy(needsGrownUp = !p.needsGrownUp)) })
                    if (p.needsGrownUp) LengthRow("How long they can watch", p.sessionMin, c, onChange = { save(p.copy(sessionMin = it)) })
                }
                if (onRemove != null) RemoveRow(p.name, onRemove.takeIf { limitsHold(family.people.filter { it.id != p.id }, family::hasPin) })
            }
            // What they can open, beside the switches that decide it.
            val panelShape = themedCorners(PANEL_CORNER)
            Column(Modifier.weight(1f).fillMaxHeight().clip(panelShape).background(PANEL).padding(Gap.L.u)) {
                if (p.allApps) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                            Words("${p.name} can open every app", Size.LEAD, INK, center = true)
                            Words("Including Settings and the Play Store. Turn off Every app to choose.", Size.BODY, QUIET, center = true, lines = 2)
                        }
                    }
                } else {
                    Words(if (p.apps.isEmpty()) "Choose what ${p.name} can open" else "${p.name} can open ${appCount(p.apps.size)}", Size.BODY, INK)
                    Spacer(Modifier.height(Gap.M.u))
                    LazyVerticalGrid(
                        GridCells.Fixed(4),
                        contentPadding = PaddingValues(Gap.S.u),
                        horizontalArrangement = Arrangement.spacedBy(Gap.M.u),
                        verticalArrangement = Arrangement.spacedBy(Gap.M.u),
                    ) {
                        items(apps.orEmpty(), key = { it.pkg }) { app ->
                            val on = app.pkg in p.apps
                            AppChip(app, c, on = on) { save(p.copy(apps = if (on) p.apps - app.pkg else p.apps + app.pkg)) }
                        }
                    }
                }
            }
        }
    }
}

/** Removing someone asks twice, in place: the second OK is the one that counts. [onRemove] null: they hold the only caretaker PIN. */
@Composable
private fun RemoveRow(name: String, onRemove: (() -> Unit)?) {
    var armed by remember { mutableStateOf(false) }
    SettingRow(
        if (armed && onRemove != null) "Press OK again to remove $name" else "Remove $name",
        modifier = Modifier.onFocusChanged { if (!it.isFocused) armed = false }.semantics {
            contentDescription = if (armed && onRemove == null) "Can't remove $name. First give another caretaker a PIN" else if (armed) "Press OK again to remove $name, with their PIN and app list" else "Remove $name"
        },
        hint = if (!armed) null else if (onRemove == null) "First give another caretaker a PIN" else "Their PIN and app list go too",
        onClick = { if (armed) onRemove?.invoke() else armed = true },
    )
}

/** A person's PIN from Settings: change it or remove it, or set one if there's none. */
@Composable
fun PersonPinScreen(family: Family, p: Person, onSet: () -> Unit, onBack: () -> Unit) {
    val c = Color(p.neon)
    var has by remember(p.id) { mutableStateOf(family.hasPin(p.id)) }
    var changing by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Column(Modifier.fillMaxWidth().padding(top = PAGE_TOP.u), horizontalAlignment = Alignment.CenterHorizontally) {
            if (has && !changing) {
                val keep = remember { FocusRequester() }
                RequestInitialFocus(keep)
                BackHandler { onBack() }
                Headline("${p.name.possessive} PIN", c)
                Spacer(Modifier.height(Gap.M.u))
                val removable = limitsHold(family.people) { it != p.id && family.hasPin(it) }
                Words(if (!removable) "It's the only caretaker PIN, and app limits need one. You can change it." else if (p.allApps) "It opens ${p.name.possessive} profile and starts other people's time." else "It keeps others out of ${p.name.possessive} profile.", Size.BODY, QUIET)
                Spacer(Modifier.height(Gap.XL.u))
                Row(horizontalArrangement = Arrangement.spacedBy(Gap.L.u)) {
                    Pill("Change PIN", fr = keep, onClick = { changing = true })
                    if (removable) Pill("Remove PIN", color = QUIET, strong = false) { family.clearPin(p.id); has = false; onBack() }
                }
            } else {
                PinPad(
                    title = if (has) "New PIN for ${p.name}" else "A PIN for ${p.name}",
                    color = c,
                    mode = PinMode.Create { family.setPin(p.id, it) },
                    onSuccess = onSet,
                    onCancel = { if (changing) changing = false else onBack() },
                )
            }
        }
    }
}

/** "Off", or "9:00 pm to 6:00 am". */
internal fun pinFreeText(w: PinFree?, ctx: android.content.Context): String {
    if (w == null || !w.on) return "Off"
    val h24 = android.text.format.DateFormat.is24HourFormat(ctx)
    return "${PinFree.clock(w.from, h24)} to ${PinFree.clock(w.to, h24)}"
}

/**
 * PIN-free hours: after the kids' bedtime viewing can skip the PIN.
 * One switch, then the two times (OK, then up and down, half an hour at a time).
 */
@Composable
fun PinFreeScreen(family: Family, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val h24 = remember { android.text.format.DateFormat.is24HourFormat(ctx) }
    val first = remember { FocusRequester() }
    RequestInitialFocus(first)
    BackHandler { onBack() }
    val w = family.pinFree ?: PinFree.STARTING
    val c = Themes.current.grownUp
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Column(Modifier.fillMaxSize().padding(start = PAGE_X.u, end = PAGE_X.u, top = PAGE_TOP.u)) {
            Headline("PIN-free hours")
            Spacer(Modifier.height(Gap.S.u))
            Words(
                "Watching and Android Settings skip PINs.\nHousehold settings and recovery still need a caretaker PIN.",
                Size.BODY, QUIET, Modifier.width(1200.u), lines = 3,
            )
            Spacer(Modifier.height(Gap.XL.u))
            Column(Modifier.width(820.u), verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                SettingRow("PIN-free hours", color = c, fr = first, trailing = { Switch(w.on, c) }, onClick = { family.savePinFree(w.copy(on = !w.on)) })
                if (w.on) {
                    StepRow("Starts", PinFree.clock(w.from, h24), c, "Up for later, down for earlier") { d -> family.savePinFree(w.copy(from = PinFree.nudge(w.from, d))) }
                    StepRow("Ends", PinFree.clock(w.to, h24), c, "Up for later, down for earlier") { d -> family.savePinFree(w.copy(to = PinFree.nudge(w.to, d))) }
                    if (w.from == w.to) {
                        Spacer(Modifier.height(Gap.S.u))
                        Words("Choose two different times.", Size.BODY, PINK, Modifier.padding(start = Gap.L.u))
                    }
                }
            }
        }
    }
}
