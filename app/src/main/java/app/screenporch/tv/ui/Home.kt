package app.screenporch.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import app.screenporch.tv.data.possessive
import app.screenporch.tv.data.Folder
import app.screenporch.tv.data.Person
import app.screenporch.tv.data.TvApp
import app.screenporch.tv.data.Week
import app.screenporch.tv.data.folderOf
import app.screenporch.tv.sky.LocalScene
import app.screenporch.tv.sky.LocalSky
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.util.Locale
import java.time.format.DateTimeFormatter

private val AMBER get() = Themes.current.clock
private val TEAL get() = Themes.current.second
private val timeFmt = DateTimeFormatter.ofPattern("h:mm")

/* ---------------------------------------------------------------- who's watching */

/** [from]: whoever was just backed out of, so the highlight is still on them. */
@Composable
fun PickPerson(family: Family, now: ZonedDateTime, freeNote: String? = null, from: String? = null, onPick: (Person) -> Unit) {
    val first = remember { FocusRequester() }
    val start = remember { family.people.indexOfFirst { it.id == from }.coerceAtLeast(0) }
    RequestInitialFocus(first)
    BackHandler { }
    val sky = LocalSky.current
    Box(Modifier.fillMaxSize()) {
        Scrim()
        NeonText(now.format(timeFmt), AMBER, displaySize(56).us, Modifier.align(Alignment.TopStart).padding(top = Gap.XL.u, start = PAGE_X.u), daylit = sky.look.daylit)
        Column(Modifier.fillMaxWidth().padding(top = 200.u), horizontalAlignment = Alignment.CenterHorizontally) {
            Headline("Who's watching?", size = Size.DISPLAY)
            Spacer(Modifier.height(Gap.XXL.u))
            LazyRow(state = rememberLazyListState(start), horizontalArrangement = Arrangement.spacedBy(Gap.XL.u), contentPadding = PaddingValues(horizontal = PAGE_X.u)) {
                items(family.people, key = { it.id }) { p ->
                    val i = family.people.indexOf(p)
                    FocusBox(Color(p.neon), Modifier.width(300.u).heightIn(min = 340.u), fr = if (i == start) first else null, onClick = { onPick(p) }) { f ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                            Avatar(p, 170.u, if (f) 1f else .65f)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Words(p.name, Size.LARGE, INK, neonFace = true)
                                // Whose PIN opens Settings and starts the kids' time: said quietly, not as a badge.
                                // Every card keeps the line (blank when not a caretaker), so names and faces line up.
                                val caretaker = family.isCaretaker(p)
                                // Hidden lines stay out of screen readers too, or every card would say "Caretaker".
                                Words(label("Caretaker"), Size.CAPTION, QUIET, Modifier.graphicsLayer { alpha = if (caretaker) 1f else 0f }
                                    .then(if (caretaker) Modifier else Modifier.clearAndSetSemantics {}))
                            }
                        }
                    }
                }
            }
            // The free month's last days, said quietly so its end is no surprise.
            if (freeNote != null) {
                Spacer(Modifier.height(Gap.XL.u))
                FreeMonthNote(freeNote)
            }
        }

    }
}

@Composable
fun UnlockPerson(p: Person, family: Family, onOk: () -> Unit, onCancel: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Scrim()
        PinPad("Enter your PIN", Color(p.neon), PinMode.Enter(lock = profileLock(p.restricted, p.id)) { family.checkPin(p.id, it) }, onOk, onCancel, who = p)
    }
}

/** A person who needs a caretaker: pick how long, then any caretaker's PIN starts it. */
@Composable
fun StartSession(p: Person, family: Family, extending: Boolean, onStart: (Int) -> Unit, onCancel: () -> Unit) {
    var minutes by remember(p.id) { mutableIntStateOf(p.sessionMin) }
    // Two steps: pick how long, then a caretaker's PIN confirms that length.
    var askPin by remember { mutableStateOf(false) }
    val pick = remember { FocusRequester() }
    BackHandler { if (askPin) askPin = false else onCancel() }
    val c = Color(p.neon)
    Box(Modifier.fillMaxSize()) {
        Scrim()
        if (!askPin) {
            RequestInitialFocus(pick, askPin)
            Sheet(words = {
                SheetWords(
                    if (extending) "More time for ${p.name}?" else "How long for ${p.name}?",
                    Themes.current.grownUp,
                    note = if (!family.grownUpPinExists) "Give a caretaker a PIN in Settings to lock this." else null,
                    who = p,
                )
            }) {
                LengthPicker(minutes, c, onChange = { minutes = it }, fr = pick, allowNoLimit = !extending || minutes == 0,
                    onDone = { if (family.grownUpPinExists) askPin = true else onStart(minutes) })
            }
        } else {
            PinPad(caretakerPinTitle(family), Themes.current.grownUp, PinMode.Enter { family.checkGrownUpPin(it) }, { onStart(minutes) }, { askPin = false }, who = p)
        }
    }
}

