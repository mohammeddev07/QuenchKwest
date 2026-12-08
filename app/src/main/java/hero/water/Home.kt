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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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

/** Today's drinks as stacked layers in log order; back-to-back drinks of one kind merge into one layer. */
fun layersOf(entries: List<Entry>, goal: Int): List<Pair<Drink, Float>> {
    val out = mutableListOf<Pair<Drink, Float>>()
    for (e in entries) {
        val f = e.effectiveMl / goal.toFloat()
        val last = out.lastOrNull()
        if (last?.first == e.drink) out[out.lastIndex] = e.drink to (last.second + f) else out += e.drink to f
    }
    return out
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Home(p: Profile, store: Store, onProfile: (Profile) -> Unit) {
    var day by remember { mutableStateOf(LocalDate.now()) }
    var entries by remember { mutableStateOf(store.today()) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    // The app can sit open past midnight: roll over to a fresh day instead of writing into the old one.
    LifecycleResumeEffect(Unit) { entries = store.today(); onPauseOrDispose {} } // picks up drinks logged from a notification
    val synced = Sync.version.intValue
    LaunchedEffect(synced) { if (synced > 0) entries = store.today() } // drinks logged on another device
    LaunchedEffect(Unit) { while (true) { delay(30_000); if (LocalDate.now() != day) { day = LocalDate.now(); entries = store.today() } } }
    var rev by remember { mutableIntStateOf(0) } // bumped when History changes a day
    val history = remember(entries, rev, p.goalMl) { store.history() }
    val streak = currentStreak(history.keys)
    var drink by remember { mutableStateOf(store.last.first) }
    var amount by remember(p.units) { mutableIntStateOf(store.last.second) }
    var sheet by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var slosh by remember { mutableIntStateOf(0) }
    var catAnim by remember { mutableStateOf<CatAnim?>(null) } // one-shot override; null = idle/sleep by time of day
    var burst by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Pair<LocalDate, Entry>?>(null) } // with the day the drink is on
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val total = entries.sumOf { it.effectiveMl }
    val progress = total / p.goalMl.toFloat()
    // Re-reads today, keeping the ids of rows already on screen so only real changes animate.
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

    fun add(d: Drink, ml: Int) {
        val on = LocalDate.now()
        val e = Entry(LocalTime.now().withNano(0), d, ml)
        val before = store.today()
        val wasDone = before.sumOf { it.effectiveMl }
        val added = change(on, null, e).first { it.id == e.id } // may be a second later than e
        store.last = d to ml
        slosh++; catAnim = CatAnim.Jump
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        if (wasDone < p.goalMl && wasDone + e.effectiveMl >= p.goalMl) burst++
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            val msg = if (before.isEmpty()) "🔥 ${currentStreak(history.keys + on)}-day streak! Added ${p.units.format(ml)}" else "Added ${p.units.format(ml)} ${d.label.lowercase()}"
            if (snack.showSnackbar(msg, "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
                change(on, added, null)
        }
    }
    fun remove(on: LocalDate, e: Entry) {
        change(on, e, null)
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            if (snack.showSnackbar("Removed ${p.units.format(e.ml)} ${e.drink.label.lowercase()}", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
                change(on, null, e) // put back just this one
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 220.dp)) {
            item { Header(streak, entries.isNotEmpty(), { settings = true }) { showHistory = true } }
            item {
                // Hero: the vessel is the progress meter; the cat roams around it and reacts to every log.
                Box(Modifier.fillMaxWidth().height(400.dp), contentAlignment = Alignment.BottomCenter) {
                    VesselArt(p.buddy, progress, Modifier.padding(bottom = 8.dp).sizeIn(maxWidth = 220.dp, maxHeight = 320.dp).semantics {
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
                if (entries.isEmpty()) Text("Nothing yet. Tap the big button to log your first drink.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 24.dp))
            }
            items(entries.reversed(), key = { it.id }) { e ->
                LogRow(e, p.units, Modifier.animateItem(), onEdit = { editing = day to e }) { remove(day, e) }
            }
        }

        // Floating quick-add dock: one tap logs the current drink and amount.
        Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), color = Color.White, shape = RoundedCornerShape(32.dp, 32.dp, 0.dp, 0.dp), shadowElevation = 12.dp) {
            Column(Modifier.navigationBarsPadding().padding(20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    p.units.presets.forEach { ml ->
                        val on = ml == amount
                        Surface({ amount = ml; haptic.performHapticFeedback(HapticFeedbackType.SegmentTick) }, Modifier.weight(1f).height(40.dp),
                            shape = CircleShape, color = if (on) p.buddy.accent.copy(alpha = .1f) else Color.Transparent,
                            border = BorderStroke(if (on) 2.dp else 1.dp, if (on) p.buddy.accent else Line)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(p.units.amount(ml), style = MaterialTheme.typography.labelMedium.copy(color = if (on) p.buddy.accent else Muted, fontSize = 15.sp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val (src, s) = rememberSquish()
                    Surface({ sheet = true }, Modifier.height(60.dp).scale(s), shape = RoundedCornerShape(30.dp), color = Color(0xFFF6EEE2), interactionSource = src) {
                        Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Droplet(drink.color, Modifier.height(24.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(drink.label, style = MaterialTheme.typography.labelLarge)
                            Text("  ▾", style = MaterialTheme.typography.labelLarge.copy(color = Muted))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    BigButton("+ ${p.units.format(amount)}", Modifier.weight(1f)) { add(drink, amount) }
                }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 170.dp).navigationBarsPadding())
        androidx.compose.animation.AnimatedVisibility(showHistory,
            enter = slideInHorizontally(tween(380)) { it }, exit = slideOutHorizontally(tween(320)) { it }) {
            History(p, store, history, onChanged = { rev++; entries = store.today() }) { showHistory = false }
        }
    }

    if (settings) SettingsSheet(p, store, onProfile) { settings = false }
    if (sheet) DrinkSheet(p.units, drink, amount, at = null, onDismiss = { sheet = false }, onDelete = null) { d, ml, _ -> drink = d; amount = ml; sheet = false; add(d, ml) }
    editing?.let { (on, old) ->
        DrinkSheet(p.units, old.drink, old.ml, old.at, onDismiss = { editing = null }, onDelete = { editing = null; remove(on, old) }) { d, ml, at ->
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
    // Date and buttons share the top line so the greeting below gets the full width.
    Column(Modifier.statusBarsPadding().padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d")).uppercase(), style = MaterialTheme.typography.labelMedium.copy(color = Muted),
            modifier = Modifier.weight(1f))
        // Streak chip: grey until today's first log, then it lights up and bounces.
        val bump = remember { Animatable(1f) }
        LaunchedEffect(streak, loggedToday) { if (loggedToday) { bump.snapTo(1.25f); bump.animateTo(1f, spring(.35f, Spring.StiffnessMediumLow)) } }
        val (src, s) = rememberSquish()
        Surface(openHistory, Modifier.scale(s * bump.value).semantics { contentDescription = "$streak day streak. Open history" },
            shape = CircleShape, color = if (loggedToday) Color(0xFFFFE9D6) else Color.White, border = BorderStroke(1.dp, if (loggedToday) Color(0xFFFFC9A3) else Line),
            interactionSource = src) {
            Row(Modifier.padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Flame(lit = loggedToday, Modifier.height(24.dp))
                Spacer(Modifier.width(4.dp))
                RollingNumber(streak, MaterialTheme.typography.titleMedium.copy(color = if (loggedToday) Color(0xFFE8590C) else Muted))
            }
        }
        IconButton("History", openHistory) { CalendarGlyph() }
        var spins by remember { mutableIntStateOf(0) } // a quarter-turn per tap, as the sheet opens
        val turn by animateFloatAsState(spins * 90f, spring(.6f, Spring.StiffnessLow), label = "gear")
        IconButton("Settings", { spins++; openSettings() }) { Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn }) { GearGlyph() } }
    }
    Text(hello, style = MaterialTheme.typography.headlineLarge)
    }
}

/** Gear in the calendar glyph's style: 2 dp ink outline, rounded joins, 8 teeth, hollow hub. */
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

/** Optional Google sign-in; once signed in, [Sync] keeps the profile and history in step across devices. */
@Composable
private fun SyncCard() {
    val activity = LocalActivity.current ?: return
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(Sync.user) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Color(0xFFF6EEE2)) {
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
                        catch (_: androidx.credentials.exceptions.GetCredentialCancellationException) {} // they backed out
                        catch (_: androidx.credentials.exceptions.NoCredentialException) { error = "No Google account on this phone. Add one in system Settings → Accounts." }
                        catch (e: Exception) { error = "Couldn't sign in. ${e.message ?: "Check your connection and try again."}" }
                        busy = false
                    }
                }
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(u)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(u.displayName ?: "Signed in", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(u.email ?: "", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Text("✓ Synced", style = MaterialTheme.typography.labelMedium.copy(color = Color(0xFF2E9E5B)))
                }
                TextButton({ scope.launch { Sync.signOut(activity); user = null } }) {
                    Text("Sign out", style = MaterialTheme.typography.labelLarge.copy(color = Muted))
                }
            }
            error?.let { Text(it, style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFD9472B)), modifier = Modifier.padding(top = 10.dp)) }
        }
    }
}

private val avatars = HashMap<String, ImageBitmap>() // one download per app run

/** The Google account photo in a circle; the name's initial on a tint until it loads, or if there isn't one. */
@Composable
private fun Avatar(u: com.google.firebase.auth.FirebaseUser) {
    val url = u.photoUrl?.toString()?.replace("=s96-c", "=s192-c") // Google serves 96 px by default; ask for sharper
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

/** Wake-up, bedtime and reminders. Every change saves immediately. */
/**
 * Every panel in the app. It stops short of the status bar: run under it, its rounded corners showed grey slivers.
 */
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
    LifecycleResumeEffect(Unit) { allowed = nm.areNotificationsEnabled(); onPauseOrDispose {} } // back from system settings
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        allowed = ok; denied = !ok
        if (ok) onProfile(p.copy(reminders = true))
    }
    HeroSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Settings", style = MaterialTheme.typography.headlineLarge)
            Text("Profile", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            SyncCard()
            Text("Your goal", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            GoalSettings(p, onProfile)
            Text("Your buddy", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            Picks(Buddy.entries, p.buddy, { it.cat }) { onProfile(p.copy(buddy = it)) }
            Text("Units", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            Segmented(Units.entries.map { it.label }, p.units.ordinal) { onProfile(p.copy(units = Units.entries[it])) }
            Text("Your day", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            ScheduleEditor(p, onProfile)
            Text("Reminders", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            OptionCard(false, { if (p.reminders) onProfile(p.copy(reminders = false)) else ask.launch(Manifest.permission.POST_NOTIFICATIONS) },
                Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Drink reminders", style = MaterialTheme.typography.titleMedium)
                        Text("Every 2 hours while you're awake, until you hit your goal.", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.width(12.dp))
                    // The card handles the tap, so the switch is display-only (null onCheckedChange).
                    Switch(p.reminders && allowed, null, colors = SwitchDefaults.colors(uncheckedThumbColor = Muted, uncheckedBorderColor = Muted, uncheckedTrackColor = Color.White))
                }
            }
            if (allowed) TextButton({ Reminder.post(ctx) }) { Text("Send a test reminder", style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.primary)) }
            // Denied twice, Android stops showing the prompt: send people to the system page instead.
            if (!allowed && (p.reminders || denied)) TextButton({
                ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
            }) { Text("Notifications are off for Water Hero. Turn them on in system settings ›", style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFD9472B))) }
            if (Health.supported) HealthCard(store)
            Text("Your data", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            OptionCard(false, { shareExport(ctx, store) }, Modifier.fillMaxWidth()) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(p.buddy.accent.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                        ShareGlyph(Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Export my data", style = MaterialTheme.typography.titleMedium)
                        Text("Download your full drink history.", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("›", style = MaterialTheme.typography.titleLarge.copy(color = Muted))
                }
            }
        }
    }
}

/** The Health Connect switch: off until asked for, and shown off if the permission was taken away. */
@Composable
private fun HealthCard(store: Store) {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(store.health && Health.granted(ctx)) }
    var denied by remember { mutableStateOf(false) }
    fun share() { store.health = true; on = true; denied = false; Health.mirrorAll(ctx) }
    LifecycleResumeEffect(Unit) { on = store.health && Health.granted(ctx); onPauseOrDispose {} } // back from system settings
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
    }) { Text("Permission needed. Allow it in Health Connect ›", style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFD9472B))) }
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
    val mood = when {
        progress >= 1f -> "Goal smashed! ${p.buddy.cat} is purring."
        progress >= .75f -> "Almost there. One or two more."
        progress >= .5f -> "Halfway! ${p.buddy.cat} approves."
        progress >= .2f -> "Good start. Keep it flowing."
        else -> "${p.buddy.cat} is thirsty. So are you."
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${pct.roundToInt()}%", style = MaterialTheme.typography.displayLarge.copy(color = p.buddy.accent))
        Text("${p.units.amount(ml.roundToInt())} of ${p.units.format(p.goalMl)}", style = MaterialTheme.typography.titleMedium)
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
fun DrinkSheet(units: Units, current: Drink, amount: Int, at: LocalTime?, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (Drink, Int, LocalTime?) -> Unit) {
    var d by remember { mutableStateOf(current) }
    var ml by remember { mutableIntStateOf(amount) }
    var time by remember { mutableStateOf(at) } // null = "log it now": no time row
    var pickTime by remember { mutableStateOf(false) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) } // a second tap mid-slide must not log twice
    // invokeOnCompletion also runs if the slide is cut short, so the tap is never lost.
    fun close(then: () -> Unit) { if (!closing) { closing = true; scope.launch { sheet.hide() }.invokeOnCompletion { then() } } }
    HeroSheet(onDismiss, sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).animateContentSize()) {
            val title = when { onDelete != null -> "Edit drink"; at != null -> "Add a drink"; else -> "What are you drinking?" }
            Text(title, style = MaterialTheme.typography.headlineLarge)
            Text("Colour-coded. Some drinks hydrate a little less than water.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            LazyVerticalGrid(GridCells.Fixed(5), Modifier.height(196.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), userScrollEnabled = false) {
                items(Drink.entries.size) { i ->
                    val k = Drink.entries[i]
                    val on = k == d
                    val s by animateFloatAsState(if (on) 1.08f else 1f, spring(.45f, Spring.StiffnessMedium), label = "pick")
                    Column(Modifier.clip(RoundedCornerShape(18.dp)).clickable { d = k }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(52.dp).scale(s).clip(CircleShape).background(k.color.copy(alpha = if (on) .3f else .12f)), contentAlignment = Alignment.Center) {
                            Droplet(k.color, Modifier.height(26.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(k.label, style = MaterialTheme.typography.labelMedium.copy(color = if (on) Ink else Muted), maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
            }
            // Pour: drag the glass up or down and the liquid follows your finger, snapping to the unit's stops.
            var raw by remember { mutableFloatStateOf(ml.toFloat()) }
            var slosh by remember { mutableIntStateOf(0) }
            var glassH by remember { mutableIntStateOf(1) }
            val haptic = LocalHapticFeedback.current
            fun pour(v: Float) {
                raw = v.coerceIn(25f, 1000f)
                val snapped = units.snap(raw)
                if (snapped != ml) { ml = snapped; haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
            }
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                // The glass's liquid spans 80% of its height (liquidTop .1 to liquidBottom .9), so a drag maps 1:1 to the surface.
                VesselArt(Buddy.Water, ml / 1000f, Modifier.height(230.dp).onSizeChanged { glassH = it.height }
                    .draggable(rememberDraggableState { dy -> pour(raw - dy / (glassH * .8f) * 1000f) }, Orientation.Vertical, onDragStopped = { slosh++ })
                    .semantics {
                        contentDescription = "Amount, drag up or down"
                        progressBarRangeInfo = ProgressBarRangeInfo(ml.toFloat(), 25f..1000f, steps = 38)
                        setProgress { pour(it); true }
                    }, slosh = slosh, layers = listOf(d to 1f), stiffness = Spring.StiffnessMedium)
                Spacer(Modifier.width(20.dp))
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(units.amount(ml), style = MaterialTheme.typography.displayLarge)
                        Text(" ${units.label}", style = MaterialTheme.typography.titleLarge.copy(color = Muted), modifier = Modifier.padding(bottom = 10.dp))
                    }
                    Text("counts ${units.format((ml * d.hydration).roundToInt())}", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Text("↕ Drag the glass to pour", style = MaterialTheme.typography.labelMedium.copy(color = Muted))
                }
            }
            Spacer(Modifier.height(8.dp))
            time?.let { t ->
                TimeRow("🕒", "Time", t) { pickTime = true }
                Spacer(Modifier.height(12.dp))
                if (pickTime) TimeDialog("Time", t, { pickTime = false }) { time = it; pickTime = false }
            }
            Button({ close { onSave(d, ml, time) } }, Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) {
                Text(if (onDelete != null) "Save" else "Add ${units.format(ml)} ${d.label.lowercase()}", style = MaterialTheme.typography.labelLarge)
            }
            onDelete?.let { delete ->
                TextButton({ close(delete) }, Modifier.fillMaxWidth().padding(top = 4.dp)) { Text("Delete drink", style = MaterialTheme.typography.labelLarge.copy(color = Color(0xFFD9472B))) }
            }
        }
    }
}
