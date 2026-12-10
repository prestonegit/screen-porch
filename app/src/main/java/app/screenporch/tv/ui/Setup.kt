package app.screenporch.tv.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import app.screenporch.tv.HomeGuard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import app.screenporch.tv.data.Family
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.PERSON_COLORS
import app.screenporch.tv.data.Person
import app.screenporch.tv.data.ScreenTime
import app.screenporch.tv.data.TvApp
import app.screenporch.tv.data.AppRepo
import app.screenporch.tv.data.Diag
import app.screenporch.tv.data.folderOf
import app.screenporch.tv.sky.LocalSky

private val TEAL get() = Themes.current.second
private val AMBER get() = Themes.current.grownUp

/** Darkens the top of the sky so words stay readable over it. */
@Composable
fun Scrim() {
    val c = Themes.current.scrim
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to c, .7f to c.copy(alpha = c.alpha * .55f), 1f to Color.Transparent)))
}

/* ---------------------------------------------------------------- welcome */

@Composable
/**
 * The first screen: a household (profiles, PINs, app limits and screen time; [householdNote] says how
 * it's free) or just a home screen (every app, free for good), which skips everything about people.
 */
fun WelcomeScreen(householdNote: String?, onHousehold: () -> Unit, onHomeOnly: () -> Unit) {
    val go = remember { FocusRequester() }
    RequestInitialFocus(go)
    BackHandler { }
    val sky = LocalSky.current
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Column(Modifier.align(Alignment.TopCenter).padding(top = PAGE_TOP.u), horizontalAlignment = Alignment.CenterHorizontally) {
            NeonText("Screen Porch", PINK, displaySize(150).us, daylit = sky.look.daylit)
            Spacer(Modifier.height(Gap.L.u))
            Words("A calmer home screen for everyone who watches this TV.", Size.LARGE, INK)
            Spacer(Modifier.height(Gap.S.u))
            // Privacy in one plain line under the promise, not a card fighting the town for the corner
            // (and above the choices, so it never lands on the rooftops).
            Words("No ads, no account. Your family's details stay on this TV.", Size.BODY, QUIET)
            Spacer(Modifier.height(Gap.XL.u))
            Row(horizontalArrangement = Arrangement.spacedBy(Gap.XXL.u)) {
                WelcomeChoice(PINK, "Set up a household", "Profiles, PINs, app limits and screen time", householdNote, go, onHousehold)
                WelcomeChoice(QUIET, "Just a home screen", "Every app, in folders or a grid", "Free, always", null, onHomeOnly)
            }
        }
    }
}

@Composable
private fun WelcomeChoice(color: Color, title: String, what: String, note: String?, fr: FocusRequester?, onClick: () -> Unit) =
    FocusBox(color, Modifier.size(620.u, 280.u), fr = fr, onClick = onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
            Words(title, displaySize(46), INK, neonFace = true)
            Words(what, Size.BODY, QUIET, center = true, lines = 2)
            if (note != null) Words(note, Size.BODY, INK, bold = true)
        }
    }

/* ---------------------------------------------------------------- people */

