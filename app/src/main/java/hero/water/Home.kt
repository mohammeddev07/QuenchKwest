package hero.water

import androidx.compose.material3.SheetState
import androidx.compose.foundation.layout.ColumnScope
import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.border
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

fun layersOf(entries: List<Entry>, goal: Int, p: Profile = Profile()): List<Pair<Drink, Float>> {
    val out = mutableListOf<Pair<Drink, Float>>()
    for (e in entries) {
        val f = p.effectiveMl(e) / goal.toFloat()
        val last = out.lastOrNull()
        if (last?.first == e.drink) out[out.lastIndex] = e.drink to (last.second + f) else out += e.drink to f
    }
    return out
}

@Composable
fun LogFeedback(host: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(host, modifier) { data ->
        Snackbar(
            modifier = Modifier.padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.inverseSurface,
            action = {
                data.visuals.actionLabel?.let {
                    TextButton(onClick = data::performAction) {
                        Text(it, color = MaterialTheme.colorScheme.inversePrimary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            },
        ) {
            Text(data.visuals.message, color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun Home(p: Profile, store: Store, onProfile: (Profile) -> Unit, onToggleTheme: (Offset) -> Unit = { onProfile(p.copy(dark = !p.dark)) }) {
    var day by remember { mutableStateOf(LocalDate.now()) }
    var entries by remember { mutableStateOf(store.today()) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableStateOf(LocalTime.now()) }
    LifecycleResumeEffect(Unit) { now = LocalTime.now(); day = LocalDate.now(); entries = store.today(); onPauseOrDispose {} }
    val synced = Sync.version.intValue
    LaunchedEffect(synced) { if (synced > 0) entries = store.today() }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = LocalTime.now(); if (LocalDate.now() != day) { day = LocalDate.now(); entries = store.today() } } }
    var rev by remember { mutableIntStateOf(0) }
    val history = remember(entries, rev, p.goalMl, synced, day) { store.history() }
    val streak = currentStreak(history.keys)
    var drink by remember { mutableStateOf(store.last.first.takeIf { it == Drink.Water || it !in p.hiddenDrinks } ?: Drink.Water) }
    LaunchedEffect(p.hiddenDrinks) { if (drink != Drink.Water && drink in p.hiddenDrinks) drink = Drink.Water }
    var amount by remember(p.units) { mutableIntStateOf(store.last.second) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    val historyPage = rememberPage(showHistory)
    val settingsPage = rememberPage(settings)
    val playing = !historyPage.covering && !settingsPage.covering
    var slosh by remember { mutableIntStateOf(0) }
    var catAnim by remember { mutableStateOf<CatAnim?>(null) }
    var burst by remember { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf<Pair<LocalDate, Entry>?>(null) }
    var showCatHint by remember { mutableStateOf(!store.sawCatHint) }
    val toasts = rememberToastStackState()
    val haptic = LocalHapticFeedback.current
    val undoLabel = stringResource(R.string.home_undo)
    val addedLabel = stringResource(R.string.home_added)

    val todayGoal = remember(day, rev, p.goalMl, synced) { store.goalOn(day) }
    val total = entries.sumOf { p.effectiveMl(it) }
    val progress = total / todayGoal.toFloat()
    fun reload() {
        val shown = entries.toMutableList()
        day = LocalDate.now()
        entries = store.today().map { e ->
            val i = shown.indexOfFirst { it.at == e.at && it.drink == e.drink && it.ml == e.ml }
            if (i < 0) e else e.copy(id = shown.removeAt(i).id)
        }
        rev++
    }
    fun change(on: LocalDate, old: Entry?, new: Entry?) =
        store.change(on, old, new, store.goalOn(on)).also { reload() }

    fun add(d: Drink, ml: Int, fromPicker: Boolean = false) {
        val on = LocalDate.now()
        val e = Entry(LocalTime.now().withNano(0), d, ml)
        val before = store.today()
        val wasDone = before.sumOf { p.effectiveMl(it) }
        val goal = store.goalOn(on)
        val added = change(on, null, e).first { it.id == e.id }
        store.last = d to ml
        slosh++; catAnim = CatAnim.Jump
        if (fromPicker) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        if (wasDone < goal && wasDone + p.effectiveMl(e) >= goal) burst++
        val msg = "$addedLabel ${p.units.format(ml)} ${d.label.lowercase()}"
        toasts.show(msg, undoLabel) { change(on, added, null) }
    }
    fun remove(on: LocalDate, e: Entry) {
        change(on, e, null)
        toasts.show("Removed ${p.units.format(e.ml)} ${e.drink.label.lowercase()}", undoLabel) { change(on, null, e) }
    }
    fun dismissCatHint() {
        if (showCatHint) {
            store.sawCatHint = true
            showCatHint = false
        }
    }
    fun toggleBoost() {
        val next = if (todayGoal > p.goalMl) p.goalMl else p.goalMl + 350
        store.setDayGoal(day, next)
        reload()
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 600.dp && maxWidth > maxHeight
        val artHeight = if (wide) (maxHeight * .44f).coerceIn(150.dp, 280.dp) else (maxHeight * .34f).coerceIn(180.dp, 340.dp)
        val hiddenModifier = if (showHistory || settings) Modifier.clearAndSetSemantics {} else Modifier
        if (wide) {
            Row(Modifier.fillMaxSize().statusBarsPadding().then(hiddenModifier)) {
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
                    Header(now.hour, day, streak, entries.isNotEmpty(), p.dark, playing, slosh, onToggleTheme, { settings = true }) { showHistory = true }
                    Box(Modifier.fillMaxWidth().height(artHeight), contentAlignment = Alignment.BottomCenter) {
                        VesselArt(p.buddy, progress, Modifier.padding(bottom = 8.dp).sizeIn(maxWidth = 220.dp, maxHeight = artHeight - 20.dp).semantics {
                            contentDescription = "${p.buddy.title}, ${percentOf(total, todayGoal)} percent full"
                        }, slosh = slosh, layers = remember(entries, todayGoal, p.hydrationOverrides) { layersOf(entries, todayGoal, p) }, playing = playing)
                        RoamingCat(catAnim, mood = moodOf(p.copy(goalMl = todayGoal), total, now), replayKey = slosh, onDone = { catAnim = null }, Modifier.padding(bottom = 8.dp), playing) {
                            dismissCatHint()
                            catAnim = if (awake(p)) CatAnim.Jump else CatAnim.Wake; slosh++
                        }
                        Burst(burst, listOf(p.buddy.accent, p.buddy.liquid, Color(0xFFFFC44D), Color(0xFF7FD3F7), Color(0xFFE35D8F)), Modifier.fillMaxSize())
                    }
                    if (showCatHint) {
                        Text(
                            "Double-tap ${p.buddy.cat} to play · hold to pet",
                            Modifier.fillMaxWidth().clickable { dismissCatHint() }.padding(horizontal = 24.dp, vertical = 4.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                        )
                    }
                    Stats(p, total, todayGoal)
                    GoalBoostPill(p, todayGoal, ::toggleBoost)
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)) {
                        item {
                            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.home_todays_sips), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                                TextButton({ showHistory = true }) {
                                    Text(stringResource(R.string.home_history), style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.primary))
                                }
                            }
                            if (entries.isEmpty()) Text(stringResource(R.string.home_empty_hint),
                                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 24.dp))
                        }
                        items(entries.reversed(), key = { it.id }) { e ->
                            SwipeDeleteCollapseRow(
                                key = e.id,
                                onDelete = { remove(day, e) },
                                modifier = Modifier.animateItem(),
                            ) { triggerDelete ->
                                LogRow(e, p, onEdit = { editing = day to e }, onRemove = triggerDelete)
                            }
                        }
                        if (entries.isNotEmpty()) item {
                            Text(stringResource(R.string.home_row_hint), Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                        }
                    }
                    ToastStack(toasts)
                    HomeBottomBar(
                        p = p,
                        drink = drink,
                        amount = amount,
                        onOpenSheet = { sheet = true },
                        onStepAmount = { dir -> amount = p.units.stepDrink(amount, dir) },
                        onAdd = { add(drink, amount) },
                        onQuickAdd = { preset -> add(preset.drink, preset.ml) },
                    )
                }
            }
        } else {
            Column(Modifier.widthIn(max = 640.dp).fillMaxSize().statusBarsPadding().then(hiddenModifier)) {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item { Header(now.hour, day, streak, entries.isNotEmpty(), p.dark, playing, slosh, onToggleTheme, { settings = true }) { showHistory = true } }
                    item {
                        Box(Modifier.fillMaxWidth().height(artHeight), contentAlignment = Alignment.BottomCenter) {
                            VesselArt(p.buddy, progress, Modifier.padding(bottom = 8.dp).sizeIn(maxWidth = 220.dp, maxHeight = artHeight - 20.dp).semantics {
                                contentDescription = "${p.buddy.title}, ${percentOf(total, todayGoal)} percent full"
                            }, slosh = slosh, layers = remember(entries, todayGoal, p.hydrationOverrides) { layersOf(entries, todayGoal, p) }, playing = playing)
                            RoamingCat(catAnim, mood = moodOf(p.copy(goalMl = todayGoal), total, now), replayKey = slosh, onDone = { catAnim = null }, Modifier.padding(bottom = 8.dp), playing) {
                                dismissCatHint()
                                catAnim = if (awake(p)) CatAnim.Jump else CatAnim.Wake; slosh++
                            }
                            Burst(burst, listOf(p.buddy.accent, p.buddy.liquid, Color(0xFFFFC44D), Color(0xFF7FD3F7), Color(0xFFE35D8F)), Modifier.fillMaxSize())
                        }
                        if (showCatHint) {
                            Text(
                                "Double-tap ${p.buddy.cat} to play · hold to pet",
                                Modifier.fillMaxWidth().clickable { dismissCatHint() }.padding(horizontal = 24.dp, vertical = 4.dp),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                            )
                        }
                    }
                    item {
                        Stats(p, total, todayGoal)
                        GoalBoostPill(p, todayGoal, ::toggleBoost)
                    }
                    item {
                        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.home_todays_sips), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                            TextButton({ showHistory = true }) {
                                Text(stringResource(R.string.home_history), style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.primary))
                            }
                        }
                        if (entries.isEmpty()) Text(stringResource(R.string.home_empty_hint),
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 24.dp))
                    }
                    items(entries.reversed(), key = { it.id }) { e ->
                        SwipeDeleteCollapseRow(
                            key = e.id,
                            onDelete = { remove(day, e) },
                            modifier = Modifier.animateItem(),
                        ) { triggerDelete ->
                            LogRow(e, p, onEdit = { editing = day to e }, onRemove = triggerDelete)
                        }
                    }
                    if (entries.isNotEmpty()) item {
                        Text(stringResource(R.string.home_row_hint), Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                    }
                }
                ToastStack(toasts)
                HomeBottomBar(
                    p = p,
                    drink = drink,
                    amount = amount,
                    onOpenSheet = { sheet = true },
                    onStepAmount = { dir -> amount = p.units.stepDrink(amount, dir) },
                    onAdd = { add(drink, amount) },
                    onQuickAdd = { preset -> add(preset.drink, preset.ml) },
                )
            }
        }
        androidx.compose.animation.AnimatedVisibility(historyPage,
            enter = slideInHorizontally(tween(380)) { it }, exit = slideOutHorizontally(tween(320)) { it }) {
            History(p, store, history, onChanged = { rev++; entries = store.today() }) { showHistory = false }
        }
        androidx.compose.animation.AnimatedVisibility(settingsPage,
            enter = slideInHorizontally(tween(380)) { it }, exit = slideOutHorizontally(tween(320)) { it }) {
            SettingsPage(p, store, onProfile, onToggleTheme) { settings = false }
        }
    }

    if (sheet) DrinkSheet(p.units, drink, amount, at = null, presets = p.presets, onPresets = { onProfile(p.copy(presets = it)) },
        onDismiss = { sheet = false }, onDelete = null, visibleDrinks = p.visibleDrinks(), hydrationOf = p::hydrationOf) { d, ml, _ ->
        drink = d; amount = ml; sheet = false; add(d, ml, fromPicker = true)
    }
    editing?.let { (on, old) ->
        DrinkSheet(p.units, old.drink, old.ml, old.at, date = on, onDismiss = { editing = null }, onDelete = { editing = null; remove(on, old) },
            visibleDrinks = p.visibleDrinks(), hydrationOf = p::hydrationOf) { d, ml, at ->
            editing = null
            val time = at ?: old.at
            change(on, old, Entry(if (on == LocalDate.now()) minOf(time, LocalTime.now().withNano(0)) else time, d, ml))
        }
    }
}

