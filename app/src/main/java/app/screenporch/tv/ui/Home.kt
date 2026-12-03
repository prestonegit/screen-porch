package app.screenporch.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import app.screenporch.tv.data.AppRepo
import app.screenporch.tv.data.Family
import app.screenporch.tv.data.PERSON_COLORS
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.Person
import app.screenporch.tv.data.TvApp
import app.screenporch.tv.data.Week
import app.screenporch.tv.data.folderOf
import app.screenporch.tv.sky.LocalSky
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.util.Locale
import java.time.format.DateTimeFormatter

private val AMBER get() = Themes.current.clock
private val timeFmt = DateTimeFormatter.ofPattern("h:mm")

/* ---------------------------------------------------------------- who's watching */

@Composable
fun PickPerson(family: Family, now: ZonedDateTime, onPick: (Person) -> Unit) {
    val first = remember { FocusRequester() }
    RequestInitialFocus(first)
    BackHandler { }
    val sky = LocalSky.current
    Box(Modifier.fillMaxSize()) {
        Scrim()
        NeonText(now.format(timeFmt), AMBER, 56.us, Modifier.align(Alignment.TopStart).padding(top = 64.u, start = 104.u), daylit = sky.look.daylit)
        Column(Modifier.fillMaxWidth().padding(top = 200.u), horizontalAlignment = Alignment.CenterHorizontally) {
            Headline("Who's watching?", size = 96)
            Spacer(Modifier.height(80.u))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(48.u), contentPadding = PaddingValues(horizontal = 96.u)) {
                items(family.people, key = { it.id }) { p ->
                    val i = family.people.indexOf(p)
                    FocusBox(Color(p.neon), Modifier.size(300.u, 340.u), fr = if (i == 0) first else null, onClick = { onPick(p) }) { f ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.u)) {
                            Avatar(p, 170.u, if (f) 1f else .65f)
                            Words(p.name, 38, INK, neonFace = true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UnlockPerson(p: Person, family: Family, onOk: () -> Unit, onCancel: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Box(Modifier.fillMaxWidth().padding(top = 120.u), contentAlignment = Alignment.TopCenter) {
            PinPad(p.name, Color(p.neon), PinMode.Enter { family.checkPin(p.id, it) }, onOk, onCancel, titleSize = 96)
        }
    }
}

/** A person who needs a grown-up: pick how long, then any grown-up's PIN starts it. */
@Composable
fun StartSession(p: Person, family: Family, extending: Boolean, onStart: (Int) -> Unit, onCancel: () -> Unit) {
    var minutes by remember(p.id) { mutableIntStateOf(p.sessionMin) }
    // Two steps: pick how long, then a grown-up's PIN confirms that length.
    var askPin by remember { mutableStateOf(false) }
    val pick = remember { FocusRequester() }
    BackHandler { if (askPin) askPin = false else onCancel() }
    val c = Color(p.neon)
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Column(Modifier.fillMaxWidth().padding(top = 110.u), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.u)) {
                // On the porch a round avatar beside the title read as a second moon, so the name says who it's for.
                if (Themes.current.askHeaderAvatar) Avatar(p, 96.u)
                Headline(
                    when {
                        extending -> "More time for ${p.name}?"
                        !Themes.current.askHeaderAvatar -> "${p.name} needs a grown-up to start"
                        else -> "Ask a grown-up to start"
                    },
                    Themes.current.grownUp, 76,
                )
            }
            Spacer(Modifier.height(56.u))
            if (!askPin) {
                RequestInitialFocus(pick, askPin)
                Words(if (extending) "How much more?" else "How long?", 34, QUIET)
                Spacer(Modifier.height(16.u))
                LengthPicker(minutes, c, onChange = { minutes = it }, fr = pick, allowNoLimit = !extending || minutes == 0,
                    onDone = { if (family.grownUpPinExists) askPin = true else onStart(minutes) })
                if (!family.grownUpPinExists) {
                    Spacer(Modifier.height(24.u))
                    Words("Give a grown-up a PIN in Settings to lock this.", 22, QUIET)
                }
            } else {
                val holders = family.people.filter { it.allApps && family.hasPin(it.id) }.map { it.name }
                val who = when (holders.size) { 1 -> "${holders[0]}'s"; 2 -> "${holders[0]}'s or ${holders[1]}'s"; else -> "a grown-up's" }
                PinPad("Enter $who PIN", Themes.current.grownUp, PinMode.Enter { family.checkGrownUpPin(it) }, { onStart(minutes) }, { askPin = false }, titleSize = 48)
            }
        }
    }
}

/**
 * Session over: the city is erased and a calm scene draws itself — go outside by day, a beach at sunset, make something by
 * night — with this week's screen time in quiet letters. Any button ends the session.
 * Any button ends the session; grown-ups add time from the small corner button.
 */
@Composable
fun TimeUpScreen(p: Person, show: Float, week: Week?, apps: List<TvApp>?, onAddTime: () -> Unit, onDone: () -> Unit) {
    val scene = remember { FocusRequester() }
    RequestInitialFocus(scene)
    BackHandler { onDone() }
    val sky = LocalSky.current
    val src = remember { MutableInteractionSource() }
    val calm = calmScene(sky.look.night, sky.look.duskSun)
    val night = calm == CalmScene.NIGHT
    EveningSounds(enabled = true, scene = calm)
    val timeUp = Themes.current.timeUp
    val ink = if (night) timeUp.inkNight else timeUp.inkDay
    val top = week?.byApp?.entries?.sortedByDescending { it.value }?.take(3).orEmpty()
    Box(Modifier.fillMaxSize()) {
        DrawnScene(show, calm)
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 38.u)
            .graphicsLayer { alpha = ((show - .84f) / .16f).coerceIn(0f, 1f) },
            horizontalAlignment = Alignment.CenterHorizontally) {
            Words("Time for a break", 36, ink, neonFace = true)
        }
        // The whole scene is one big button: any press ends the session.
        Box(Modifier.fillMaxSize().semantics { contentDescription = "Time for a break. Press OK to choose a profile." }.focusRequester(scene).clickable(interactionSource = src, indication = null, onClick = onDone))
        if (top.isNotEmpty()) {
            val line = top.joinToString("   ·   ") { e -> "${apps.orEmpty().firstOrNull { it.pkg == e.key }?.label ?: e.key} ${durText(e.value)}" }
            androidx.compose.foundation.text.BasicText(
                "This week   ·   $line",
                // Top left, clear of the "Add more time" button, on one line.
                Modifier.align(Alignment.TopStart).padding(start = 64.u, top = 60.u).widthIn(max = 1320.u)
                    .graphicsLayer { alpha = .7f * ((show - .2f) / .2f).coerceIn(0f, 1f) },
                style = androidx.compose.ui.text.TextStyle(fontSize = 28.us, color = ink, letterSpacing = androidx.compose.ui.unit.TextUnit(1f, androidx.compose.ui.unit.TextUnitType.Sp)),
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
        // Small, and only once the drawing has finished, so it never competes with the calm part.
        Pill("Add more time", color = if (night) timeUp.addTimeNight else timeUp.addTimeDay, strong = false,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 44.u, end = 56.u)
                .graphicsLayer { alpha = ((show - .96f) / .04f).coerceIn(0f, 1f); scaleX = .85f; scaleY = .85f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f) },
            onClick = onAddTime)
    }
}