@Composable
fun PeopleStep(
    family: Family,
    onEdit: (Person) -> Unit,
    onAdd: () -> Unit,
    onNext: () -> Unit,
    freeNote: String? = null,
) {
    LaunchedEffect(Unit) { if (family.people.isEmpty()) family.upsert(family.newPerson()) }
    val first = remember { FocusRequester() }
    RequestInitialFocus(first, family.people.isNotEmpty())
    BackHandler { }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        StepBar(1, "People")
        Column(Modifier.fillMaxWidth().padding(top = PAGE_TOP.u), horizontalAlignment = Alignment.CenterHorizontally) {
            Headline("Who uses this TV?")
            Spacer(Modifier.height(Gap.S.u))
            Words("Add everyone who watches. Next you'll choose what each person can open.", Size.BODY, QUIET)
            Spacer(Modifier.height(Gap.XL.u))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Gap.L.u), contentPadding = PaddingValues(horizontal = PAGE_X.u, vertical = Gap.M.u)) {
                items(family.people, key = { it.id }) { p ->
                    val isFirst = family.people.firstOrNull()?.id == p.id
                    FocusBox(Color(p.neon), Modifier.size(280.u, 320.u), fr = if (isFirst) first else null, onClick = { onEdit(p) }) { f ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                            Avatar(p, 140.u, if (f) 1f else .7f)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Words(p.name, Size.LARGE, INK, neonFace = true)
                                Words(if (p.allApps) "Every app" else "Chosen apps", Size.CAPTION, QUIET)
                            }
                        }
                    }
                }
                item {
                    FocusBox(PINK, Modifier.size(280.u, 320.u), dashed = true, onClick = onAdd) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                            Words("+", 88, PINK, neonFace = true)
                            Words("Add person", Size.BODY, INK)
                        }
                    }
                }
            }
            Spacer(Modifier.height(Gap.L.u))
            Pill("Continue", onClick = onNext)
            // Where the free month stands, said before anyone has to choose.
            if (freeNote != null) {
                Spacer(Modifier.height(Gap.L.u))
                FreeMonthNote(freeNote)
            }
        }
    }
}

@Composable
fun EditPersonScreen(family: Family, draft: Person, isNew: Boolean, inSetup: Boolean = true, onDone: () -> Unit) {
    var name by remember { mutableStateOf(draft.name) }
    var avatar by remember { mutableIntStateOf(draft.avatar) }
    var color by remember { mutableIntStateOf(draft.color) }
    var typing by remember { mutableStateOf(false) }
    val nameFr = remember { FocusRequester() }
    val fieldFr = remember { FocusRequester() }
    // The keyboard only opens when you press OK on the name, never just by moving past it.
    LaunchedEffect(typing) {
        withFrameNanos { }
        if (typing) runCatching { fieldFr.requestFocus() } else runCatching { nameFr.requestFocus() }
    }
    BackHandler { if (typing) typing = false else onDone() }
    val preview = draft.copy(name = name.ifBlank { draft.name }, avatar = avatar, color = color)
    val c = Color(preview.neon)

    Box(Modifier.fillMaxSize()) {
        Scrim()
        if (inSetup) StepBar(1, "People")
        Column(Modifier.padding(start = PAGE_X.u, top = PAGE_TOP.u).width(1080.u), verticalArrangement = Arrangement.spacedBy(Gap.M.u)) {
            Headline(if (isNew) "Add a person" else "Edit ${draft.name}")
            Spacer(Modifier.height(Gap.S.u))
            Words(label("Name"), Size.CAPTION, QUIET)
            if (typing) {
                BasicTextField(
                    value = name,
                    onValueChange = { name = it.take(20) },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = Themes.current.display, fontSize = 48.us, color = INK),
                    cursorBrush = SolidColor(PINK),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { typing = false }),
                    modifier = Modifier.fillMaxWidth().focusRequester(fieldFr)
                        .clip(RoundedCornerShape(20.u)).background(PANEL).border(3.u, PINK, RoundedCornerShape(20.u))
                        .padding(horizontal = 28.u, vertical = 18.u),
                )
            } else {
                FocusBox(PINK, Modifier.fillMaxWidth(), fr = nameFr, shape = RoundedCornerShape(20.u), onClick = { typing = true }) {
                    Words(name.ifBlank { draft.name }, 48, INK, Modifier.fillMaxWidth().padding(horizontal = 28.u, vertical = 18.u), neonFace = true)
                }
            }
            Spacer(Modifier.height(Gap.S.u))
            Words(label("Picture"), Size.CAPTION, QUIET)
            Row(horizontalArrangement = Arrangement.spacedBy(Gap.M.u)) {
                Themes.current.icons.avatars.indices.forEach { i ->
                    FocusBox(c, Modifier.semantics { contentDescription = "Avatar ${i + 1}" }.size(112.u), selected = i == avatar, shape = RoundedCornerShape(999.u), onClick = { avatar = i }) {
                        Avatar(preview.copy(avatar = i), 100.u, if (i == avatar) 1f else .55f)
                    }
                }
            }
            Spacer(Modifier.height(Gap.S.u))
            Words(label("Colour"), Size.CAPTION, QUIET)
            Row(horizontalArrangement = Arrangement.spacedBy(Gap.M.u)) {
                PERSON_COLORS.indices.forEach { i ->
                    val pc = Color(PERSON_COLORS[i])
                    FocusBox(pc, Modifier.semantics { contentDescription = "Color ${i + 1}" }.size(72.u), selected = i == color, shape = RoundedCornerShape(999.u), onClick = { color = i }) {
                        Box(Modifier.size(48.u).clip(CircleShape).background(pc))
                    }
                }
            }
        }
        Column(Modifier.align(Alignment.TopEnd).padding(top = 290.u, end = 160.u), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.M.u)) {
            Avatar(preview, 220.u)
            NeonText(preview.name, c, displaySize(56).us, daylit = LocalSky.current.look.daylit)
            Spacer(Modifier.height(Gap.M.u))
            Pill(if (isNew) "Add ${preview.name}" else "Save", color = PINK) {
                family.upsert(preview)
                onDone()
            }
            // In Settings, removing someone lives on their own page.
            if (inSetup && !isNew && family.people.size > 1) {
                Pill("Remove ${draft.name}", color = QUIET, strong = false) { family.remove(draft.id); onDone() }
            }
        }
    }
}