@Composable
private fun Header(hour: Int, day: LocalDate, streak: Int, loggedToday: Boolean, dark: Boolean, playing: Boolean, wake: Int, onToggleTheme: (Offset) -> Unit, openSettings: () -> Unit, openHistory: () -> Unit) {
    val hello = when { hour < 5 -> "Up late"; hour < 12 -> "Good morning"; hour < 18 -> "Good afternoon"; else -> "Good evening" }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val haptic = LocalHapticFeedback.current
    var toggleCenter by remember { mutableStateOf(Offset.Zero) }
    Row(Modifier.padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            DecodeText(hello, style = MaterialTheme.typography.titleLarge)
            Text(day.format(DateTimeFormatter.ofPattern("EEEE, MMM d")), style = MaterialTheme.typography.bodyMedium)
        }
        val bump = remember { Animatable(1f) }
        LaunchedEffect(streak, loggedToday) { if (loggedToday) { bump.snapTo(1.25f); bump.animateTo(1f, spring(.35f, Spring.StiffnessMediumLow)) } }
        val (src, s) = rememberSquish()
        val pillBg = when {
            !loggedToday -> MaterialTheme.colorScheme.surface
            dark -> Color(0xFF3A2416)
            else -> Color(0xFFFFE9D6)
        }
        val pillBorder = when {
            !loggedToday -> MaterialTheme.colorScheme.outline
            dark -> Color(0xFF6B3D1F)
            else -> Color(0xFFFFC9A3)
        }
        val pillInk = when {
            !loggedToday -> muted
            dark -> Color(0xFFFFB273)
            else -> Color(0xFF993C08)
        }
        Surface(openHistory, Modifier.scale(s * bump.value).semantics { contentDescription = "$streak day streak. Open history" },
            shape = CircleShape, color = pillBg, border = BorderStroke(1.dp, pillBorder),
            interactionSource = src) {
            Row(Modifier.padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Flame(lit = loggedToday, Modifier.height(24.dp), playing, wake)
                Spacer(Modifier.width(4.dp))
                RollingNumber(streak, MaterialTheme.typography.titleMedium.copy(color = pillInk))
            }
        }
        IconButton(
            if (dark) "Switch to light mode" else "Switch to dark mode",
            onClick = { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick); onToggleTheme(toggleCenter) },
            modifier = Modifier.onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                toggleCenter = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
            },
        ) { ThemeGlyph(dark) }
        var spins by remember { mutableIntStateOf(0) }
        val turn by animateFloatAsState(spins * 90f, spring(.6f, Spring.StiffnessLow), label = "gear")
        IconButton("Settings", { spins++; openSettings() }) { Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn }) { GearGlyph() } }
    }
}

