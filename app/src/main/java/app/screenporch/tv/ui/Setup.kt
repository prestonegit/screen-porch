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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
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
fun WelcomeScreen(onStart: () -> Unit) {
    val go = remember { FocusRequester() }
    RequestInitialFocus(go)
    BackHandler { }
    val sky = LocalSky.current
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Column(Modifier.align(Alignment.TopCenter).padding(top = 150.u), horizontalAlignment = Alignment.CenterHorizontally) {
            NeonText("Screen Porch", PINK, 150.us, daylit = sky.look.daylit)
            Spacer(Modifier.height(70.u))
            Words("A calmer home screen for everyone who watches this TV.", 40, INK)
            Spacer(Modifier.height(80.u))
            Pill("Get started", fr = go, onClick = onStart)
        }
        Column(
            Modifier.align(Alignment.BottomEnd).padding(64.u).clip(RoundedCornerShape(28.u)).background(PANEL)
                .border(2.u, INK.copy(alpha = .15f), RoundedCornerShape(28.u)).padding(28.u),
            verticalArrangement = Arrangement.spacedBy(8.u),
        ) {
            Words("Privacy", 28, INK, bold = true)
            Words("No account. No internet permission.", 24, QUIET)
            Words("Nothing about your household leaves this TV.", 24, QUIET)
            Words("Open source", 24, TEAL)
        }
    }
}

/* ---------------------------------------------------------------- people */

@Composable
fun PeopleStep(
    family: Family,
    onEdit: (Person) -> Unit,
    onAdd: () -> Unit,
    onNext: () -> Unit,
    onTvSettings: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    LaunchedEffect(Unit) { if (family.people.isEmpty()) family.upsert(family.newPerson()) }
    val first = remember { FocusRequester() }
    RequestInitialFocus(first, family.people.isNotEmpty())
    BackHandler { onBack?.invoke() }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        StepBar(1, "People")
        Column(Modifier.fillMaxWidth().padding(top = 150.u), horizontalAlignment = Alignment.CenterHorizontally) {
            Headline("Who uses this TV?")
            Spacer(Modifier.height(12.u))
            Words("Add everyone who watches. Next you'll choose what each person can open.", 32, QUIET)
            Spacer(Modifier.height(60.u))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(36.u), contentPadding = PaddingValues(horizontal = 96.u)) {
                items(family.people, key = { it.id }) { p ->
                    val isFirst = family.people.firstOrNull()?.id == p.id
                    FocusBox(Color(p.neon), Modifier.size(300.u, 360.u), fr = if (isFirst) first else null, onClick = { onEdit(p) }) { f ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.u)) {
                            Avatar(p, 150.u, if (f) 1f else .7f)
                            Words(p.name, 36, INK, neonFace = true)
                            Words(if (p.allApps) "Every app" else "Chosen apps", 24, QUIET)
                        }
                    }
                }
                item {
                    FocusBox(PINK, Modifier.size(300.u, 360.u), dashed = true, onClick = onAdd) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.u)) {
                            Words("+", 96, PINK, neonFace = true)
                            Words("Add person", 34, INK, neonFace = true)
                        }
                    }
                }
            }
            Spacer(Modifier.height(60.u))
            Row(horizontalArrangement = Arrangement.spacedBy(28.u)) {
                if (onBack != null) Pill("Done", color = QUIET, strong = false, onClick = onBack)
                if (onTvSettings != null) {
                    val ctx = LocalContext.current
                    Pill("Look: ${Themes.current.label}", color = QUIET, strong = false, onClick = { Themes.next(ctx) })
                    Pill("TV settings", color = QUIET, strong = false, onClick = onTvSettings)
                }
                Pill("Continue", onClick = onNext)
            }
        }
    }
}

