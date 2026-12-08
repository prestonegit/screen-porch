package app.screenporch.tv.ui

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
import app.screenporch.tv.data.possessive
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.PERSON_COLORS
import app.screenporch.tv.data.Person
import app.screenporch.tv.data.PersonPage
import app.screenporch.tv.data.PersonWizard
import app.screenporch.tv.data.ScreenTime
import app.screenporch.tv.data.TvApp
import app.screenporch.tv.data.AppRepo
import app.screenporch.tv.data.Diag
import app.screenporch.tv.data.SettingsTrip
import app.screenporch.tv.data.isDefaultHome
import app.screenporch.tv.data.isGoogleTv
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

/* ---------------------------------------------------------------- each person, a page at a time */

/**
 * Setting up one person in small pages: caretaker or kid, then (for a kid) their apps, how they
 * start watching, and how long; a PIN where one is needed. [onPage] moves within this person,
 * [onNext] means they're done, [onBack] leaves them backwards.
 */
@Composable
fun PersonSetupStep(
    family: Family,
    index: Int,
    page: PersonPage,
    apps: List<TvApp>?,
    onPage: (PersonPage) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
) {
    val p = family.people.getOrNull(index) ?: run { LaunchedEffect(Unit) { onNext() }; return }
    val c = Color(p.neon)
    fun forward(q: Person) { PersonWizard.next(q, page, family.grownUpPinExists)?.let(onPage) ?: onNext() }
    fun choose(q: Person) { family.upsert(q); forward(q) }
    fun backward() { PersonWizard.back(p, page)?.let(onPage) ?: onBack() }
    BackHandler { backward() }
    val nextName = family.people.getOrNull(index + 1)?.name
    val doneLabel = if (nextName != null) "Next: $nextName" else "Continue"

    Box(Modifier.fillMaxSize()) {
        Scrim()
        StepBar(2, "${p.name}, ${pageLabel(p, page)}")
        when (page) {
            PersonPage.KIND -> WizardPage(p, "Who is ${p.name}?", "This decides what ${p.name} can open, and whether someone has to start their watching.") {
                val first = remember(p.id) { FocusRequester() }
                RequestInitialFocus(first, p.id)
                Row(horizontalArrangement = Arrangement.spacedBy(Gap.XXL.u)) {
                    ChoiceCard(c, "A caretaker", "Opens every app, Settings too. Their PIN starts watching for the kids.",
                        chosen = p.allApps, fr = if (p.allApps) first else null) { choose(p.copy(allApps = true, needsGrownUp = false)) }
                    ChoiceCard(c, "A kid", "Opens only the apps you choose, for as long as you say.",
                        chosen = !p.allApps, fr = if (p.allApps) null else first) { choose(p.copy(allApps = false)) }
                }
            }

            PersonPage.PIN -> {
                val caretakerFor = p.allApps
                OwnPin(
                    family, p,
                    why = if (caretakerFor) "Recommended. ${p.name.possessive} PIN starts watching for the kids and opens Settings. Without a caretaker PIN, anyone can start."
                    else "Optional. A PIN keeps others out of ${p.name.possessive} profile.",
                    doneLabel = doneLabel,
                    onDone = { forward(p) },
                    onBack = { backward() },
                )
            }

            PersonPage.APPS -> {
                val first = remember(p.id) { FocusRequester() }
                RequestInitialFocus(first, apps != null)
                WizardHeader(p, "What can ${p.name} open?")
                Column(
                    Modifier.fillMaxSize().padding(start = PAGE_X.u, end = PAGE_X.u, top = 290.u, bottom = 176.u)
                        .clip(themedCorners(28)).background(PANEL).padding(Gap.L.u),
                ) {
                    Words(if (p.apps.isEmpty()) "Choose the apps ${p.name} can open. Everything else stays hidden." else "${p.name} can open ${appCount(p.apps.size)}", Size.BODY, INK)
                    Spacer(Modifier.height(Gap.M.u))
                    LazyVerticalGrid(GridCells.Fixed(6), contentPadding = PaddingValues(Gap.XS.u), horizontalArrangement = Arrangement.spacedBy(Gap.M.u), verticalArrangement = Arrangement.spacedBy(Gap.M.u)) {
                        items(apps.orEmpty(), key = { it.pkg }) { app ->
                            val on = app.pkg in p.apps
                            AppChip(app, c, on = on, fr = if (app.pkg == apps?.firstOrNull()?.pkg) first else null) {
                                family.upsert(p.copy(apps = if (on) p.apps - app.pkg else p.apps + app.pkg))
                            }
                        }
                    }
                }
                Pill("Continue", modifier = Modifier.align(Alignment.BottomEnd).padding(end = PAGE_X.u, bottom = Gap.XXL.u)) { forward(p) }
            }

            PersonPage.START -> WizardPage(p, "How does ${p.name} start watching?", "You can change this any time in Settings.") {
                val first = remember(p.id) { FocusRequester() }
                RequestInitialFocus(first, p.id)
                val caretaker = family.people.any { it.allApps }
                Row(horizontalArrangement = Arrangement.spacedBy(Gap.XXL.u)) {
                    if (caretaker) {
                        ChoiceCard(c, "A caretaker starts it", "${p.name} picks their profile, a caretaker chooses how long and enters their PIN. When time's up, the TV comes back here.",
                            chosen = p.needsGrownUp, fr = if (p.needsGrownUp) first else null) { choose(p.copy(needsGrownUp = true)) }
                    }
                    ChoiceCard(c, "On their own", "${p.name} can start any time, with just their apps and no time limit.",
                        chosen = !p.needsGrownUp || !caretaker, fr = if (p.needsGrownUp && caretaker) null else first) { choose(p.copy(needsGrownUp = false)) }
                }
                if (!caretaker) {
                    Spacer(Modifier.height(Gap.L.u))
                    Words("To have a caretaker start it, go back to People and make someone a caretaker.", Size.BODY, QUIET, center = true, lines = 2)
                }
            }

            PersonPage.CARETAKER_PIN -> {
                val grownUp = family.people.first { it.allApps }
                Column(Modifier.fillMaxWidth().padding(top = PAGE_TOP.u), horizontalAlignment = Alignment.CenterHorizontally) {
                    PinPad(
                        title = "${grownUp.name.possessive} PIN",
                        note = "A caretaker's PIN starts ${p.name.possessive} watching. Choose one for ${grownUp.name}.",
                        color = Color(grownUp.neon),
                        mode = PinMode.Create { family.setPin(grownUp.id, it) },
                        onSuccess = { forward(p) },
                        onCancel = { backward() },
                    )
                    Spacer(Modifier.height(Gap.M.u))
                    Pill("Let ${p.name} start on their own", color = QUIET, strong = false) {
                        family.upsert(p.copy(needsGrownUp = false)); onPage(PersonPage.PIN)
                    }
                }
            }

            PersonPage.LENGTH -> WizardPage(
                p, "How long can ${p.name} watch?",
                "Each time a caretaker starts it, the time begins here and they can change it then. When it's up, the TV comes back to Screen Porch and a caretaker can add more.",
            ) {
                val first = remember(p.id) { FocusRequester() }
                RequestInitialFocus(first, p.id)
                val choices = listOf(30, 45, 60, 90, 120, 0)
                val mine = p.sessionMin.takeIf { it in choices } ?: 60
                Row(horizontalArrangement = Arrangement.spacedBy(Gap.L.u)) {
                    choices.forEach { m ->
                        FocusBox(c, Modifier.size(220.u, 160.u), fr = if (m == mine) first else null, selected = m == p.sessionMin, onClick = {
                            family.upsert(p.copy(sessionMin = m)); onNext()
                        }) {
                            Words(lengthText(m), Size.LARGE, INK, neonFace = true)
                            if (m == p.sessionMin) CheckBadge(c, Modifier.align(Alignment.TopEnd).padding(Gap.S.u))
                        }
                    }
                }
                Spacer(Modifier.height(Gap.L.u))
                Words(if (nextName != null) "Then on to $nextName." else "Then on to how the home screen looks.", Size.BODY, QUIET)
            }
        }
    }
}