/* ---------------------------------------------------------------- PINs */

@Composable
fun PinStep(family: Family, index: Int, onNext: () -> Unit, onBack: () -> Unit) {
    val p = family.people.getOrNull(index) ?: run { LaunchedEffect(Unit) { onNext() }; return }
    val c = Color(p.neon)
    var has by remember(p.id) { mutableStateOf(family.hasPin(p.id)) }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        StepBar(2, "PINs")
        Column(Modifier.fillMaxWidth().padding(top = PAGE_TOP.u), horizontalAlignment = Alignment.CenterHorizontally) {
            if (has) {
                val keep = remember { FocusRequester() }
                RequestInitialFocus(keep)
                BackHandler { onBack() }
                Headline("${p.name} has a PIN", c)
                Spacer(Modifier.height(Gap.XL.u))
                Row(horizontalArrangement = Arrangement.spacedBy(Gap.L.u)) {
                    Pill("Keep it", fr = keep, onClick = onNext)
                    Pill("Remove it", color = QUIET, strong = false) { family.clearPin(p.id); has = false }
                }
            } else {
                Words(
                    if (p.allApps) "Optional. A PIN keeps others out of ${p.name}'s profile and lets ${p.name} start or extend someone else's session."
                    else "Optional. A PIN keeps others out of ${p.name}'s profile.",
                    Size.BODY, QUIET,
                )
                Spacer(Modifier.height(Gap.M.u))
                PinPad(
                    title = "A PIN for ${p.name}?",
                    color = c,
                    mode = PinMode.Create { family.setPin(p.id, it) },
                    onSuccess = onNext,
                    onCancel = onBack,
                )
                Spacer(Modifier.height(Gap.M.u))
                Pill("Skip, no PIN", color = QUIET, strong = false, onClick = onNext)
            }
        }
    }
}

/* ---------------------------------------------------------------- layout */