@Composable
fun EditPersonScreen(family: Family, draft: Person, isNew: Boolean, onDone: () -> Unit) {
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
        StepBar(1, "People")
        Column(Modifier.padding(start = 96.u, top = 130.u).width(1080.u), verticalArrangement = Arrangement.spacedBy(30.u)) {
            Headline(if (isNew) "Add a person" else "Edit ${draft.name}")
            Words("NAME", 24, QUIET)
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
            Words("AVATAR", 24, QUIET)
            Row(horizontalArrangement = Arrangement.spacedBy(20.u)) {
                Themes.current.icons.avatars.indices.forEach { i ->
                    FocusBox(c, Modifier.size(112.u), selected = i == avatar, shape = RoundedCornerShape(999.u), onClick = { avatar = i }) {
                        Avatar(preview.copy(avatar = i), 100.u, if (i == avatar) 1f else .55f)
                    }
                }
            }
            Words("COLOR", 24, QUIET)
            Row(horizontalArrangement = Arrangement.spacedBy(24.u)) {
                PERSON_COLORS.indices.forEach { i ->
                    val pc = Color(PERSON_COLORS[i])
                    FocusBox(pc, Modifier.size(72.u), selected = i == color, shape = RoundedCornerShape(999.u), onClick = { color = i }) {
                        Box(Modifier.size(48.u).clip(CircleShape).background(pc))
                    }
                }
            }
        }
        Column(Modifier.align(Alignment.TopEnd).padding(top = 260.u, end = 140.u), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.u)) {
            Avatar(preview, 220.u)
            NeonText(preview.name, c, 56.us, daylit = LocalSky.current.look.daylit)
            Spacer(Modifier.height(40.u))
            Pill(if (isNew) "Add ${preview.name}" else "Save", color = PINK) {
                family.upsert(preview)
                onDone()
            }
            if (!isNew && family.people.size > 1) {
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
        Column(Modifier.fillMaxWidth().padding(top = 130.u), horizontalAlignment = Alignment.CenterHorizontally) {
            if (has) {
                val keep = remember { FocusRequester() }
                RequestInitialFocus(keep)
                BackHandler { onBack() }
                Headline("${p.name} has a PIN", c)
                Spacer(Modifier.height(60.u))
                Row(horizontalArrangement = Arrangement.spacedBy(30.u)) {
                    Pill("Keep it", fr = keep, onClick = onNext)
                    Pill("Remove it", color = QUIET, strong = false) { family.clearPin(p.id); has = false }
                }
            } else {
                Words(
                    if (p.allApps) "Optional. A PIN keeps others out of ${p.name}'s profile and lets ${p.name} start or extend someone else's session."
                    else "Optional. A PIN keeps others out of ${p.name}'s profile.",
                    28, QUIET,
                )
                Spacer(Modifier.height(24.u))
                PinPad(
                    title = "A PIN for ${p.name}?",
                    color = c,
                    mode = PinMode.Create { family.setPin(p.id, it) },
                    onSuccess = onNext,
                    onCancel = onBack,
                    titleSize = 72,
                )
                Spacer(Modifier.height(20.u))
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
        Column(Modifier.fillMaxWidth().padding(top = 150.u), horizontalAlignment = Alignment.CenterHorizontally) {
            Headline("How should your apps sit?")
            Spacer(Modifier.height(12.u))
            Words("You can switch any time in Settings.", 30, QUIET)
            Spacer(Modifier.height(70.u))
            Row(horizontalArrangement = Arrangement.spacedBy(80.u)) {
                FocusBox(PINK, Modifier.size(640.u, 440.u), fr = first, selected = family.layout == "folders", onClick = { family.chooseLayout("folders"); onNext("folders") }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.u)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(24.u)) {
                            listOf(Folder.WATCH, Folder.GAMES, Folder.LISTEN).forEach { f ->
                                Box(Modifier.size(120.u).neon(rememberBaked(Themes.current.icons.folder(f.key), 120.u, Color(f.neon), LocalSky.current.look.daylit)) { 1f })
                            }
                        }
                        Words("Folders", 48, INK, neonFace = true)
                        Words("Watch, Games, Listen and more", 26, QUIET)
                    }
                }
                FocusBox(QUIET, Modifier.size(640.u, 440.u), selected = family.layout == "grid", onClick = { family.chooseLayout("grid"); onNext("grid") }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.u)) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.u)) {
                            repeat(2) {
                                Row(horizontalArrangement = Arrangement.spacedBy(14.u)) {
                                    repeat(5) { Box(Modifier.size(72.u, 44.u).clip(RoundedCornerShape(10.u)).background(QUIET.copy(alpha = .3f))) }
                                }
                            }
                        }
                        Words("Grid", 48, INK, neonFace = true)
                        Words("Every app in one simple grid", 26, QUIET)
                    }
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- folders */