@Composable
private fun ThemeGlyph(dark: Boolean) {
    val ink = MaterialTheme.colorScheme.onSurface
    val morph by animateFloatAsState(if (dark) 1f else 0f, spring(.65f, Spring.StiffnessMediumLow), label = "themeMorph")
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val m = morph.coerceIn(0f, 1f)
        val c = center
        val r = size.minDimension / 2f
        val sw = 2.dp.toPx()
        val coreR = r * (0.86f - 0.40f * m)
        val body = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(c.x - coreR, c.y - coreR, c.x + coreR, c.y + coreR))
        }
        val cutoutR = r * 0.72f * (1f - m)
        val shape = if (cutoutR > 0.5f) {
            val cutCenter = Offset(c.x + r * (0.40f + 0.85f * m), c.y - r * (0.34f + 0.85f * m))
            val cutout = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(cutCenter.x - cutoutR, cutCenter.y - cutoutR, cutCenter.x + cutoutR, cutCenter.y + cutoutR))
            }
            Path.combine(PathOperation.Difference, body, cutout)
        } else body
        drawPath(shape, ink)
        if (m > 0.15f) {
            val rayT = ((m - 0.15f) / 0.85f).coerceIn(0f, 1f)
            val inner = r * 0.68f
            val outer = inner + r * 0.30f * rayT
            val spin = m * 45.0
            for (i in 0 until 8) {
                val rad = Math.toRadians(i * 45.0 + spin)
                val dx = kotlin.math.cos(rad).toFloat()
                val dy = kotlin.math.sin(rad).toFloat()
                drawLine(ink.copy(alpha = rayT), Offset(c.x + dx * inner, c.y + dy * inner), Offset(c.x + dx * outer, c.y + dy * outer), sw, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun GearGlyph() {
    val ink = MaterialTheme.colorScheme.onSurface
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val sw = 2.dp.toPx()
        val c = center
        val outer = size.minDimension / 2 - sw / 2
        val root = outer * .74f
        fun at(r: Float, deg: Double) = androidx.compose.ui.geometry.Offset(
            c.x + r * kotlin.math.cos(Math.toRadians(deg)).toFloat(), c.y + r * kotlin.math.sin(Math.toRadians(deg)).toFloat())
        val gear = androidx.compose.ui.graphics.Path().apply {
            for (i in 0 until 8) {
                val a = i * 45.0
                val p0 = at(root, a - 17)
                if (i == 0) moveTo(p0.x, p0.y) else lineTo(p0.x, p0.y)
                listOf(at(outer, a - 9), at(outer, a + 9), at(root, a + 17)).forEach { lineTo(it.x, it.y) }
            }
            close()
        }
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(sw, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        drawPath(gear, ink, style = stroke)
        drawCircle(ink, outer * .3f, c, style = stroke)
    }
}

@Composable
private fun SyncCard() {
    val activity = LocalActivity.current ?: return
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(Sync.user) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(18.dp)) {
            val u = user
            if (u == null) {
                Text("Keep your history safe", style = MaterialTheme.typography.titleMedium)
                Text("Sign in with Google to back up your drinks and sync them across your devices.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(14.dp))
                ProgressMorphButton(
                    text = "Sign in with Google",
                    doneText = "Signed in",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    busy = busy,
                ) {
                    busy = true; error = null
                    scope.launch {
                        try { Sync.signIn(activity); user = Sync.user }
                        catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (_: androidx.credentials.exceptions.GetCredentialCancellationException) {}
                        catch (_: androidx.credentials.exceptions.NoCredentialException) { error = "No Google account on this phone. Add one in system Settings → Accounts." }
                        catch (e: Exception) { error = "Couldn’t sign in. Check your connection and try again." }
                        busy = false
                    }
                }
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                val syncState = Sync.state.value
                val lastAt = Sync.lastSyncedAt.longValue
                val okColor = if (LocalDarkTheme.current) Color(0xFF6CD49B) else Color(0xFF206541)
                val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
                val (statusText, statusColor) = when (syncState) {
                    SyncState.Syncing -> "Syncing…" to mutedColor
                    SyncState.Offline -> "Offline · will sync when connected" to mutedColor
                    SyncState.Synced -> {
                        val label = if (lastAt == 0L || System.currentTimeMillis() - lastAt < 60_000L) "Synced just now"
                        else "Synced · ${Instant.ofEpochMilli(lastAt).atZone(ZoneId.systemDefault()).toLocalTime().format(clock)}"
                        label to okColor
                    }
                    SyncState.Idle -> "Signed in" to okColor
                }
                Avatar(u)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(u.displayName ?: "Signed in", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(u.email ?: "", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Text(statusText, style = MaterialTheme.typography.labelMedium.copy(color = statusColor))
                }
                TextButton({
                    busy = true
                    error = null
                    scope.launch {
                        try { Sync.signOut(activity) }
                        catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (_: Exception) {
                            error = if (Sync.user == null) "Signed out. Google may suggest this account next time."
                                else "Couldn’t sign out. Try again."
                        } finally { user = Sync.user; busy = false }
                    }
                }, enabled = !busy) {
                    Text(if (busy) "Signing out…" else "Sign out", style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                }
            }
            error?.let { Text(it, style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.error), modifier = Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }) }
        }
    }
}

private val avatars = HashMap<String, ImageBitmap>()

@Composable
private fun Avatar(u: com.google.firebase.auth.FirebaseUser) {
    val url = u.photoUrl?.toString()?.replace("=s96-c", "=s192-c")
    val photo by produceState(url?.let(avatars::get), url) {
        if (value == null && url != null) value = withContext(Dispatchers.IO) {
            runCatching { java.net.URL(url).openStream().use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
        }?.also { avatars[url] = it }
    }
    val img = photo
    SkeletonHandoff(
        ready = url == null || img != null,
        modifier = Modifier.size(48.dp).clip(CircleShape),
        skeleton = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) },
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = .15f)), contentAlignment = Alignment.Center) {
            if (img != null) Image(img, contentDescription = "Profile picture", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text((u.displayName ?: u.email ?: "?").take(1).uppercase(), style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.primary))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeroSheet(onDismiss: () -> Unit, state: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismiss, Modifier.statusBarsPadding().padding(top = 8.dp), sheetState = state, containerColor = MaterialTheme.colorScheme.background, content = content)
}