private fun pageLabel(p: Person, page: PersonPage) = when (page) {
    PersonPage.KIND -> "who they are"
    PersonPage.PIN -> "PIN"
    PersonPage.APPS -> "apps"
    PersonPage.START -> "starting"
    PersonPage.CARETAKER_PIN -> "caretaker PIN"
    PersonPage.LENGTH -> "how long"
}

@Composable
private fun WizardHeader(p: Person, title: String) =
    Row(Modifier.padding(start = PAGE_X.u, top = PAGE_TOP.u), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap.M.u)) {
        Avatar(p, 96.u)
        Headline(title, Color(p.neon))
    }

/** A centred page: who it's about, the question, a line on what it means, then the choices. */
@Composable
private fun WizardPage(p: Person, title: String, what: String, content: @Composable () -> Unit) =
    Column(Modifier.fillMaxWidth().padding(top = PAGE_TOP.u, start = PAGE_X.u, end = PAGE_X.u), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap.M.u)) {
            Avatar(p, 96.u)
            Headline(title, Color(p.neon))
        }
        Spacer(Modifier.height(Gap.S.u))
        Words(what, Size.BODY, QUIET, center = true, lines = 3)
        Spacer(Modifier.height(Gap.XL.u))
        content()
    }

/** One answer to a wizard question: a big card that says what choosing it means. */
@Composable
private fun ChoiceCard(color: Color, title: String, what: String, chosen: Boolean, fr: FocusRequester?, onClick: () -> Unit) =
    FocusBox(color, Modifier.size(640.u, 300.u), fr = fr, selected = chosen, onClick = onClick) {
        Column(Modifier.padding(horizontal = Gap.L.u), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
            Words(title, displaySize(44), INK, neonFace = true)
            Words(what, Size.BODY, QUIET, center = true, lines = 3)
        }
        if (chosen) CheckBadge(color, Modifier.align(Alignment.TopEnd).padding(Gap.M.u))
    }

