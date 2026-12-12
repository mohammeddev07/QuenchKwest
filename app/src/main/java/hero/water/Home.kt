package hero.water

import androidx.compose.material3.SheetState
import androidx.compose.foundation.layout.ColumnScope
import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.border
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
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
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

fun layersOf(entries: List<Entry>, goal: Int): List<Pair<Drink, Float>> {
    val out = mutableListOf<Pair<Drink, Float>>()
    for (e in entries) {
        val f = e.effectiveMl / goal.toFloat()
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
            containerColor = Ink,
            action = {
                data.visuals.actionLabel?.let {
                    TextButton(onClick = data::performAction) {
                        Text(it, color = Color(0xFFACD9FF), style = MaterialTheme.typography.labelLarge)
                    }
                }
            },
        ) {
            Text(data.visuals.message, color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun Home(p: Profile, store: Store, onProfile: (Profile) -> Unit) {
    var day by remember { mutableStateOf(LocalDate.now()) }
    var entries by remember { mutableStateOf(store.today()) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) { day = LocalDate.now(); entries = store.today(); onPauseOrDispose {} }
    val synced = Sync.version.intValue
    LaunchedEffect(synced) { if (synced > 0) entries = store.today() }
    LaunchedEffect(Unit) { while (true) { delay(30_000); if (LocalDate.now() != day) { day = LocalDate.now(); entries = store.today() } } }
    var rev by remember { mutableIntStateOf(0) }
    val history = remember(entries, rev, p.goalMl, synced, day) { store.history() }
    val streak = currentStreak(history.keys)
    var drink by remember { mutableStateOf(store.last.first) }
    var amount by remember(p.units) { mutableIntStateOf(store.last.second) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var slosh by remember { mutableIntStateOf(0) }
    var catAnim by remember { mutableStateOf<CatAnim?>(null) }
    var burst by remember { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf<Pair<LocalDate, Entry>?>(null) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val total = entries.sumOf { it.effectiveMl }
    val progress = total / p.goalMl.toFloat()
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
        store.change(on, old, new, if (on == LocalDate.now()) p.goalMl else store.goalOn(on)).also { reload() }

    fun add(d: Drink, ml: Int, fromPicker: Boolean = false) {
        val on = LocalDate.now()
        val e = Entry(LocalTime.now().withNano(0), d, ml)
        val before = store.today()
        val wasDone = before.sumOf { it.effectiveMl }
        val added = change(on, null, e).first { it.id == e.id }
        store.last = d to ml
        slosh++; catAnim = CatAnim.Jump
        if (fromPicker) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        if (wasDone < p.goalMl && wasDone + e.effectiveMl >= p.goalMl) burst++
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            val msg = "Added ${p.units.format(ml)} ${d.label.lowercase()}"
            if (snack.showSnackbar(msg, "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
                change(on, added, null)
        }
    }
    fun remove(on: LocalDate, e: Entry) {
        change(on, e, null)
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            if (snack.showSnackbar("Removed ${p.units.format(e.ml)} ${e.drink.label.lowercase()}", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
                change(on, null, e)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val artHeight = (maxHeight * .34f).coerceIn(180.dp, 340.dp)
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().statusBarsPadding()
            .then(if (showHistory) Modifier.clearAndSetSemantics {} else Modifier)) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item { Header(streak, entries.isNotEmpty(), { settings = true }) { showHistory = true } }
                item {
                    Box(Modifier.fillMaxWidth().height(artHeight), contentAlignment = Alignment.BottomCenter) {
                        VesselArt(p.buddy, progress, Modifier.padding(bottom = 8.dp).sizeIn(maxWidth = 220.dp, maxHeight = artHeight - 20.dp).semantics {
                            contentDescription = "${p.buddy.title}, ${(progress * 100).roundToInt()} percent full"
                        }, slosh = slosh, layers = remember(entries, p.goalMl) { layersOf(entries, p.goalMl) })
                        RoamingCat(catAnim, sleepy = !awake(p), replayKey = slosh, onDone = { catAnim = null }, Modifier.padding(bottom = 8.dp)) {
                            catAnim = if (awake(p)) CatAnim.Jump else CatAnim.Wake; slosh++
                        }
                        Burst(burst, listOf(p.buddy.accent, p.buddy.liquid, Color(0xFFFFC44D), Color(0xFF7FD3F7), Color(0xFFE35D8F)), Modifier.fillMaxSize())
                    }
                }
                item { Stats(p, total, progress) }
                item {
                    Text("Today's sips", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 24.dp, top = 28.dp, bottom = 8.dp))
                    if (entries.isEmpty()) Text("Choose a drink and amount below, or tap Add to log the serving shown.",
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 24.dp))
                }
                items(entries.reversed(), key = { it.id }) { e ->
                    LogRow(e, p.units, Modifier.animateItem(), onEdit = { editing = day to e }) { remove(day, e) }
                }
            }
            LogFeedback(snack)
            Surface(Modifier.fillMaxWidth(), color = Color.White, shape = RoundedCornerShape(32.dp, 32.dp, 0.dp, 0.dp), shadowElevation = 12.dp) {
                val stacked = this@BoxWithConstraints.maxWidth < 350.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.7f)
                FlowRow(Modifier.navigationBarsPadding().padding(16.dp), maxItemsInEachRow = if (stacked) 1 else 2,
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val (src, s) = rememberSquish()
                    Surface({ sheet = true }, Modifier.weight(1f).heightIn(min = 60.dp).scale(s)
                        .semantics { contentDescription = "${drink.label}, change drink and amount" },
                        shape = RoundedCornerShape(30.dp), color = MaterialTheme.colorScheme.surfaceVariant, interactionSource = src) {
                        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Droplet(drink.color, Modifier.height(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(drink.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f, fill = false))
                            Text(" ▾", style = MaterialTheme.typography.labelLarge.copy(color = Muted))
                        }
                    }
                    BigButton("Add ${p.units.format(amount)}", Modifier.weight(1f)) { add(drink, amount) }
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(showHistory,
            enter = slideInHorizontally(tween(380)) { it }, exit = slideOutHorizontally(tween(320)) { it }) {
            History(p, store, history, onChanged = { rev++; entries = store.today() }) { showHistory = false }
        }
    }

    if (settings) SettingsSheet(p, store, onProfile) { settings = false }
    if (sheet) DrinkSheet(p.units, drink, amount, at = null, onDismiss = { sheet = false }, onDelete = null) { d, ml, _ -> drink = d; amount = ml; sheet = false; add(d, ml, fromPicker = true) }
    editing?.let { (on, old) ->
        DrinkSheet(p.units, old.drink, old.ml, old.at, date = on, onDismiss = { editing = null }, onDelete = { editing = null; remove(on, old) }) { d, ml, at ->
            editing = null
            val time = at ?: old.at
            change(on, old, Entry(if (on == LocalDate.now()) minOf(time, LocalTime.now().withNano(0)) else time, d, ml))
        }
    }
}

@Composable
private fun Header(streak: Int, loggedToday: Boolean, openSettings: () -> Unit, openHistory: () -> Unit) {
    val hour = LocalTime.now().hour
    val hello = when { hour < 5 -> "Up late"; hour < 12 -> "Good morning"; hour < 18 -> "Good afternoon"; else -> "Good evening" }
    Column(Modifier.padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d")).uppercase(), style = MaterialTheme.typography.labelMedium.copy(color = Muted),
            modifier = Modifier.weight(1f))
        val bump = remember { Animatable(1f) }
        LaunchedEffect(streak, loggedToday) { if (loggedToday) { bump.snapTo(1.25f); bump.animateTo(1f, spring(.35f, Spring.StiffnessMediumLow)) } }
        val (src, s) = rememberSquish()
        Surface(openHistory, Modifier.scale(s * bump.value).semantics { contentDescription = "$streak day streak. Open history" },
            shape = CircleShape, color = if (loggedToday) Color(0xFFFFE9D6) else Color.White, border = BorderStroke(1.dp, if (loggedToday) Color(0xFFFFC9A3) else Line),
            interactionSource = src) {
            Row(Modifier.padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Flame(lit = loggedToday, Modifier.height(24.dp))
                Spacer(Modifier.width(4.dp))
                RollingNumber(streak, MaterialTheme.typography.titleMedium.copy(color = if (loggedToday) Color(0xFF993C08) else Muted))
            }
        }
        IconButton("History", openHistory) { CalendarGlyph() }
        var spins by remember { mutableIntStateOf(0) }
        val turn by animateFloatAsState(spins * 90f, spring(.6f, Spring.StiffnessLow), label = "gear")
        IconButton("Settings", { spins++; openSettings() }) { Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn }) { GearGlyph() } }
    }
    Text(hello, style = MaterialTheme.typography.headlineLarge)
    }
}

@Composable
private fun GearGlyph() = androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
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
    drawPath(gear, Ink, style = stroke)
    drawCircle(Ink, outer * .3f, c, style = stroke)
}