/* ---------------------------------------------------------------- home */

@Composable
fun HomeScreen(
    family: Family,
    p: Person,
    apps: List<TvApp>?,
    repo: AppRepo,
    now: ZonedDateTime,
    week: Week?,
    minutesLeft: Long?,
    note: String?,
    onFolder: (Folder) -> Unit,
    onSwitch: () -> Unit,
    onSettings: () -> Unit,
) {
    BackHandler { }
    val sky = LocalSky.current
    val mine = apps.orEmpty().filter { p.mayOpen(it.pkg) }
    val folders = Folder.entries.filter { f -> f.key !in family.hidden && mine.any { folderOf(it, family.moved) == f } }
    val useFolders = family.layout == "folders" && folders.isNotEmpty()

    Box(Modifier.fillMaxSize()) {
        // top bar (all on the right: the sun lives top left)
        Row(Modifier.align(Alignment.TopEnd).padding(top = 56.u, end = 96.u), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(26.u)) {
            Avatar(p, 60.u)
            Words(p.name, 30, INK)
            if (minutesLeft != null) {
                Themes.current.renderer.MinutesLeftBadge(minutesLeft)
            }
            Spacer(Modifier.width(12.u))
            if (!p.restricted) TopIcon(Themes.current.icons.gear, "Settings", onSettings)
            TopIcon(Themes.current.icons.lock, "Switch person", onSwitch)
            NeonText(now.format(timeFmt), AMBER, displaySize(56).us, Modifier.padding(start = 20.u), daylit = sky.look.daylit)
        }
        if (note != null) {
            val noteShape = themedCorners(999)
            Words(note, 28, INK, Modifier.align(Alignment.TopCenter).padding(top = 150.u).clip(noteShape).background(PANEL).padding(horizontal = 34.u, vertical = 14.u))
        }

        if (useFolders) {
            val first = remember { FocusRequester() }
            RequestInitialFocus(first, folders.size)
            // Up to six folders fit across: tiles shrink a little when there are more than four.
            val gap = if (folders.size > 4) 44 else 64
            val k = ((1728f - (folders.size - 1) * gap) / (folders.size * 280f)).coerceAtMost(1f)
            Row(Modifier.align(Alignment.TopCenter).padding(top = 300.u), horizontalArrangement = Arrangement.spacedBy(gap.u)) {
                folders.forEachIndexed { i, f -> FolderSign(f, if (i == 0) first else null, k) { onFolder(f) } }
            }
        } else {
            AppGrid(mine, repo, Modifier.padding(top = 200.u, bottom = 200.u))
        }

        if (week != null) {
            // Always by app: "which apps", not "which kind of app", is what a parent wants to know.
            val rank = Themes.current.renderer.screenTimeRankColors(p)
            val groups: List<Triple<String, Long, Color>> = week.byApp.entries.sortedByDescending { it.value }.take(3)
                .mapIndexed { i, e -> Triple(apps.orEmpty().firstOrNull { it.pkg == e.key }?.label ?: e.key, e.value, rank[i]) }
            // Rests on the porch handrail (its top bar is 46 px up) rather than cutting through the posts.
            ScreenTimePanel(p, week, groups, now, Modifier.align(Alignment.BottomCenter).padding(bottom = 46.u))
        }
    }
}