/** "Enter Sam's PIN", "Enter Sam's or Ana's PIN", or "Enter a caretaker's PIN" when there are more (or none). */
fun caretakerPinTitle(family: Family): String {
    val names = family.caretakers.map { it.name }
    val who = when (names.size) { 1 -> "${names[0].possessive}"; 2 -> "${names[0].possessive} or ${names[1].possessive}"; else -> "a caretaker's" }
    return "Enter $who PIN"
}

/**
 * Session over: the city is erased and a calm scene draws itself — go outside by day, a beach at sunset, make something by
 * night — with only "Time for a break" beneath it. OK ends the session; Back (or Home) takes a caretaker to "More time for …?".
 */
@Composable
fun TimeUpScreen(show: Float, onAddTime: () -> Unit, onDone: () -> Unit) {
    val scene = remember { FocusRequester() }
    RequestInitialFocus(scene)
    BackHandler { onAddTime() }
    val sky = LocalSky.current
    val src = remember { MutableInteractionSource() }
    val calm = calmScene(sky.look.night, sky.look.duskSun)
    EveningSounds(enabled = true, scene = calm)
    val timeUp = Themes.current.timeUp
    val ink = if (calm == CalmScene.NIGHT) timeUp.inkNight else timeUp.inkDay
    Box(Modifier.fillMaxSize()) {
        DrawnScene(show, calm)
        Words("Time for a break", 36, ink, Modifier.align(Alignment.BottomCenter).padding(bottom = 38.u)
            .graphicsLayer { alpha = ((show - .84f) / .16f).coerceIn(0f, 1f) }, neonFace = true)
        // The whole scene is one big button: OK ends the session.
        Box(Modifier.fillMaxSize().semantics { contentDescription = "Time for a break. Press OK to choose a profile." }.focusRequester(scene).clickable(interactionSource = src, indication = null, onClick = onDone))
    }
}

/**
 * Nobody has pressed a button for five minutes: the sky gives way to the calm drawing for the time
 * of day, with no words and no sound. Any button brings the screen back without opening anything;
 * fifteen minutes on, the box turns off.
 */