@Composable
fun LayoutStep(family: Family, onBack: (() -> Unit)? = null, onNext: (String) -> Unit) {
    val first = remember { FocusRequester() }
    RequestInitialFocus(first)
    BackHandler { onBack?.invoke() }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        StepBar(3, "Layout")
        Column(Modifier.fillMaxWidth().padding(top = PAGE_TOP.u), horizontalAlignment = Alignment.CenterHorizontally) {
            Headline("Folders or one grid?")
            Spacer(Modifier.height(Gap.S.u))
            Words("You can switch any time in Settings.", Size.BODY, QUIET)
            Spacer(Modifier.height(Gap.XXL.u))
            Row(horizontalArrangement = Arrangement.spacedBy(Gap.XXL.u)) {
                FocusBox(PINK, Modifier.size(640.u, 440.u), fr = first, selected = family.layout == "folders", onClick = { family.chooseLayout("folders"); onNext("folders") }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.L.u)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Gap.M.u)) {
                            listOf(Folder.WATCH, Folder.GAMES, Folder.LISTEN).forEach { f ->
                                Box(Modifier.size(120.u).neon(rememberBaked(Themes.current.icons.folder(f), 120.u, Color(f.neon), LocalSky.current.look.daylit)) { 1f })
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Words("Folders", Size.HEADING, INK, neonFace = true)
                            Words("${Folder.WATCH.label}, ${Folder.GAMES.label}, ${Folder.LISTEN.label} and more", Size.CAPTION, QUIET)
                        }
                    }
                }
                FocusBox(QUIET, Modifier.size(640.u, 440.u), selected = family.layout == "grid", onClick = { family.chooseLayout("grid"); onNext("grid") }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.L.u)) {
                        Column(verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                            repeat(2) {
                                Row(horizontalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                                    repeat(5) { Box(Modifier.size(72.u, 44.u).clip(RoundedCornerShape(10.u)).background(QUIET.copy(alpha = .3f))) }
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Words("One grid", Size.HEADING, INK, neonFace = true)
                            Words("Every app together", Size.CAPTION, QUIET)
                        }
                    }
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- folders */

@Composable
fun FoldersStep(family: Family, apps: List<TvApp>?, onNext: () -> Unit, onGrid: (() -> Unit)?, onBack: (() -> Unit)? = null, inSetup: Boolean = true) {
    var current by remember { mutableStateOf(Folder.WATCH) }
    // The app being moved: OK on an app asks where it goes, one press to any folder.
    var moving by remember { mutableStateOf<TvApp?>(null) }
    val first = remember { FocusRequester() }
    RequestInitialFocus(first, moving == null)
    BackHandler { if (moving != null) moving = null else onBack?.invoke() }
    val byFolder = apps.orEmpty().groupBy { folderOf(it, family.moved) }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        if (inSetup) StepBar(4, "Folders")
        Column(Modifier.padding(start = PAGE_X.u, top = PAGE_TOP.u, end = PAGE_X.u)) {
            Headline(if (inSetup) "Your apps, grouped" else "Folders")
            Spacer(Modifier.height(Gap.S.u))
            Words("Turn off folders you don't need. Press OK on an app to move it.", Size.BODY, QUIET)
            Spacer(Modifier.height(Gap.L.u))
            Row(horizontalArrangement = Arrangement.spacedBy(Gap.XL.u)) {
                Column(Modifier.width(560.u), verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                    Folder.entries.forEachIndexed { i, f ->
                        val shown = f.key !in family.hidden
                        FocusBox(
                            Color(f.neon),
                            Modifier.fillMaxWidth().height(80.u).onFocusChanged { if (it.isFocused) current = f },
                            fr = if (i == 0) first else null,
                            selected = current == f,
                            shape = RoundedCornerShape(22.u),
                            onClick = { family.toggleHidden(f.key) },
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = Gap.L.u), verticalAlignment = Alignment.CenterVertically) {
                                Words(f.label, Size.LEAD, if (shown) Color(f.neon).forText else if (Themes.current.coloredText) INK.copy(alpha = .45f) else QUIET, Modifier.weight(1f), neonFace = true)
                                Words(appCount(byFolder[f]?.size ?: 0), Size.CAPTION, QUIET, Modifier.padding(end = Gap.M.u))
                                Switch(shown, Color(f.neon))
                            }
                        }
                    }
                }
                val appsPanelShape = themedCorners(28)
                Column(Modifier.weight(1f).height(576.u).clip(appsPanelShape).background(PANEL).padding(Gap.L.u)) {
                    Words(if (current.key in family.hidden) "${current.label} is turned off" else "In ${current.label}", Size.BODY, INK)
                    Spacer(Modifier.height(Gap.M.u))
                    LazyVerticalGrid(GridCells.Fixed(4), contentPadding = PaddingValues(Gap.XS.u), horizontalArrangement = Arrangement.spacedBy(Gap.M.u), verticalArrangement = Arrangement.spacedBy(Gap.M.u)) {
                        items(byFolder[current].orEmpty(), key = { it.pkg }) { app ->
                            AppChip(app, Color(current.neon), hint = "OK to move") { moving = app }
                        }
                    }
                }
            }
            Spacer(Modifier.height(Gap.L.u))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (onGrid != null) Arrangement.SpaceBetween else Arrangement.End) {
                if (onGrid != null) Pill("No folders, use one grid", color = QUIET, strong = false, onClick = onGrid)
                Pill(if (inSetup) "Looks good" else "Done", onClick = onNext)
            }
        }
        moving?.let { app ->
            MoveApp(app, from = folderOf(app, family.moved), onMove = { f -> family.move(app.pkg, f.key); current = f; moving = null })
        }
    }
}