@Composable
fun FoldersStep(family: Family, apps: List<TvApp>?, onNext: () -> Unit, onGrid: () -> Unit, onBack: (() -> Unit)? = null) {
    var current by remember { mutableStateOf(Folder.WATCH) }
    val first = remember { FocusRequester() }
    RequestInitialFocus(first)
    BackHandler { onBack?.invoke() }
    val byFolder = apps.orEmpty().groupBy { folderOf(it, family.moved) }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        StepBar(4, "Folders")
        Column(Modifier.padding(start = 96.u, top = 130.u, end = 96.u)) {
            Headline("Your apps, grouped")
            Spacer(Modifier.height(8.u))
            Words("We've grouped your apps to get you started. Hide any folder you don't need, and press OK on an app to move it to the next folder.", 28, QUIET, lines = 2)
            Spacer(Modifier.height(36.u))
            Row(horizontalArrangement = Arrangement.spacedBy(48.u)) {
                Column(Modifier.width(560.u), verticalArrangement = Arrangement.spacedBy(14.u)) {
                    Folder.entries.forEachIndexed { i, f ->
                        val shown = f.key !in family.hidden
                        FocusBox(
                            Color(f.neon),
                            Modifier.fillMaxWidth().height(92.u).onFocusChanged { if (it.isFocused) current = f },
                            fr = if (i == 0) first else null,
                            selected = current == f,
                            shape = RoundedCornerShape(22.u),
                            onClick = { family.toggleHidden(f.key) },
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 28.u), verticalAlignment = Alignment.CenterVertically) {
                                Words(f.label, 38, if (shown) Color(f.neon).forText else if (Themes.current.coloredText) INK.copy(alpha = .45f) else QUIET, Modifier.weight(1f), neonFace = true)
                                Words("${appCount(byFolder[f]?.size ?: 0)}${if (shown) "" else " · hidden"}", 24, QUIET, Modifier.padding(end = 20.u))
                                Switch(shown, Color(f.neon))
                            }
                        }
                    }
                }
                val appsPanelShape = if (Themes.current.style == ThemeStyle.PIXEL_8BIT) RoundedCornerShape(0.u) else RoundedCornerShape(28.u)
                Column(Modifier.weight(1f).height(640.u).clip(appsPanelShape).background(PANEL).padding(28.u)) {
                    Words(label("In ${current.label}"), 24, Color(current.neon).forText)
                    Spacer(Modifier.height(18.u))
                    LazyVerticalGrid(GridCells.Fixed(4), horizontalArrangement = Arrangement.spacedBy(18.u), verticalArrangement = Arrangement.spacedBy(18.u)) {
                        items(byFolder[current].orEmpty(), key = { it.pkg }) { app ->
                            val next = Folder.entries[(current.ordinal + 1) % Folder.entries.size]
                            AppChip(app, Color(current.neon), hint = "OK: move to ${next.label}") { family.move(app.pkg, next.key) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(30.u))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Pill("No folders, use a grid", color = QUIET, strong = false, onClick = onGrid)
                Pill("Looks good", onClick = onNext)
            }
        }
    }
}