@Composable
fun RestScreen() {
    val sky = LocalSky.current
    val reducedMotion = LocalScene.current.reducedMotion
    val show = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) { show.animateTo(1f, tween(16_000, easing = LinearEasing)) }
    DrawnScene(
        show.value, calmScene(sky.look.night, sky.look.duskSun),
        Modifier.semantics { contentDescription = "Resting. Press any button to come back." },
    )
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
    showPerson: Boolean = true,
    /** Whether the TV's VPN is connected; null when there's no VPN app. */
    vpnOn: Boolean? = null,
    onVpn: () -> Unit = {},
) {
    BackHandler { }
    val sky = LocalSky.current
    val mine = apps.orEmpty().filter { p.mayOpen(it.pkg) }
    val folders = Folder.entries.filter { f -> f.key !in family.hidden && mine.any { folderOf(it, family.moved) == f } }
    val useFolders = family.layout == "folders" && folders.isNotEmpty()

    Box(Modifier.fillMaxSize()) {
        // top bar (all on the right: the sun lives top left)
        Row(Modifier.align(Alignment.TopEnd).padding(top = Gap.XL.u, end = PAGE_X.u), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap.M.u)) {
            // Who's watching is also the way to someone else: press it to switch.
            if (showPerson) {
                FocusBox(Color(p.neon), Modifier.semantics { contentDescription = "${p.name}. Switch person" }, shape = themedCorners(999), onClick = onSwitch) {
                    Row(Modifier.padding(start = Gap.XS.u, end = Gap.M.u, top = Gap.XS.u, bottom = Gap.XS.u), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap.S.u)) {
                        Avatar(p, 56.u)
                        Words(p.name, Size.BODY, INK)
                    }
                }
            }
            // Their time sits beside their name: whose minutes these are is never a guess.
            if (minutesLeft != null) {
                Themes.current.renderer.MinutesLeftBadge(minutesLeft)
            }
            if (vpnOn != null && !p.restricted) VpnChip(vpnOn, onVpn)
            if (!p.restricted) TopIcon(Themes.current.icons.gear, "Settings", onSettings)
            NeonText(now.format(timeFmt), AMBER, displaySize(56).us, Modifier.padding(start = Gap.S.u), daylit = sky.look.daylit)
        }
        if (note != null) {
            val noteShape = themedCorners(999)
            Words(note, Size.BODY, INK, Modifier.align(Alignment.TopCenter).padding(top = 150.u).clip(noteShape).background(PANEL).padding(horizontal = 34.u, vertical = 14.u))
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

/** "VPN on" with a filled dot, or "VPN off" with a hollow one, so it never rests on colour alone. OK opens the VPN's app, or a choice of them. */
@Composable
private fun VpnChip(on: Boolean, onClick: () -> Unit) {
    val label = if (on) "VPN on" else "VPN off"
    val dot = themedCorners(999)
    FocusBox(PINK, Modifier.semantics { contentDescription = "$label. Open your VPN" }, shape = themedCorners(999), onClick = onClick) {
        Row(Modifier.padding(horizontal = Gap.M.u, vertical = Gap.S.u), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap.S.u)) {
            Box(Modifier.size(18.u).clip(dot).then(if (on) Modifier.background(TEAL) else Modifier.border(3.u, QUIET, dot)))
            Words(label, Size.BODY, if (on) INK else QUIET)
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
private fun AppGrid(apps: List<TvApp>, repo: AppRepo, modifier: Modifier = Modifier, centered: Boolean = false) {
    val first = remember { FocusRequester() }
    RequestInitialFocus(first, apps.size)
    val tile: @Composable (Int, TvApp) -> Unit = { i, app ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SceneTile(width = 300.u, height = 169.u, onClick = { repo.launch(app.pkg) }, focusRequester = if (i == 0) first else null) { AppArt(app) }
            // The banner already says what the app is; only label apps that have no banner.
            if (app.banner == null) { Spacer(Modifier.height(Gap.S.u)); Words(app.label, Size.CAPTION, INK.copy(alpha = .85f), Modifier.width(300.u), center = true) }
        }
    }
    // A folder with fewer apps than a row sits in the middle instead of in a corner.
    if (centered) {
        Row(
            modifier.fillMaxWidth().padding(horizontal = PAGE_X.u, vertical = Gap.L.u),
            horizontalArrangement = Arrangement.spacedBy(Gap.XL.u, Alignment.CenterHorizontally),
        ) { apps.forEachIndexed { i, app -> tile(i, app) } }
        return
    }
    // Five across on the page frame.
    LazyVerticalGrid(
        columns = GridCells.Fixed(5),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = PAGE_X.u, vertical = Gap.L.u), // room for the focus ring
        horizontalArrangement = Arrangement.spacedBy(Gap.XL.u),
        verticalArrangement = Arrangement.spacedBy(Gap.XL.u),
    ) {
        itemsIndexed(apps, key = { _, a -> a.pkg }) { i, app -> tile(i, app) }
    }
}

@Composable
fun FolderScreen(family: Family, p: Person, f: Folder, apps: List<TvApp>?, repo: AppRepo, onBack: () -> Unit) {
    BackHandler { onBack() }
    val sky = LocalSky.current
    val mine = apps.orEmpty().filter { p.mayOpen(it.pkg) && folderOf(it, family.moved) == f }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        NeonText(f.label, Color(f.neon), displaySize(Size.TITLE).us, Modifier.padding(top = PAGE_TOP.u, start = PAGE_X.u), daylit = sky.look.daylit)
        AppGrid(mine, repo, Modifier.padding(top = 280.u), centered = mine.size < 5)
    }
}

/** More than one VPN app on this TV: choose which to open. */
@Composable
fun VpnAppsScreen(apps: List<TvApp>, repo: AppRepo, onBack: () -> Unit) {
    BackHandler { onBack() }
    Box(Modifier.fillMaxSize()) {
        Scrim()
        Headline("Which VPN?", modifier = Modifier.padding(top = PAGE_TOP.u, start = PAGE_X.u))
        AppGrid(apps, repo, Modifier.padding(top = 280.u), centered = apps.size < 5)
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
            val locale: Locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
            week.byDay.forEachIndexed { d, ms ->
                val day = DayOfWeek.of(d + 1)
                val fullName = day.getDisplayName(java.time.format.TextStyle.FULL, locale)
                val initial = day.getDisplayName(java.time.format.TextStyle.NARROW, locale)
                val dayDesc = when {
                    d == today -> "$fullName, today, ${durText(ms)}"
                    d < today -> "$fullName, ${durText(ms)}"
                    else -> fullName
                }
                Column(
                    Modifier.widthIn(min = 28.u).clearAndSetSemantics { contentDescription = dayDesc },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.u),
                ) {
                    Box(Modifier.height(44.u), contentAlignment = Alignment.BottomCenter) {
                        val h = if (d > today) 6f else (6f + 38f * ms / maxDay)
                        Box(Modifier.width(14.u).height(h.u).clip(dayBarShape).background(
                            when { d == today -> PINK; d < today -> INK.copy(alpha = .55f); else -> INK.copy(alpha = .15f) }
                        ))
                    }
                    Words(initial, 26, if (d == today) INK else QUIET.copy(alpha = if (d > today) .5f else 1f), bold = d == today, center = true)
                }
            }
        }
    }
}

/** A viewer's successful unlock must never erase failed caretaker attempts. */
internal fun profileLock(restricted: Boolean, id: String) = if (restricted) "viewer_$id" else "pin"