/** "Move Netflix to…": every other folder, one press away. Back keeps it where it is. */
@Composable
private fun MoveApp(app: TvApp, from: Folder, onMove: (Folder) -> Unit) {
    val first = remember { FocusRequester() }
    RequestInitialFocus(first)
    val shape = themedCorners(32)
    Box(Modifier.fillMaxSize().background(Themes.current.scrim), contentAlignment = Alignment.Center) {
        Column(
            Modifier.clip(shape).background(PANEL).border(2.u, INK.copy(alpha = .15f), shape).padding(Gap.XL.u),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Gap.L.u),
        ) {
            Words("Move ${app.label} to", Size.HEADING, INK, neonFace = true)
            Row(horizontalArrangement = Arrangement.spacedBy(Gap.M.u)) {
                Folder.entries.filter { it != from }.forEachIndexed { i, f ->
                    Pill(f.label, color = Color(f.neon), strong = false, fr = if (i == 0) first else null) { onMove(f) }
                }
            }
        }
    }
}

/** An app as a small labelled tile. */
@Composable
fun AppChip(app: TvApp, color: Color, hint: String? = null, on: Boolean? = null, onClick: () -> Unit) {
    FocusBox(color, Modifier.fillMaxWidth().height(150.u), selected = on == true, shape = RoundedCornerShape(18.u), onClick = onClick) { f ->
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.XS.u)) {
            Box(Modifier.size(140.u, 64.u), contentAlignment = Alignment.Center) { AppArt(app, 56.u) }
            Words(
                when {
                    hint != null && f -> hint
                    else -> app.label
                },
                Size.CAPTION, if (on == false) INK.copy(alpha = .5f) else if (hint != null && f) color.forText else INK, Modifier.padding(horizontal = Gap.XS.u),
            )
        }
        // Chosen: a tick in the corner, so every chip keeps the same shape.
        if (on == true) CheckBadge(color, Modifier.align(Alignment.TopEnd).padding(Gap.S.u))
    }
}

/* ---------------------------------------------------------------- apps per person */