/** An app as a small labelled tile. */
@Composable
fun AppChip(app: TvApp, color: Color, hint: String? = null, on: Boolean? = null, onClick: () -> Unit) {
    FocusBox(color, Modifier.fillMaxWidth().height(150.u), selected = on == true, shape = RoundedCornerShape(18.u), onClick = onClick) { f ->
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.u)) {
            Box(Modifier.size(140.u, 64.u), contentAlignment = Alignment.Center) { AppArt(app, 56.u) }
            Words(app.label, 22, if (on == false) INK.copy(alpha = .5f) else INK, Modifier.padding(horizontal = 8.u))
            when {
                on == true -> Words("✓ Chosen", 26, color.forText, bold = true)
                hint != null && f -> Words(hint, 18, color.forText)
            }
        }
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
        Column(Modifier.padding(start = 96.u, top = 110.u, end = 96.u)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.u)) {
                family.people.forEachIndexed { i, q ->
                    Words(
                        "${q.name} · ${if (q.allApps) "every app" else appCount(q.apps.size)}", 24,
                        if (i == index) INK else QUIET.copy(alpha = .6f),
                        Modifier.clip(RoundedCornerShape(999.u)).background(if (i == index) Color(q.neon).copy(alpha = .2f) else INK.copy(alpha = .05f)).padding(horizontal = 22.u, vertical = 10.u),
                    )
                }
            }
            Spacer(Modifier.height(24.u))
            Headline("What can ${p.name} open?", c, 72)
            Spacer(Modifier.height(24.u))
            Row(horizontalArrangement = Arrangement.spacedBy(48.u)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.u)) {
                    FocusBox(c, Modifier.fillMaxWidth().height(96.u), fr = first, shape = RoundedCornerShape(22.u), onClick = { save(p.copy(allApps = !p.allApps)) }) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 28.u), verticalAlignment = Alignment.CenterVertically) {
                            Words("Every app on this TV", 32, INK, Modifier.weight(1f))
                            Switch(p.allApps, c)
                        }
                    }
                    if (!p.allApps) {
                        LazyVerticalGrid(GridCells.Fixed(5), Modifier.height(520.u), horizontalArrangement = Arrangement.spacedBy(16.u), verticalArrangement = Arrangement.spacedBy(16.u)) {
                            items(apps.orEmpty(), key = { it.pkg }) { app ->
                                val on = app.pkg in p.apps
                                AppChip(app, c, on = on) { save(p.copy(apps = if (on) p.apps - app.pkg else p.apps + app.pkg)) }
                            }
                        }
                    } else {
                        Words("${p.name} can open everything, including Settings and the Play Store.", 26, QUIET)
                    }
                }
                if (!p.allApps) {
                    Column(Modifier.width(520.u), verticalArrangement = Arrangement.spacedBy(24.u), horizontalAlignment = Alignment.CenterHorizontally) {
                        FocusBox(c, Modifier.fillMaxWidth().height(96.u), shape = RoundedCornerShape(22.u), onClick = { save(p.copy(needsGrownUp = !p.needsGrownUp)) }) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 28.u), verticalAlignment = Alignment.CenterVertically) {
                                Words("Needs a grown-up to start", 28, INK, Modifier.weight(1f))
                                Switch(p.needsGrownUp, c)
                            }
                        }
                        if (p.needsGrownUp) {
                            Words("Default session length", 26, QUIET)
                            LengthPicker(p.sessionMin, c, onChange = { save(p.copy(sessionMin = it)) })
                        }
                    }
                }
            }
        }
        Pill(
            if (nextName != null) "Next: $nextName" else "Continue",
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 96.u, bottom = 56.u),
            onClick = onNext,
        )
    }
}

/* ---------------------------------------------------------------- finish */