/** A person's own PIN: keep or remove one they have, or make one (or skip). */
@Composable
private fun OwnPin(family: Family, p: Person, why: String, doneLabel: String, onDone: () -> Unit, onBack: () -> Unit) {
    val c = Color(p.neon)
    var has by remember(p.id) { mutableStateOf(family.hasPin(p.id)) }
    Column(Modifier.fillMaxWidth().padding(top = PAGE_TOP.u), horizontalAlignment = Alignment.CenterHorizontally) {
        if (has) {
            val keep = remember { FocusRequester() }
            RequestInitialFocus(keep)
            Headline("${p.name} has a PIN", c)
            Spacer(Modifier.height(Gap.XL.u))
            Row(horizontalArrangement = Arrangement.spacedBy(Gap.L.u)) {
                Pill(if (doneLabel == "Continue") "Keep it" else "Keep it, $doneLabel", fr = keep, onClick = onDone)
                Pill("Remove it", color = QUIET, strong = false) { family.clearPin(p.id); has = false }
            }
        } else {
            PinPad(
                title = "A PIN for ${p.name}?",
                note = why,
                color = c,
                mode = PinMode.Create { family.setPin(p.id, it) },
                onSuccess = onDone,
                onCancel = onBack,
            )
            Spacer(Modifier.height(Gap.M.u))
            Pill("Skip, no PIN", color = QUIET, strong = false, onClick = onDone)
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
fun AppChip(app: TvApp, color: Color, hint: String? = null, on: Boolean? = null, fr: FocusRequester? = null, onClick: () -> Unit) {
    FocusBox(color, Modifier.fillMaxWidth().height(150.u), fr = fr, selected = on == true, shape = RoundedCornerShape(18.u), onClick = onClick) { f ->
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

/* ---------------------------------------------------------------- finish */

/** The TV switches setup asks for, in order: 0 app limits (Accessibility), 1 weekly report (usage access), 2 home screen. */
internal fun finishSettings(askScreenTime: Boolean, googleTv: Boolean, guard: Boolean): List<Int> = buildList {
    add(0)
    if (askScreenTime) add(1)
    // On Google TV the guard already sends Home here, and choosing a home app does nothing more.
    if (!(googleTv && guard)) add(2)
}

@Composable
fun FinishStep(repo: AppRepo, screenTime: ScreenTime, resumeTick: Int, askScreenTime: Boolean = true, doneLabel: String = "Back to TV", onBack: (() -> Unit)? = null, onDone: () -> Unit) {
    BackHandler { onBack?.invoke() }
    val ctx = LocalContext.current
    // Checked every second, not only on coming back: Settings may never hand the screen back by itself.
    val guard by produceState(HomeGuard.ready(ctx), resumeTick) {
        while (true) { value = HomeGuard.ready(ctx); delay(1000) }
    }
    val home by produceState(isDefaultHome(ctx), resumeTick) {
        while (true) { value = isDefaultHome(ctx); delay(1000) }
    }
    val usage by produceState(screenTime.allowed(), resumeTick) {
        while (true) { value = screenTime.allowed(); delay(1000) }
    }
    val googleTv = remember { isGoogleTv(ctx) }
    val needsGuard = Family.get(ctx).people.any { it.restricted }
    var prevGuard by remember { mutableStateOf(guard) }
    var prevUsage by remember { mutableStateOf(usage) }
    var prevHome by remember { mutableStateOf(home) }
    LaunchedEffect(guard, usage, home) {
        if (!prevGuard && guard) Diag.event("perm.accessibility")
        if (!prevUsage && usage) Diag.event("perm.usage")
        if (!prevHome && home) Diag.event("perm.home")
        prevGuard = guard; prevUsage = usage; prevHome = home
    }
    // Back in Screen Porch: whatever trip was under way is over.
    LaunchedEffect(resumeTick) { SettingsTrip.end() }
    fun complete(i: Int) = when (i) { 0 -> guard; 1 -> usage; else -> home }
    val steps = finishSettings(askScreenTime, googleTv, guard)
    val first = remember { FocusRequester() }
    // Coming back (or starting over after a restart) lands on the first thing still to do.
    // Until someone picks a step (Continue, or a trip to Settings) it follows what's still to do, so a guard
    // that connects a moment late (right after an install) moves the screen on instead of parking it on "ready".
    var picked by remember { mutableStateOf<Int?>(null) }
    val setting = picked ?: steps.firstOrNull { !complete(it) } ?: steps.last()
    // The home step drops out on Google TV once the guard is on: land on what's left.
    val cur = setting.takeIf { it in steps } ?: steps.last()
    val repairing = Family.get(ctx).setupDone
    var disclosing by remember { mutableStateOf(false) }
    if (!disclosing) RequestInitialFocus(first, cur)

    // Google Play asks for a clear explanation, and a yes, before sending anyone to Accessibility settings.
    if (disclosing) {
        AccessibilityDisclosure(
            onAgree = { disclosing = false; picked = cur; SettingsTrip.start(SettingsTrip.For.ACCESSIBILITY); repo.openAccessibility() },
            onCancel = { disclosing = false },
        )
        return
    }

    val complete = complete(cur)
    val title = when (cur) {
        0 -> if (!askScreenTime) (if (guard) "The Home button is ready" else "Let Home open Screen Porch")
            else if (guard) "App limits are ready" else "Let Screen Porch close apps"
        1 -> if (usage) "The weekly report is ready" else "A weekly watch report"
        else -> if (home) "Your home screen is ready" else "Open Screen Porch with Home"
    }
    val explanation = when (cur) {
        0 -> if (!askScreenTime) "This lets the Home button bring you back to Screen Porch."
            else "This lets Screen Porch block apps you've ruled out and close them when time runs out."
        1 -> "Shows this week's watching for each person and app, in Settings. It doesn't limit anything, and it's optional."
        else -> "Choose Screen Porch as your TV's home screen, so the Home button opens it."
    }
    val instruction = when (cur) {
        0 -> "In Accessibility, scroll all the way down to Services, choose Screen Porch, then Enable, then OK. You'll come back here by yourself."
        1 -> "Next, scroll all the way down to Screen Porch and switch it on. You'll come back here by yourself."
        else -> "Choose Screen Porch from the list of home apps." + if (guard) " You'll come back here by yourself." else " If your remote has no Home button, press Back when you're done."
    }
    fun next() {
        val at = steps.indexOf(cur)
        // From Settings, carry on to anything later still undone (say, the weekly report after the guard).
        val later = if (repairing) steps.drop(at + 1).firstOrNull { !complete(it) } else null
        if (later != null) picked = later
        else if (repairing || at == steps.lastIndex) {
            if (needsGuard && !guard) picked = 0 else onDone()
        } else picked = steps[at + 1]
    }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        if (!repairing) StepBar(6, "TV settings, ${steps.indexOf(cur) + 1} of ${steps.size}")
        Column(Modifier.fillMaxSize().padding(start = 220.u, end = 220.u, top = PAGE_TOP.u, bottom = Gap.XXL.u)
            .verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Gap.M.u)) {
            Headline(title)
            Words(explanation, Size.LEAD, INK, center = true, lines = 3)
            if (!complete) Words(instruction, Size.BODY, QUIET, center = true, lines = 3)
            else Words("You're all set for this step.", Size.BODY, QUIET)
            Spacer(Modifier.height(20.u))
            val last = steps.indexOf(cur) == steps.lastIndex
            Pill(if (complete) (if (repairing) doneLabel else if (last) "Finish" else "Continue")
                else when (cur) { 0 -> if (askScreenTime) "Turn on app limits" else "Turn on the Home button"; 1 -> "Set up the report"; else -> "Choose home screen" }, fr = first) {
                if (complete) next()
                else when (cur) {
                    0 -> disclosing = true
                    1 -> { picked = cur; SettingsTrip.start(SettingsTrip.For.USAGE); repo.openSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS) }
                    else -> { picked = cur; SettingsTrip.start(SettingsTrip.For.HOME); repo.openSettings(Settings.ACTION_HOME_SETTINGS) }
                }
            }
            if (!complete && (cur != 0 || !needsGuard)) {
                Pill(if (last) "Finish without this" else "Skip for now", color = QUIET, strong = false) { next() }
            }
        }
    }
}

/** What the Accessibility switch is for, in plain words, before Android's own screens open. */
@Composable
private fun AccessibilityDisclosure(onAgree: () -> Unit, onCancel: () -> Unit) {
    val agree = remember { FocusRequester() }
    RequestInitialFocus(agree)
    BackHandler { onCancel() }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Column(
            Modifier.align(Alignment.Center).width(1300.u).clip(RoundedCornerShape(32.u)).background(PANEL)
                .border(2.u, INK.copy(alpha = .15f), RoundedCornerShape(32.u)).padding(Gap.XXL.u),
            verticalArrangement = Arrangement.spacedBy(Gap.M.u),
        ) {
            Words("Let Screen Porch manage app limits?", Size.HEADING, INK, neonFace = true, lines = 2)
            Words("Android calls this permission Accessibility. Screen Porch uses it for one thing: noticing which app is open, so it can block apps, end timed sessions, show time-left reminders and answer the Home button.", Size.BODY, INK, lines = 4)
            Words("Android will warn that Screen Porch \"can collect all of the text you type\". That's Android's standard warning for this permission. Screen Porch can't read the screen or anything you type, and nothing it sees leaves this TV.", Size.BODY, QUIET, lines = 4)
            Words("Next: scroll all the way down to Services, choose Screen Porch, then Enable, then OK on Android's warning. You'll come back here by yourself.", Size.BODY, INK, lines = 3)
            Spacer(Modifier.height(Gap.S.u))
            Row(horizontalArrangement = Arrangement.spacedBy(Gap.L.u)) {
                Pill("I agree, open settings", fr = agree, onClick = onAgree)
                Pill("Not now", color = QUIET, strong = false, onClick = onCancel)
            }
        }
    }
}