@Composable
fun PersonAppsStep(family: Family, index: Int, apps: List<TvApp>?, onNext: () -> Unit, onBack: () -> Unit) {
    val p = family.people.getOrNull(index) ?: run { LaunchedEffect(Unit) { onNext() }; return }
    val c = Color(p.neon)
    val first = remember(p.id) { FocusRequester() }
    RequestInitialFocus(first, p.id)
    BackHandler { onBack() }
    fun save(q: Person) = family.upsert(q)
    val nextName = family.people.getOrNull(index + 1)?.name

    Box(Modifier.fillMaxSize()) {
        Scrim()
        StepBar(5, "Apps for each person")
        Row(Modifier.padding(start = PAGE_X.u, top = PAGE_TOP.u), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap.M.u)) {
            Avatar(p, 96.u)
            Headline("What can ${p.name} open?", c)
        }
        // Same shape as a person's page in Settings: the switches on the left, their apps on the right.
        Row(
            Modifier.fillMaxSize().padding(start = PAGE_X.u, end = PAGE_X.u, top = 290.u, bottom = 176.u),
            horizontalArrangement = Arrangement.spacedBy(Gap.XL.u),
        ) {
            Column(Modifier.width(680.u), verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                SettingRow("Every app", color = c, fr = first, trailing = { Switch(p.allApps, c) }, onClick = { save(p.copy(allApps = !p.allApps)) })
                if (p.restricted) {
                    SettingRow("Needs a caretaker to start", color = c, trailing = { Switch(p.needsGrownUp, c) }, onClick = { save(p.copy(needsGrownUp = !p.needsGrownUp)) })
                    if (p.needsGrownUp) LengthRow("How long they can watch", p.sessionMin, c, onChange = { save(p.copy(sessionMin = it)) })
                }
            }
            val panelShape = themedCorners(28)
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
                    LazyVerticalGrid(GridCells.Fixed(4), contentPadding = PaddingValues(Gap.XS.u), horizontalArrangement = Arrangement.spacedBy(Gap.M.u), verticalArrangement = Arrangement.spacedBy(Gap.M.u)) {
                        items(apps.orEmpty(), key = { it.pkg }) { app ->
                            val on = app.pkg in p.apps
                            AppChip(app, c, on = on) { save(p.copy(apps = if (on) p.apps - app.pkg else p.apps + app.pkg)) }
                        }
                    }
                }
            }
        }
        Pill(
            if (nextName != null) "Next: $nextName" else "Continue",
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = PAGE_X.u, bottom = Gap.XXL.u),
            onClick = onNext,
        )
    }
}

/* ---------------------------------------------------------------- finish */