@Composable
private fun TopIcon(g: Glyph, label: String, onClick: () -> Unit) {
    val sky = LocalSky.current
    val renderer = Themes.current.renderer
    val baked = rememberBaked(g, 52.u, AMBER, sky.look.daylit)
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val s by animateFloatAsState(if (focused) 1.25f else 1f, spring(dampingRatio = .6f, stiffness = 500f), label = "icon")
    val focusChrome = renderer.topIconFocusChrome(focused)
    val idleAlpha = renderer.topIconIdleAlpha
    Box(
        Modifier.semantics { contentDescription = label }.size(72.u).graphicsLayer { scaleX = s; scaleY = s }
            .then(focusChrome)
            .neon(baked) { if (focused) 1f else idleAlpha }
            .clickable(interactionSource = src, indication = null, onClick = onClick)
    )
}

/** A folder card in the current theme's style. */
@Composable
private fun FolderSign(f: Folder, fr: FocusRequester?, k: Float = 1f, onClick: () -> Unit) =
    Themes.current.renderer.FolderSign(f, fr, k, onClick)

@Composable
private fun AppGrid(apps: List<TvApp>, repo: AppRepo, modifier: Modifier = Modifier) {
    val first = remember { FocusRequester() }
    RequestInitialFocus(first, apps.size)
    LazyVerticalGrid(
        columns = GridCells.Fixed(5),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 120.u, vertical = 36.u), // room for the focus ring
        horizontalArrangement = Arrangement.spacedBy(40.u),
        verticalArrangement = Arrangement.spacedBy(40.u),
    ) {
        itemsIndexed(apps, key = { _, a -> a.pkg }) { i, app ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SceneTile(width = 300.u, height = 169.u, onClick = { repo.launch(app.pkg) }, focusRequester = if (i == 0) first else null) { AppArt(app) }
                // The banner already says what the app is; only label apps that have no banner.
                if (app.banner == null) { Spacer(Modifier.height(12.u)); Words(app.label, 24, INK.copy(alpha = .85f), Modifier.width(300.u), center = true) }
            }
        }
    }
}