@Composable
private fun SyncCard() {
    val activity = LocalActivity.current ?: return
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(Sync.user) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Surface(Modifier.fillMaxWidth(), color = Color.White) {
        Column(Modifier.padding(20.dp)) {
            val u = user
            if (u == null) {
                Text("Keep your history safe", style = MaterialTheme.typography.titleMedium)
                Text("Sign in with Google to back up your drinks and sync them across your devices.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(14.dp))
                BigButton(if (busy) "Signing in…" else "Sign in with Google", enabled = !busy) {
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
                Avatar(u)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(u.displayName ?: "Signed in", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(u.email ?: "", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Text("Signed in", style = MaterialTheme.typography.labelMedium.copy(color = Color(0xFF206541)))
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
                    Text(if (busy) "Signing out…" else "Sign out", style = MaterialTheme.typography.labelLarge.copy(color = Muted))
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
    Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = .15f)), contentAlignment = Alignment.Center) {
        val img = photo
        if (img != null) Image(img, contentDescription = "Profile picture", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text((u.displayName ?: u.email ?: "?").take(1).uppercase(), style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.primary))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeroSheet(onDismiss: () -> Unit, state: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismiss, Modifier.statusBarsPadding().padding(top = 8.dp), sheetState = state, containerColor = Cream, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(p: Profile, store: Store, onProfile: (Profile) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val nm = remember { ctx.getSystemService(NotificationManager::class.java) }
    var allowed by remember { mutableStateOf(nm.areNotificationsEnabled()) }
    var denied by remember { mutableStateOf(false) }
    var channelEnabled by remember { mutableStateOf(Reminder.enabled(ctx)) }
    LifecycleResumeEffect(Unit) {
        allowed = nm.areNotificationsEnabled()
        val available = Reminder.enabled(ctx)
        if (available != channelEnabled && p.reminders) Reminder.refresh(ctx)
        channelEnabled = available
        onPauseOrDispose {}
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
    HeroSheet(onDismiss) {
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("Settings", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
            TextButton(onDismiss) { Text("Done", style = MaterialTheme.typography.labelLarge) }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
            GoalSettings(p, onProfile)
            SettingsHeading("Your buddy")
            BuddyPicker(p.buddy) { onProfile(p.copy(buddy = it)) }

            Text("On Home, double-tap your cat to play or hold to pet.",
                Modifier.padding(start = 4.dp, top = 8.dp), style = MaterialTheme.typography.bodyMedium)

            SettingsHeading("Units")
            SettingsGroup {
                UnitSetting("Volume", Units.entries.map { it.label }, p.units.ordinal) {
                    onProfile(p.copy(units = Units.entries[it]))
                }
                SettingsDivider()
                UnitSetting("Weight", listOf("kg", "lb"), if (p.lb) 1 else 0) {
                    onProfile(p.copy(lb = it == 1))
                }
            }

            SettingsHeading("Schedule & reminders")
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
                        Text("Only when you’re behind pace. Each drink gives you 2 quiet hours.", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(active, null, colors = SwitchDefaults.colors(uncheckedThumbColor = Muted,
                        uncheckedBorderColor = Muted, uncheckedTrackColor = Color.White))
                }
                if (allowed) {
                    SettingsDivider()
                    SettingsAction("Sound and vibration", if (channelEnabled) null else "Blocked in Android settings", ::openChannel)
                    if (channelEnabled) {
                        SettingsDivider()
                        SettingsAction("Send a test reminder") { Reminder.post(ctx, test = true) }
                    }
                } else if (p.reminders || denied) {
                    SettingsAction("Open notification settings", "Notifications are off for QuenchKwest.") {
                        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
                    }
                }
            }
            if (Health.supported) HealthCard(store)

            SettingsHeading("Account & data")
            SettingsGroup {
                SyncCard()
                SettingsDivider()
                SettingsAction("Export my data", "Share your drink history as a JSON file.") { shareExport(ctx, store) }
            }
            SettingsHeading("App updates")
            SettingsGroup { AppUpdates() }
        }
    }
}

@Composable
private fun SettingsHeading(title: String) {
    Text(title, Modifier.padding(start = 4.dp, top = 22.dp, bottom = 10.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = Color.White,
        border = BorderStroke(1.dp, Line)) { Column(content = content) }
}

@Composable
fun SettingsDivider() = HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = Line)

@Composable
private fun SettingsAction(label: String, detail: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        Box(Modifier.size(16.dp)) { Chevron(left = false, color = Muted) }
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
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically,
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, Modifier.padding(end = 10.dp), style = MaterialTheme.typography.titleMedium)
        Segmented(options, selected, onSelect = onSelect)
    }
}

@Composable
private fun BuddyPicker(current: Buddy, pick: (Buddy) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val columns = if (maxWidth < 300.dp * LocalDensity.current.fontScale) 2 else 4
        val primary = MaterialTheme.colorScheme.primary
        FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = columns, horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Buddy.entries.forEach { buddy ->
                val selected = buddy == current
                val shape = RoundedCornerShape(18.dp)
                Column(Modifier.weight(1f).clip(shape).background(Color.White)
                    .border(if (selected) 2.dp else 1.dp, if (selected) primary else Line, shape)
                    .selectable(selected, role = Role.RadioButton) { pick(buddy) }
                    .padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    VesselArt(buddy, .68f, Modifier.height(42.dp))
                    Text(buddy.cat, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium,
                        color = if (selected) primary else Ink)
                }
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
    Text("Health Connect", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
    OptionCard(false, { if (on) { store.health = false; on = false } else ask.launch(Health.PERMISSION) }, Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Share my drinks", style = MaterialTheme.typography.titleMedium)
                Text("Send them to Health Connect for other health apps. Nothing is read.", style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.width(12.dp))
            Switch(on, null, colors = SwitchDefaults.colors(uncheckedThumbColor = Muted, uncheckedBorderColor = Muted, uncheckedTrackColor = Color.White))
        }
    }
    if (denied) TextButton({
        ctx.startActivity(Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS").putExtra(Intent.EXTRA_PACKAGE_NAME, ctx.packageName))
    }) { Text("Permission needed. Allow it in Health Connect ›", style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.error)) }
}

@Composable
private fun CalendarGlyph() = androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
    val sw = 2.dp.toPx(); val w = size.width; val h = size.height
    drawRoundRect(Ink, androidx.compose.ui.geometry.Offset(0f, h * .14f), androidx.compose.ui.geometry.Size(w, h * .86f),
        androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
    drawLine(Ink, androidx.compose.ui.geometry.Offset(0f, h * .4f), androidx.compose.ui.geometry.Offset(w, h * .4f), sw)
    for (x in listOf(.3f, .7f)) drawLine(Ink, androidx.compose.ui.geometry.Offset(w * x, 0f), androidx.compose.ui.geometry.Offset(w * x, h * .26f), sw, androidx.compose.ui.graphics.StrokeCap.Round)
    drawCircle(Ink, 1.6.dp.toPx(), androidx.compose.ui.geometry.Offset(w * .3f, h * .66f))
}

@Composable
private fun Stats(p: Profile, total: Int, progress: Float) {
    val pct by animateFloatAsState(progress * 100, spring(1f, Spring.StiffnessLow), label = "pct")
    val ml by animateFloatAsState(total.toFloat(), spring(1f, Spring.StiffnessLow), label = "ml")
    val remaining = p.goalMl - total
    val mood = when {
        remaining <= 0 -> "Goal reached! ${p.buddy.cat} is purring."
        p.units == Units.FlOz && remaining < Units.FlOz.toMl(1) -> "Less than 1 fl oz to go"
        else -> "${p.units.format(remaining)} to go"
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${if (remaining > 0) pct.roundToInt().coerceAtMost(99) else pct.roundToInt()}%",
            Modifier.clearAndSetSemantics { contentDescription = "${p.units.format(total)} of ${p.units.format(p.goalMl)}" },
            style = MaterialTheme.typography.displayLarge.copy(color = MaterialTheme.colorScheme.primary))
        Text("${p.units.amount(ml.roundToInt())} of ${p.units.format(p.goalMl)}", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        AnimatedContent(mood, transitionSpec = { (fadeIn() + slideInVertically { it }) togetherWith (fadeOut() + slideOutVertically { -it }) }, label = "mood") {
            Text(it, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
    }
}

private val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")

@Composable
private fun LogRow(e: Entry, units: Units, modifier: Modifier, onEdit: () -> Unit, onRemove: () -> Unit) {
    Row(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp).clip(RoundedCornerShape(20.dp)).background(Color.White)
        .clickable(onClickLabel = "Edit", onClick = onEdit).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(e.drink.color.copy(alpha = .15f)), contentAlignment = Alignment.Center) {
            Droplet(e.drink.color, Modifier.height(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
            Text("${e.drink.label} · ${units.format(e.ml)}", style = MaterialTheme.typography.titleMedium)
            Text(e.at.format(clock) + if (e.drink.hydration < 1f) " · counts ${units.format(e.effectiveMl)}" else "", style = MaterialTheme.typography.bodyMedium)
        }
        Surface(onRemove, Modifier.size(56.dp).semantics { contentDescription = "Remove ${units.format(e.ml)} ${e.drink.label}" }, color = Color.Transparent, shape = CircleShape) {
            Box(contentAlignment = Alignment.Center) { Text("×", style = MaterialTheme.typography.titleLarge.copy(color = Muted)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrinkSheet(units: Units, current: Drink, amount: Int, at: LocalTime?, date: LocalDate? = null, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (Drink, Int, LocalTime?) -> Unit) {
    var d by rememberSaveable { mutableStateOf(current) }
    var ml by rememberSaveable { mutableIntStateOf(amount) }
    var time by rememberSaveable { mutableStateOf(at) }
    var future by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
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
                    Drink.entries.chunked(columns).forEach { drinks ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            drinks.forEach { k ->
                                val selected = d == k
                                val shape = RoundedCornerShape(16.dp)
                                val primary = MaterialTheme.colorScheme.primary
                                Column(Modifier.weight(1f).clip(shape)
                                    .background(if (selected) primary.copy(alpha = .08f) else Color.White)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) primary else Line, shape)
                                    .selectable(selected, role = Role.RadioButton) { d = k }
                                    .padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Droplet(k.color, Modifier.height(22.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Text(k.label, style = MaterialTheme.typography.labelMedium.copy(color = if (selected) primary else Ink), textAlign = TextAlign.Center)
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
                    Text("${units.format((ml * d.hydration).roundToInt())} toward goal", style = MaterialTheme.typography.bodyMedium)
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
                    Text("Or drag the glass", style = MaterialTheme.typography.labelMedium.copy(color = Muted))
                }
            }
            FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                units.guide.forEach { preset ->
                    val selected = ml == preset
                    Surface(selected = selected, onClick = { pour(preset.toFloat()) }, shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (selected) Color.White else Ink) {
                        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(units.format(preset), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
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