@Composable
fun FinishStep(repo: AppRepo, screenTime: ScreenTime, resumeTick: Int, onBack: (() -> Unit)? = null, onDone: () -> Unit) {
    BackHandler { onBack?.invoke() }
    val ctx = LocalContext.current
    val guard = remember(resumeTick) {
        Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty().contains("${ctx.packageName}/")
    }
    val usage = remember(resumeTick) { screenTime.allowed() }
    val home = remember(resumeTick) {
        ctx.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == ctx.packageName
    }
    val first = remember { FocusRequester() }
    RequestInitialFocus(first)

    // Google Play asks for a clear explanation, and a yes, before sending anyone to Accessibility settings.
    var disclosing by remember { mutableStateOf(false) }
    if (disclosing) {
        AccessibilityDisclosure(
            onAgree = { disclosing = false; repo.openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
            onCancel = { disclosing = false },
        )
        return
    }

    @Composable
    fun Row3(n: Int, done: Boolean, title: String, why: String, fr: FocusRequester?, action: String) {
        val open = { if (action == Settings.ACTION_ACCESSIBILITY_SETTINGS) disclosing = true else repo.openSettings(action) }
        FocusBox(if (done) TEAL else PINK, Modifier.width(1200.u).height(130.u), fr = fr, shape = RoundedCornerShape(26.u), onClick = { open() }) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 32.u), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(60.u).clip(CircleShape).background(if (done) TEAL else Color.Transparent).border(3.u, if (done) TEAL else PINK, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Words(if (done) "✓" else "$n", 30, if (done) Color(0xFF0A0720) else PINK, bold = true) }
                Spacer(Modifier.width(28.u))
                Column(Modifier.weight(1f)) {
                    Words(title, 32, INK, bold = true)
                    Words(why, 24, QUIET)
                }
                Words(if (done) "Done" else "Open", 28, if (done) TEAL else INK, bold = true)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scrim()
        StepBar(6, "Finish")
        Column(Modifier.fillMaxWidth().padding(top = 140.u), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.u)) {
            Headline("Turn on three settings")
            Words("Each button opens the Android screen for it. Come back here after.", 28, QUIET)
            Spacer(Modifier.height(20.u))
            Row3(1, guard, "Keep the Home button and house rules working", "Turn on Screen Porch in Accessibility. It reads nothing on screen.", first, Settings.ACTION_ACCESSIBILITY_SETTINGS)
            Row3(2, usage, "Count screen time", "Usage access. It stays on this TV, never sent anywhere.", null, Settings.ACTION_USAGE_ACCESS_SETTINGS)
            Row3(3, home, "Make Screen Porch the home screen", "Optional on Google TV; the Home button switch covers it.", null, Settings.ACTION_HOME_SETTINGS)
            Spacer(Modifier.height(20.u))
            Pill("Finish", onClick = onDone)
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
                .border(2.u, INK.copy(alpha = .15f), RoundedCornerShape(32.u)).padding(56.u),
            verticalArrangement = Arrangement.spacedBy(22.u),
        ) {
            Words("Why Screen Porch uses Accessibility", 44, INK, neonFace = true)
            Words("Screen Porch uses Android's Accessibility service for two things only:", 30, INK, lines = 2)
            Words("•  To open Screen Porch when you press Home, because Google TV doesn't let other home screens do that.", 28, QUIET, lines = 2)
            Words("•  To see which app is on screen, so it can return to Screen Porch when someone opens an app that isn't on their list or their session ends, and show a small time-left reminder.", 28, QUIET, lines = 3)
            Words("It only learns the name of the app on screen. It never reads what's shown, what you type, or anything inside apps, and nothing is collected, stored or sent anywhere.", 28, INK, lines = 3)
            Spacer(Modifier.height(10.u))
            Row(horizontalArrangement = Arrangement.spacedBy(28.u)) {
                Pill("I agree, open settings", fr = agree, onClick = onAgree)
                Pill("Not now", color = QUIET, strong = false, onClick = onCancel)
            }
        }
    }
}