@Composable
fun FolderScreen(family: Family, p: Person, f: Folder, apps: List<TvApp>?, repo: AppRepo, onBack: () -> Unit) {
    BackHandler { onBack() }
    val sky = LocalSky.current
    val mine = apps.orEmpty().filter { p.mayOpen(it.pkg) && folderOf(it, family.moved) == f }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Row(Modifier.padding(top = 90.u, start = 120.u), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.u)) {
            Box(Modifier.size(110.u).neon(rememberBaked(Themes.current.icons.folder(f), 110.u, Color(f.neon).forText, sky.look.daylit)) { 1f })
            NeonText(f.label, Color(f.neon), displaySize(84).us, daylit = sky.look.daylit)
            Words(appCount(mine.size), 26, QUIET)
        }
        AppGrid(mine, repo, Modifier.padding(top = 260.u))
    }
}

/**
 * This week's screen time, read from across the room: the total, the top three apps each with its
 * own colour tab and time, and a bar per day with its initial. One line of facts, no legend to decode.
 */
@Composable
internal fun ScreenTimePanel(p: Person, week: Week, groups: List<Triple<String, Long, Color>>, now: ZonedDateTime, modifier: Modifier = Modifier) {
    val today = (now.dayOfWeek.value - 1).let { if (now.hour < 5) (it + 6) % 7 else it }
    val maxDay = (week.byDay.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val panelShape = themedCorners(32)
    val tabShape = themedCorners(5)
    val dayBarShape = themedCorners(5)
    val border = Themes.current.renderer.screenTimePanelBorder()
    val rule = INK.copy(alpha = .14f)
    Row(
        modifier.widthIn(max = 1728.u).height(IntrinsicSize.Min).clip(panelShape).background(PANEL).border(border.first, border.second, panelShape)
            .padding(horizontal = 40.u, vertical = 12.u),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Words(label("${p.name} this week"), 26, QUIET)
            Words(durText(week.total), displaySize(48), INK, neonFace = true)
        }
        if (groups.isNotEmpty()) {
            Box(Modifier.padding(horizontal = 36.u).width(2.u).fillMaxHeight().padding(vertical = 8.u).background(rule))
            Row(horizontalArrangement = Arrangement.spacedBy(36.u), verticalAlignment = Alignment.CenterVertically) {
                groups.forEach { (name, ms, c) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.u), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(10.u).height(60.u).clip(tabShape).background(c))
                        Column {
                            Words(name, 26, QUIET, Modifier.widthIn(max = 240.u))
                            Words(durText(ms), 34, INK, bold = true)
                        }
                    }
                }
            }
        }
        Box(Modifier.padding(horizontal = 36.u).width(2.u).fillMaxHeight().padding(vertical = 8.u).background(rule))
        Row(horizontalArrangement = Arrangement.spacedBy(4.u)) {
            week.byDay.forEachIndexed { d, ms ->
                Column(Modifier.width(28.u), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.u)) {
                    Box(Modifier.height(44.u), contentAlignment = Alignment.BottomCenter) {
                        val h = if (d > today) 6f else (6f + 38f * ms / maxDay)
                        Box(Modifier.width(14.u).height(h.u).clip(dayBarShape).background(
                            when { d == today -> PINK; d < today -> INK.copy(alpha = .55f); else -> INK.copy(alpha = .15f) }
                        ))
                    }
                    val initial = DayOfWeek.of(d + 1).getDisplayName(java.time.format.TextStyle.NARROW, Locale.getDefault())
                    Words(initial, 26, if (d == today) INK else QUIET.copy(alpha = if (d > today) .5f else 1f), bold = d == today, center = true)
                }
            }
        }
    }
}