@Composable
private fun SettingsPage(p: Profile, store: Store, onProfile: (Profile) -> Unit, onToggleTheme: (Offset) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val haptic = LocalHapticFeedback.current
    var switchCenter by remember { mutableStateOf(Offset.Zero) }
    val ctx = LocalContext.current
    val nm = remember { ctx.getSystemService(NotificationManager::class.java) }
    var allowed by remember { mutableStateOf(nm.areNotificationsEnabled()) }
    var denied by remember { mutableStateOf(false) }
    var channelEnabled by remember { mutableStateOf(Reminder.enabled(ctx)) }
    var customizeDrinks by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        allowed = nm.areNotificationsEnabled()
        val available = Reminder.enabled(ctx)
        if (available != channelEnabled && p.reminders) Reminder.refresh(ctx)
        channelEnabled = available
        onPauseOrDispose {}
    }
    val scope = rememberCoroutineScope()
    var importStatus by remember { mutableStateOf<String?>(null) }
    var importError by remember { mutableStateOf(false) }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                importStatus = "Importing…"
                importError = false
                val result = withContext(Dispatchers.IO) { runCatching { importFromUri(ctx, uri, store) } }
                result.onSuccess { count ->
                    Sync.version.intValue++
                    importStatus = if (count == 1) "Imported 1 drink" else "Imported $count drinks"
                }.onFailure {
                    importError = true
                    importStatus = "Couldn’t import that file. Choose a QuenchKwest JSON export."
                }
            }
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        allowed = ok; denied = !ok; channelEnabled = Reminder.enabled(ctx)
        if (ok) onProfile(p.copy(reminders = true))
    }
    fun openChannel() {
        ctx.startActivity(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, Reminder.channel(ctx)))
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(stringResource(R.string.back), onBack) { Chevron(left = true) }
            Text(stringResource(R.string.settings_title), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 28.dp)) {
            GoalSettings(p, onProfile)

            SettingsHeading(stringResource(R.string.settings_your_buddy))
            BuddyPicker(p.buddy) { onProfile(p.copy(buddy = it)) }
            Text("On Home, double-tap your cat to play or hold to pet.",
                Modifier.padding(start = 4.dp, top = 8.dp), style = MaterialTheme.typography.bodyMedium)

            SettingsHeading(stringResource(R.string.settings_preferences))
            SettingsGroup {
                Row(Modifier.fillMaxWidth().toggleable(p.dark, role = Role.Switch) {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onToggleTheme(switchCenter)
                }.heightIn(min = 60.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_dark_mode), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Switch(p.dark, null, Modifier.onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        switchCenter = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                    }, colors = SwitchDefaults.colors(uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant, uncheckedTrackColor = MaterialTheme.colorScheme.surface))
                }
                SettingsDivider()
                UnitSetting(stringResource(R.string.settings_volume), Units.entries.map { it.label }, p.units.ordinal) {
                    onProfile(p.copy(units = Units.entries[it]))
                }
                SettingsDivider()
                UnitSetting(stringResource(R.string.settings_weight), listOf("kg", "lb"), if (p.lb) 1 else 0) {
                    onProfile(p.copy(lb = it == 1))
                }
                SettingsDivider()
                SettingsAction(
                    stringResource(R.string.settings_customize_drinks),
                    stringResource(R.string.settings_customize_drinks_detail),
                ) { customizeDrinks = true }
            }

            SettingsHeading(stringResource(R.string.settings_schedule_reminders))
            SettingsGroup {
                ScheduleEditor(p, onProfile)
                SettingsDivider()
                val active = p.reminders && allowed && channelEnabled
                Row(Modifier.fillMaxWidth().toggleable(active, role = Role.Switch) {
                    when {
                        !allowed -> ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                        !channelEnabled -> openChannel()
                        else -> onProfile(p.copy(reminders = it))
                    }
                }.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Drink reminders", style = MaterialTheme.typography.titleMedium)
                        Text("Only when you’re behind pace, timed around when you usually drink. Each drink gives you 2 quiet hours.", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(active, null, colors = SwitchDefaults.colors(uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant, uncheckedTrackColor = MaterialTheme.colorScheme.surface))
                }
                if (allowed) {
                    SettingsDivider()
                    SettingsAction("Sound and vibration", if (channelEnabled) null else "Blocked in Android settings", ::openChannel)
                } else if (p.reminders || denied) {
                    SettingsAction("Open notification settings", "Notifications are off for QuenchKwest.") {
                        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
                    }
                }
            }
            if (Health.supported) HealthCard(store)

            SettingsHeading(stringResource(R.string.settings_account_data))
            SettingsGroup {
                SyncCard()
                SettingsDivider()
                SettingsAction(
                    stringResource(R.string.settings_export_json),
                    stringResource(R.string.settings_export_json_detail),
                ) { shareExport(ctx, store) }
                SettingsDivider()
                SettingsAction(
                    stringResource(R.string.settings_export_csv),
                    stringResource(R.string.settings_export_csv_detail),
                ) { shareCsvExport(ctx, store) }
                SettingsDivider()
                SettingsAction("Import backup", "Restore drinks from a QuenchKwest JSON file.") {
                    importPicker.launch(arrayOf("application/json", "*/*"))
                }
                importStatus?.let { status ->
                    Text(
                        status,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = if (importError) MaterialTheme.colorScheme.error
                            else if (LocalDarkTheme.current) Color(0xFF6CD49B) else Color(0xFF206541),
                        ),
                        modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 14.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            SettingsHeading(stringResource(R.string.settings_app_updates))
            SettingsGroup { AppUpdates() }
        }
        }
        }
    }
    if (customizeDrinks) DrinkCustomizeSheet(p, onProfile) { customizeDrinks = false }
}