@Composable
fun FinishStep(repo: AppRepo, screenTime: ScreenTime, resumeTick: Int, askScreenTime: Boolean = true, doneLabel: String = "Back to TV", onBack: (() -> Unit)? = null, onDone: () -> Unit) {
    BackHandler { onBack?.invoke() }
    val ctx = LocalContext.current
    val guard by produceState(HomeGuard.ready(ctx), resumeTick) {
        while (true) { value = HomeGuard.ready(ctx); delay(1000) }
    }
    val needsGuard = Family.get(ctx).people.any { it.restricted }
    val usage = remember(resumeTick) { screenTime.allowed() }
    val home = remember(resumeTick) {
        ctx.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == ctx.packageName
    }
    var prevGuard by remember { mutableStateOf(guard) }
    var prevUsage by remember { mutableStateOf(usage) }
    var prevHome by remember { mutableStateOf(home) }
    LaunchedEffect(guard, usage, home) {
        if (!prevGuard && guard) Diag.event("perm.accessibility")
        if (!prevUsage && usage) Diag.event("perm.usage")
        if (!prevHome && home) Diag.event("perm.home")
        prevGuard = guard; prevUsage = usage; prevHome = home
    }
    val first = remember { FocusRequester() }
    var setting by remember { mutableIntStateOf(0) }
    val repairing = Family.get(ctx).setupDone
    var disclosing by remember { mutableStateOf(false) }
    if (!disclosing) RequestInitialFocus(first, setting)

    // Google Play asks for a clear explanation, and a yes, before sending anyone to Accessibility settings.
    if (disclosing) {
        AccessibilityDisclosure(
            onAgree = { disclosing = false; repo.openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
            onCancel = { disclosing = false },
        )
        return
    }

    val complete = when (setting) { 0 -> guard; 1 -> usage; else -> home }
    val title = when (setting) {
        0 -> if (!askScreenTime) (if (guard) "The Home button is ready" else "Let Home open Screen Porch")
            else if (guard) "App limits are ready" else "Let Screen Porch close apps"
        1 -> if (usage) "Screen time is ready" else "See how long everyone watches"
        else -> if (home) "Your home screen is ready" else "Open Screen Porch with Home"
    }
    val explanation = when (setting) {
        0 -> if (!askScreenTime) "On Google TV, this lets the Home button bring you back to Screen Porch."
            else "This lets Screen Porch block apps you've ruled out and close them when time runs out."
        1 -> "Show this week's time for each person and app. This is optional."
        else -> "Choose Screen Porch as your TV's home screen. On Google TV, the first setting already handles the Home button."
    }
    val instruction = when (setting) {
        0 -> "Choose Screen Porch in Accessibility, then turn it on."
        1 -> "In the next screen: choose Screen Porch, then allow usage access."
        else -> "Choose Screen Porch from the list of home apps."
    }
    fun next() {
        if ((repairing || setting == 2) && needsGuard && !guard) {
            setting = 0
        } else if (repairing || setting == 2) onDone()
        // A free home screen has no screen time to ask about.
        else if (setting == 0 && !askScreenTime) setting = 2
        else setting++
    }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        if (!repairing) StepBar(6, if (askScreenTime) "TV settings, ${setting + 1} of 3" else "TV settings, ${if (setting == 0) 1 else 2} of 2")
        Column(Modifier.fillMaxSize().padding(start = 220.u, end = 220.u, top = PAGE_TOP.u, bottom = Gap.XXL.u)
            .verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Gap.M.u)) {
            Headline(title)
            Words(explanation, Size.LEAD, INK, center = true, lines = 3)
            if (!complete) Words(instruction, Size.BODY, QUIET, center = true, lines = 3)
            else Words("You're all set for this step.", Size.BODY, QUIET)
            Spacer(Modifier.height(20.u))
            val action = when (setting) {
                0 -> Settings.ACTION_ACCESSIBILITY_SETTINGS
                1 -> Settings.ACTION_USAGE_ACCESS_SETTINGS
                else -> Settings.ACTION_HOME_SETTINGS
            }
            Pill(if (complete) (if (repairing) doneLabel else if (setting == 2) "Finish" else "Continue")
                else when (setting) { 0 -> if (askScreenTime) "Turn on app limits" else "Turn on the Home button"; 1 -> "Set up screen time"; else -> "Choose home screen" }, fr = first) {
                if (complete) next()
                else if (setting == 0) disclosing = true
                else repo.openSettings(action)
            }
            if (!complete && (setting != 0 || !needsGuard)) {
                Pill(if (setting == 2) "Finish without this" else "Skip for now", color = QUIET, strong = false) { next() }
            }

        }
    }
}

/** What the Accessibility switch is for, in plain words, before Android's own screen opens. */
@Composable
private fun AccessibilityDisclosure(onAgree: () -> Unit, onCancel: () -> Unit) {
    val agree = remember { FocusRequester() }
    RequestInitialFocus(agree)
    BackHandler { onCancel() }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Column(
            Modifier.align(Alignment.Center).width(1240.u).clip(RoundedCornerShape(32.u)).background(PANEL)
                .border(2.u, INK.copy(alpha = .15f), RoundedCornerShape(32.u)).padding(Gap.XXL.u),
            verticalArrangement = Arrangement.spacedBy(Gap.M.u),
        ) {
            Words("Let Screen Porch manage app limits?", Size.HEADING, INK, neonFace = true, lines = 2)
            Words("Android calls this permission Accessibility.", Size.BODY, INK, lines = 2)
            Words("Screen Porch sees which app is open. It uses that to block apps, end timed sessions, show time-left reminders and handle the Home button.", Size.BODY, QUIET, lines = 4)
            Words("It can't read the screen or what you type. This information stays on your TV.", Size.BODY, INK, lines = 2)
            Spacer(Modifier.height(Gap.S.u))
            Row(horizontalArrangement = Arrangement.spacedBy(Gap.L.u)) {
                Pill("I agree, open settings", fr = agree, onClick = onAgree)
                Pill("Not now", color = QUIET, strong = false, onClick = onCancel)
            }
        }
    }
}