@Composable
private fun SettingsHeading(title: String) {
    Text(title, Modifier.padding(start = 4.dp, top = 22.dp, bottom = 10.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) { Column(content = content) }
}

@Composable
fun SettingsDivider() = HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outline)

@Composable
private fun SettingsAction(label: String, detail: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        Box(Modifier.size(16.dp)) { Chevron(left = false, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun ScheduleTime(label: String, time: LocalTime, note: String? = null, onClick: () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 17.dp), horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.padding(end = 8.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        Text(timeLabel(time), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun UnitSetting(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically,
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, Modifier.padding(end = 10.dp), style = MaterialTheme.typography.titleMedium)
        Segmented(options, selected, onSelect = onSelect)
    }
}

@Composable
private fun BuddyPicker(current: Buddy, pick: (Buddy) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Buddy.entries.forEach { buddy ->
            val selected = buddy == current
            val shape = RoundedCornerShape(20.dp)
            Column(
                Modifier.weight(1f).clip(shape)
                    .background(if (selected) lerp(MaterialTheme.colorScheme.surface, primary, if (LocalDarkTheme.current) .16f else .09f) else MaterialTheme.colorScheme.surface)
                    .border(if (selected) 2.dp else 1.dp, if (selected) primary else MaterialTheme.colorScheme.outline, shape)
                    .selectable(selected, role = Role.RadioButton) { pick(buddy) }
                    .semantics { contentDescription = buddy.title }
                    .padding(vertical = 12.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.height(48.dp), contentAlignment = Alignment.BottomCenter) { VesselArt(buddy, .68f, Modifier.sizeIn(maxWidth = 48.dp, maxHeight = 48.dp)) }
                Text(buddy.cat, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium,
                    color = if (selected) primary else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun HealthCard(store: Store) {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(store.health && Health.granted(ctx)) }
    var denied by remember { mutableStateOf(false) }
    fun share() { store.health = true; on = true; denied = false; Health.mirrorAll(ctx) }
    LifecycleResumeEffect(Unit) { on = store.health && Health.granted(ctx); onPauseOrDispose {} }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) share() else denied = true }
    SettingsHeading("Health Connect")
    OptionCard(false, { if (on) { store.health = false; on = false } else ask.launch(Health.PERMISSION) }, Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Share my drinks", style = MaterialTheme.typography.titleMedium)
                Text("Send them to Health Connect for other health apps. Nothing is read.", style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.width(12.dp))
            Switch(on, null, colors = SwitchDefaults.colors(uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant, uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant, uncheckedTrackColor = MaterialTheme.colorScheme.surface))
        }
    }
    if (on && Health.behind.value) {
        TextButton({ Health.retry(ctx) }) {
            Text("Sync pending · Retry", style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.primary))
        }
    }
    if (denied) TextButton({
        ctx.startActivity(Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS").putExtra(Intent.EXTRA_PACKAGE_NAME, ctx.packageName))
    }) { Text("Permission needed. Allow it in Health Connect ›", style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.error)) }
}

@Composable
private fun HomeBottomBar(
    p: Profile,
    drink: Drink,
    amount: Int,
    onOpenSheet: () -> Unit,
    onStepAmount: (Int) -> Unit,
    onAdd: () -> Unit,
    onQuickAdd: (Preset) -> Unit,
) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(32.dp, 32.dp, 0.dp, 0.dp), shadowElevation = if (LocalDarkTheme.current) 0.dp else 12.dp) {
        Column(Modifier.navigationBarsPadding()) {
            if (p.presets.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    p.presets.forEach { preset ->
                        val label = if (preset.name.isNotBlank()) "${preset.name} · ${p.units.format(preset.ml)}"
                        else "${preset.drink.label} ${p.units.format(preset.ml)}"
                        Surface(
                            onClick = { onQuickAdd(preset) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Row(Modifier.heightIn(min = 36.dp).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Droplet(preset.drink.color, Modifier.height(14.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 350.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.7f)
                FlowRow(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (p.presets.isNotEmpty()) 10.dp else 16.dp, bottom = 16.dp),
                    maxItemsInEachRow = if (stacked) 1 else 2,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val (src, s) = rememberSquish()
                    Surface(onOpenSheet, Modifier.weight(1f).heightIn(min = 60.dp).scale(s)
                        .semantics { contentDescription = "${drink.label}, change drink and amount" },
                        shape = RoundedCornerShape(30.dp), color = MaterialTheme.colorScheme.surfaceVariant, interactionSource = src) {
                        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Droplet(drink.color, Modifier.height(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(drink.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f, fill = false))
                            Text(" ▾", style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                        }
                    }
                    ProgressMorphButton(
                        text = "Add ${p.units.format(amount)}",
                        doneText = "Added",
                        modifier = Modifier.weight(1f),
                        onDragStep = onStepAmount,
                        onClick = onAdd,
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalBoostPill(p: Profile, todayGoal: Int, onToggle: () -> Unit) {
    val boosted = todayGoal > p.goalMl
    val label = if (boosted) "Active day (+${p.units.format(todayGoal - p.goalMl)}) · Reset"
    else "+ ${p.units.format(350)} active day"
    val primary = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
        Surface(
            onClick = onToggle,
            shape = CircleShape,
            color = if (boosted) lerp(MaterialTheme.colorScheme.surface, primary, if (LocalDarkTheme.current) .18f else .11f) else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, if (boosted) primary else MaterialTheme.colorScheme.outline),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium.copy(color = if (boosted) primary else MaterialTheme.colorScheme.onSurfaceVariant),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun Stats(p: Profile, total: Int, goal: Int = p.goalMl) {
    val remaining = goal - total
    val left = if (p.units == Units.FlOz && remaining < Units.FlOz.toMl(1)) "less than 1 fl oz to go" else "${p.units.format(remaining)} to go"
    val status = if (remaining <= 0) "Goal reached! ${p.buddy.cat} is purring." else "${p.units.amount(total)} of ${p.units.format(goal)} · $left"
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        NumberOdometer(
            "${percentOf(total, goal)}%",
            style = MaterialTheme.typography.displayLarge.copy(color = MaterialTheme.colorScheme.primary),
            modifier = Modifier.clearAndSetSemantics { contentDescription = "${p.units.format(total)} of ${p.units.format(goal)}" },
        )
        AnimatedContent(status, transitionSpec = { (fadeIn() + slideInVertically { it }) togetherWith (fadeOut() + slideOutVertically { -it }) }, label = "mood") {
            Text(it, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
    }
}

private val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")

@Composable
private fun LogRow(e: Entry, p: Profile, onEdit: () -> Unit, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth()
        .clickable(onClickLabel = "Edit", onClick = onEdit)
        .semantics { customActions = listOf(CustomAccessibilityAction("Delete") { onRemove(); true }) }
        .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(e.drink.color.copy(alpha = .15f)), contentAlignment = Alignment.Center) {
            Droplet(e.drink.color, Modifier.height(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(e.drink.label, style = MaterialTheme.typography.titleMedium)
            val h = p.hydrationOf(e.drink)
            Text(e.at.format(clock) + if (h < 1f) " · counts ${p.units.format(p.effectiveMl(e))}" else "", style = MaterialTheme.typography.bodyMedium)
        }
        Text(p.units.format(e.ml), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrinkCustomizeSheet(p: Profile, onProfile: (Profile) -> Unit, onDismiss: () -> Unit) {
    HeroSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(stringResource(R.string.drinks_customize_title), style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.drinks_customize_note), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            SettingsGroup {
                Drink.entries.forEachIndexed { index, k ->
                    if (index > 0) SettingsDivider()
                    val visible = k == Drink.Water || k !in p.hiddenDrinks
                    val pct = (p.hydrationOf(k) * 100f).roundToInt().coerceIn(50, 100)
                    val defaultPct = (k.hydration * 100f).roundToInt()
                    fun stepHydration(delta: Int) {
                        val nextPct = (pct + delta).coerceIn(50, 100)
                        val nextOverrides = if (nextPct == defaultPct) p.hydrationOverrides - k else p.hydrationOverrides + (k to nextPct / 100f)
                        onProfile(p.copy(hydrationOverrides = nextOverrides))
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.graphicsLayer { alpha = if (visible) 1f else .45f }) {
                            Droplet(k.color, Modifier.height(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(k.label, Modifier.weight(1f).graphicsLayer { alpha = if (visible) 1f else .45f }, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton({ stepHydration(-5) }, enabled = pct > 50,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(36.dp).semantics { contentDescription = "Decrease ${k.label} hydration" }) {
                                Text("−", style = MaterialTheme.typography.titleMedium.copy(color = Color.Unspecified))
                            }
                            Text("$pct%", Modifier.widthIn(min = 38.dp), textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelLarge.copy(color = if (pct != defaultPct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface))
                            TextButton({ stepHydration(5) }, enabled = pct < 100,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(36.dp).semantics { contentDescription = "Increase ${k.label} hydration" }) {
                                Text("+", style = MaterialTheme.typography.titleMedium.copy(color = Color.Unspecified))
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        if (k != Drink.Water) {
                            Switch(
                                checked = visible,
                                onCheckedChange = { show ->
                                    val nextHidden = if (show) p.hiddenDrinks - k else p.hiddenDrinks + k
                                    onProfile(p.copy(hiddenDrinks = nextHidden))
                                },
                                colors = SwitchDefaults.colors(
                                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    uncheckedTrackColor = MaterialTheme.colorScheme.surface,
                                ),
                            )
                        } else {
                            Spacer(Modifier.width(52.dp))
                        }
                    }
                }
            }
            if (p.hiddenDrinks.isNotEmpty() || p.hydrationOverrides.isNotEmpty()) {
                TextButton(
                    onClick = { onProfile(p.copy(hiddenDrinks = emptySet(), hydrationOverrides = emptyMap())) },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                ) {
                    Text(stringResource(R.string.drinks_reset_defaults), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrinkSheet(
    units: Units,
    current: Drink,
    amount: Int,
    at: LocalTime?,
    date: LocalDate? = null,
    presets: List<Preset> = emptyList(),
    onPresets: ((List<Preset>) -> Unit)? = null,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    visibleDrinks: List<Drink> = Drink.entries,
    hydrationOf: (Drink) -> Float = { it.hydration },
    onSave: (Drink, Int, LocalTime?) -> Unit,
) {
    var d by rememberSaveable { mutableStateOf(current) }
    var ml by rememberSaveable { mutableIntStateOf(amount) }
    var time by rememberSaveable { mutableStateOf(at) }
    var future by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    val shown = remember(visibleDrinks, d) {
        if (d in visibleDrinks) visibleDrinks else (visibleDrinks + d).sortedBy { it.ordinal }
    }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    fun close(then: () -> Unit) { if (!closing) { closing = true; scope.launch { try { sheet.hide(); then() } finally { closing = false } } } }
    HeroSheet(onDismiss, sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).animateContentSize()) {
            val title = when { onDelete != null -> "Edit drink"; at != null -> "Add a drink"; else -> "What are you drinking?" }
            Text(title, style = MaterialTheme.typography.headlineLarge)
            date?.let { Text(it.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy")), style = MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(16.dp))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = (maxWidth.value / (82 * LocalDensity.current.fontScale)).toInt().coerceIn(1, 5)
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    shown.chunked(columns).forEach { drinks ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            drinks.forEach { k ->
                                val selected = d == k
                                val shape = RoundedCornerShape(16.dp)
                                val primary = MaterialTheme.colorScheme.primary
                                Column(Modifier.weight(1f).clip(shape)
                                    .background(if (selected) lerp(MaterialTheme.colorScheme.surface, primary, if (LocalDarkTheme.current) .16f else .09f) else MaterialTheme.colorScheme.surface)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) primary else MaterialTheme.colorScheme.outline, shape)
                                    .selectable(selected, role = Role.RadioButton) { d = k }
                                    .padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Droplet(k.color, Modifier.height(22.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Text(k.label, style = MaterialTheme.typography.labelMedium.copy(color = if (selected) primary else MaterialTheme.colorScheme.onSurface), textAlign = TextAlign.Center)
                                }
                            }
                            repeat(columns - drinks.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            var raw by remember { mutableFloatStateOf(ml.toFloat()) }
            var slosh by remember { mutableIntStateOf(0) }
            var glassH by remember { mutableIntStateOf(1) }
            val haptic = LocalHapticFeedback.current
            fun pour(v: Float) {
                raw = v.coerceIn(25f, 1000f)
                val snapped = units.snap(raw)
                if (snapped != ml) { ml = snapped; haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
            }
            FlowRow(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                itemVerticalAlignment = Alignment.CenterVertically) {
                VesselArt(Buddy.Water, ml / 1000f, Modifier.height(160.dp).onSizeChanged { glassH = it.height }
                    .draggable(rememberDraggableState { dy -> pour(raw - dy / (glassH * .8f) * 1000f) }, Orientation.Vertical, onDragStopped = { slosh++ })
                    .semantics {
                        contentDescription = "Amount"
                        stateDescription = units.format(ml)
                        progressBarRangeInfo = ProgressBarRangeInfo(ml.toFloat(), units.snap(0f).toFloat()..units.snap(1000f).toFloat(),
                            steps = if (units == Units.Ml) 38 else 32)
                        setProgress { pour(it); true }
                    }, slosh = slosh, layers = listOf(d to 1f), stiffness = Spring.StiffnessMedium)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(units.format(ml), style = MaterialTheme.typography.headlineLarge)
                    Text("${units.format((ml * hydrationOf(d)).roundToInt())} toward goal", style = MaterialTheme.typography.bodyMedium)
                    Row {
                        for (direction in listOf(-1, 1)) {
                            val next = units.stepDrink(ml, direction)
                            TextButton({ pour(next.toFloat()) }, enabled = next != ml,
                                modifier = Modifier.heightIn(min = 48.dp).semantics {
                                    contentDescription = if (direction < 0) "Decrease amount" else "Increase amount"
                                }) {
                                Text(if (direction < 0) "−" else "+", style = MaterialTheme.typography.titleLarge.copy(color = Color.Unspecified))
                            }
                        }
                    }
                    Text("Or drag the glass", style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                }
            }
            FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                units.guide.forEach { preset ->
                    val selected = ml == preset
                    Surface(selected = selected, onClick = { pour(preset.toFloat()) }, shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) {
                        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(units.format(preset), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            if (onDelete == null && at == null && onPresets != null) {
                var favs by remember(presets) { mutableStateOf(presets) }
                val pinned = favs.any { it.drink == d && it.ml == ml }
                val canPin = pinned || favs.size < 4
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextButton(
                        onClick = {
                            val next = if (pinned) favs.filterNot { it.drink == d && it.ml == ml }
                            else (favs + Preset(d, ml)).take(4)
                            favs = next
                            onPresets(next)
                        },
                        enabled = canPin,
                    ) {
                        Text(
                            when {
                                pinned -> "Pinned"
                                canPin -> "Pin as favorite"
                                else -> "4 favorites max"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (pinned) MaterialTheme.colorScheme.primary
                                else if (canPin) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            ),
                        )
                    }
                }
                if (favs.isNotEmpty()) {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        favs.forEach { fav ->
                            val label = if (fav.name.isNotBlank()) "${fav.name} · ${units.format(fav.ml)}"
                            else "${fav.drink.label} ${units.format(fav.ml)}"
                            Surface(
                                onClick = { d = fav.drink; pour(fav.ml.toFloat()) },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            ) {
                                Row(Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Droplet(fav.drink.color, Modifier.height(14.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                    Box(
                                        Modifier.padding(start = 4.dp).clip(CircleShape)
                                            .clickable {
                                                val next = favs.filterNot { it == fav }
                                                favs = next
                                                onPresets(next)
                                            }
                                            .semantics { contentDescription = "Remove $label" }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("×", style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            time?.let { t ->
                TimeRow("🕒", "Time", t) { pickTime = true }
                Spacer(Modifier.height(12.dp))
                if (pickTime) TimeDialog("Time", t, { pickTime = false }) { time = it; pickTime = false; future = false }
            }
            if (future) Text("Choose the current time or an earlier time today.", color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(bottom = 8.dp))
            Button({
                future = date == LocalDate.now() && time?.isAfter(LocalTime.now()) == true
                if (!future) close { onSave(d, ml, time) }
            }, Modifier.fillMaxWidth().heightIn(min = 60.dp), enabled = !closing, shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) {
                Text(if (onDelete != null) "Save changes" else "Add ${units.format(ml)} ${d.label.lowercase()}", style = MaterialTheme.typography.labelLarge)
            }
            onDelete?.let { delete ->
                TextButton({ close(delete) }, Modifier.fillMaxWidth().padding(top = 4.dp)) { Text("Delete drink", style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.error)) }
            }
        }
    }
}
