package hero.water

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.selected

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

fun fillColor(b: Buddy) = if (b == Buddy.Milk) b.accent else b.liquid

@Composable
fun History(p: Profile, store: Store, history: Map<LocalDate, DayStat>, onChanged: () -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val today = LocalDate.now()
    var selected by rememberSaveable { mutableStateOf(today) }
    val month = YearMonth.from(selected)
    val streak = remember(history, today) { streakOf(history.keys, today) }
    fun moveMonth(delta: Long) {
        selected = dateInMonth(selected, month.plusMonths(delta), today)
    }
    var rev by remember { mutableIntStateOf(0) }
    var showInsights by rememberSaveable { mutableStateOf(false) }
    val insightsPage = rememberPage(showInsights)
    var editing by rememberSaveable { mutableStateOf<Pair<LocalDate, Entry>?>(null) }
    var adding by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val toasts = rememberToastStackState()
    val ctx = LocalContext.current

    fun change(d: LocalDate, old: Entry?, new: Entry?, goal: Int = store.goalOn(d)): List<Entry> {
        val capped = if (new != null && d == LocalDate.now()) new.copy(at = minOf(new.at, LocalTime.now().withNano(0))) else new
        val result = store.change(d, old, capped, goal)
        rev++; onChanged()
        return result
    }
    fun delete(d: LocalDate, e: Entry) {
        val goal = store.goalOn(d)
        change(d, e, null)
        toasts.show("Removed ${p.units.format(e.ml)} ${e.drink.label.lowercase()}", "Undo") {
            change(d, null, e, goal)
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .then(if (showInsights) Modifier.clearAndSetSemantics {} else Modifier)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(stringResource(R.string.back), onBack) { Chevron(left = true) }
                    Text(stringResource(R.string.history_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton({ showInsights = true }) {
                        Text(stringResource(R.string.history_insights), style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.primary))
                    }
                    IconButton(stringResource(R.string.share_weekly_card), { shareWeeklyCard(ctx, p, store.logs(), store::goalOn, streak, today) }) {
                        ShareGlyph(Modifier.fillMaxSize())
                    }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                    StreakCard(p, streak, history.keys, today, Modifier.padding(horizontal = 20.dp).enter(0), playing = !insightsPage.covering)
                    Spacer(Modifier.height(16.dp))
                    Card(Modifier.enter(1)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton("Previous month", { moveMonth(-1) }) { Chevron(left = true) }
                            AnimatedContent(month, Modifier.weight(1f), transitionSpec = {
                                val dir = if (targetState > initialState) 1 else -1
                                (slideInVertically { dir * it } + fadeIn()) togetherWith (slideOutVertically { -dir * it } + fadeOut())
                            }, label = "monthTitle") {
                                Text(it.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                            }
                            IconButton("Next month", { moveMonth(1) }, enabled = month < YearMonth.from(today)) { Chevron(left = false) }
                        }
                        Spacer(Modifier.height(8.dp))
                        AnimatedContent(month, transitionSpec = {
                            val dir = if (targetState > initialState) 1 else -1
                            (slideInHorizontally(tween(320)) { dir * it / 2 } + fadeIn(tween(240))) togetherWith (slideOutHorizontally(tween(320)) { -dir * it / 2 } + fadeOut(tween(160)))
                        }, label = "month") { m -> MonthGrid(p, m, history, streak.frozen, today, selected) { selected = it } }
                        Spacer(Modifier.height(12.dp))
                        MonthStats(month, history, p.units)
                    }
                    Spacer(Modifier.height(16.dp))
                    AnimatedContent(selected, transitionSpec = { (fadeIn(tween(220)) + slideInVertically { it / 6 }) togetherWith fadeOut(tween(120)) }, label = "day") { d ->
                        DayDetail(p, d, history[d], remember(d, history, rev) { store.day(d) }, onAdd = { adding = d }, onDelete = { delete(d, it) }) { editing = d to it }
                    }
                }
                ToastStack(toasts)
            }
        }
    }
    AnimatedVisibility(insightsPage, enter = slideInHorizontally(tween(380)) { it }, exit = slideOutHorizontally(tween(320)) { it }) {
        val logs = remember(history, rev) { store.logs() }
        val insights = remember(logs, today) { insightsOf(logs, today) }
        InsightsPage(
            p,
            insights,
            logs,
            store::goalOn,
            streak,
            today,
            onShare = { shareWeeklyCard(ctx, p, logs, store::goalOn, streak, today) },
        ) { showInsights = false }
    }

    adding?.let { d ->
        val (drink, ml) = store.last
        val now = if (d == today) LocalTime.now().withNano(0) else LocalTime.NOON
        DrinkSheet(p.units, drink, ml, now, date = d, onDismiss = { adding = null }, onDelete = null) { k, amount, at ->
            adding = null
            val entry = Entry(at ?: now, k, amount)
            val added = change(d, null, entry).first { it.id == entry.id }
            val message = "Added ${p.units.format(amount)} ${k.label.lowercase()} on ${d.format(DateTimeFormatter.ofPattern("MMM d"))}"
            toasts.show(message, "Undo") { change(d, added, null) }
        }
    }
    editing?.let { (d, old) ->
        DrinkSheet(p.units, old.drink, old.ml, old.at, date = d, onDismiss = { editing = null }, onDelete = { editing = null; delete(d, old) }) { k, amount, at ->
            editing = null; change(d, old, Entry(at ?: old.at, k, amount))
        }
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Surface(modifier.padding(horizontal = 20.dp).fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.padding(16.dp)) { content() }
    }

@Composable
fun IconButton(desc: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    val (src, s) = rememberSquish()
    Surface(onClick, modifier.size(48.dp).semantics { contentDescription = desc }, enabled = enabled, shape = CircleShape,
        color = Color.Transparent, interactionSource = src) {
        Box(Modifier.padding(15.dp).fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (enabled) 1f else .25f }) { content() }
        }
    }
}

@Composable
fun ShareGlyph(modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(modifier) {
        val w = size.width; val sw = 2.dp.toPx()
        drawLine(ink, Offset(w / 2, w * .62f), Offset(w / 2, 0f), sw, StrokeCap.Round)
        drawLine(ink, Offset(w / 2, 0f), Offset(w * .22f, w * .28f), sw, StrokeCap.Round)
        drawLine(ink, Offset(w / 2, 0f), Offset(w * .78f, w * .28f), sw, StrokeCap.Round)
        drawPath(Path().apply { moveTo(w * .08f, w * .5f); lineTo(w * .08f, w); lineTo(w * .92f, w); lineTo(w * .92f, w * .5f) },
            ink, style = Stroke(sw, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

@Composable
fun Chevron(left: Boolean, color: Color = MaterialTheme.colorScheme.onSurface) = Canvas(Modifier.fillMaxSize().padding(horizontal = 2.dp)) {
    val w = size.width; val h = size.height
    val a = if (left) .7f else .3f; val b = if (left) .3f else .7f
    drawLine(color, Offset(w * a, 0f), Offset(w * b, h / 2), 2.5.dp.toPx(), StrokeCap.Round)
    drawLine(color, Offset(w * b, h / 2), Offset(w * a, h), 2.5.dp.toPx(), StrokeCap.Round)
}


@Composable
private fun StreakCard(p: Profile, streak: Streak, logged: Set<LocalDate>, today: LocalDate, modifier: Modifier, playing: Boolean) {
    val doneToday = today in logged
    val dark = LocalDarkTheme.current
    val warmBg = if (dark) Color(0xFF2E1E14) else Color(0xFFFFE9D6)
    val warmInk = if (dark) Color(0xFFFFA85C) else Color(0xFF993C08)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = warmBg) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Flame(lit = doneToday || streak.current > 0, Modifier.size(56.dp), playing)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        RollingNumber(streak.current, MaterialTheme.typography.displayLarge.copy(fontSize = 48.sp, lineHeight = 50.sp, color = warmInk))
                        Text(" day streak", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    Text(
                        when {
                            doneToday -> "Logged today. ${p.buddy.cat} is proud."
                            streak.current > 0 -> "Log a drink today to keep it going."
                            else -> "Log a drink to start a streak."
                        }, style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${streak.best}", style = MaterialTheme.typography.titleLarge)
                    Text("best", style = MaterialTheme.typography.labelMedium.copy(color = muted))
                }
            }
            Spacer(Modifier.height(16.dp))
            val monday = today.with(DayOfWeek.MONDAY)
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                for (i in 0..6) {
                    val d = monday.plusDays(i.toLong())
                    val on = d in logged
                    val iced = d in streak.frozen
                    val s by animateFloatAsState(if (on) 1f else .0f, spring(.45f, Spring.StiffnessLow), label = "tick")
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelMedium.copy(color = if (d == today) onSurface else muted))
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface.copy(alpha = if (d > today) .4f else 1f))
                            .then(if (d == today) Modifier.border(2.dp, warmInk, CircleShape) else Modifier), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(34.dp * s).clip(CircleShape).background(Color(0xFFFF8A3D)))
                            if (on) CheckmarkDraw(visible = true, color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            if (iced) Snowflake(Modifier.size(18.dp).semantics { contentDescription = "Streak freeze used" })
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Snowflake(Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    when (streak.freezes) {
                        0 -> "Log 7 days in a row to earn a streak freeze."
                        1 -> "1 streak freeze ready for a missed day."
                        else -> "${streak.freezes} streak freezes ready for missed days."
                    }, style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
fun Snowflake(modifier: Modifier) {
    val ink = if (LocalDarkTheme.current) Color(0xFF8FD0F5) else Color(0xFF1F78B4)
    Canvas(modifier) {
        val r = size.minDimension / 2
        val stroke = size.minDimension * .09f
        for (arm in 0 until 6) rotate(arm * 60f) {
            drawLine(ink, center, Offset(center.x, center.y - r * .92f), stroke, StrokeCap.Round)
            val fork = Offset(center.x, center.y - r * .52f)
            drawLine(ink, fork, Offset(center.x - r * .26f, center.y - r * .8f), stroke, StrokeCap.Round)
            drawLine(ink, fork, Offset(center.x + r * .26f, center.y - r * .8f), stroke, StrokeCap.Round)
        }
    }
}

@Composable
fun Flame(lit: Boolean, modifier: Modifier, playing: Boolean = true, wake: Int = 0) {
    val dark = LocalDarkTheme.current
    val clock = rememberRestingClock(wake, lit && playing && !LocalReducedMotion.current)
    Canvas(modifier.aspectRatio(.8f)) {
        val f = (1 - kotlin.math.cos(clock.floatValue / .7f * Math.PI.toFloat())) / 2
        val w = size.width; val h = size.height
        val sway = if (lit) (f - .5f) * w * .08f else 0f
        fun flame(scale: Float, color: Color) {
            val cx = w / 2; val bottom = h * .98f; val fw = w * scale; val fh = h * scale
            drawPath(Path().apply {
                moveTo(cx + sway * 1.6f, bottom - fh)
                cubicTo(cx + fw * .55f, bottom - fh * .6f, cx + fw * .5f, bottom - fh * .1f, cx, bottom)
                cubicTo(cx - fw * .5f, bottom - fh * .1f, cx - fw * .55f, bottom - fh * .6f, cx + sway * 1.6f, bottom - fh)
                close()
            }, color)
        }
        if (lit) { flame(1f, Color(0xFFFF6A1A)); flame(.68f + f * .04f, Color(0xFFFFA23A)); flame(.38f, Color(0xFFFFE08A)) }
        else if (dark) { flame(1f, Color(0xFF3A4354)); flame(.55f, Color(0xFF2B3342)) }
        else { flame(1f, Color(0xFFD9D2C7)); flame(.55f, Color(0xFFEAE4DA)) }
    }
}

@Composable
fun RollingNumber(n: Int, style: androidx.compose.ui.text.TextStyle) = NumberOdometer("$n", style)


@Composable
private fun MonthGrid(p: Profile, m: YearMonth, history: Map<LocalDate, DayStat>, frozen: Set<LocalDate>, today: LocalDate, selected: LocalDate, pick: (LocalDate) -> Unit) {
    val lead = m.atDay(1).dayOfWeek.value - 1
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth()) {
            DayOfWeek.entries.forEach {
                Text(it.getDisplayName(TextStyle.NARROW, LocalConfiguration.current.locales[0]), Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
            }
        }
        val cells = lead + m.lengthOfMonth()
        for (week in 0 until (cells + 6) / 7) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0..6) {
                    val dayNum = week * 7 + col - lead + 1
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (dayNum in 1..m.lengthOfMonth()) {
                            val d = m.atDay(dayNum)
                            DayCell(d, history[d], d in frozen, p.units, fillColor(p.buddy), p.buddy.accent, d == today, d == selected, d > today) { pick(d) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(d: LocalDate, stat: DayStat?, frozen: Boolean, units: Units, liquid: Color, accent: Color, isToday: Boolean, isSelected: Boolean, future: Boolean, onClick: () -> Unit) {
    val fill by animateFloatAsState((stat?.fraction ?: 0f).coerceIn(0f, 1f), spring(.7f, Spring.StiffnessVeryLow), label = "dayfill")
    val ring by animateDpAsState(if (isSelected) 2.5.dp else 0.dp, spring(.5f), label = "ring")
    val dark = LocalDarkTheme.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val cellBg = when {
        future && dark -> Color(0xFF1D2432)
        future -> Color(0xFFF7F3EC)
        dark -> Color(0xFF252E40)
        else -> Color(0xFFF1EADF)
    }
    Box(Modifier.fillMaxSize().padding(3.dp).clip(CircleShape)
        .clickable(enabled = !future, onClick = onClick)
        .semantics { selected = isSelected; contentDescription = "${d.format(DateTimeFormatter.ofPattern("MMMM d, yyyy"))}: ${units.format(stat?.ml ?: 0)}" + if (frozen) ", streak freeze used" else "" },
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            drawCircle(cellBg, r)
            if (fill > 0f) clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset.Zero, size)) }) {
                drawRect(liquid.copy(alpha = if (dark) .42f else .28f), Offset(0f, size.height * (1 - fill)), Size(size.width, size.height * fill))
            }
            if (stat?.hit == true) drawCircle(Color(0xFFFFC44D), r - 1.5.dp.toPx(), style = Stroke(3.dp.toPx()))
            if (isToday) drawCircle(accent, r - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
            if (ring > 0.dp) drawCircle(onSurface, r - ring.toPx() / 2, style = Stroke(ring.toPx()))
        }
        Text("${d.dayOfMonth}", style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 14.sp, color = when { future -> muted.copy(alpha = .5f); else -> onSurface }))
        if (frozen) Snowflake(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).size(11.dp))
    }
}

@Composable
private fun MonthStats(m: YearMonth, history: Map<LocalDate, DayStat>, units: Units) {
    val days = history.filterKeys { YearMonth.from(it) == m }.values
    val hit = days.count { it.hit }
    val avg = if (days.isEmpty()) 0 else days.sumOf { it.ml } / days.size
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stat("$hit", "goals hit", Modifier.weight(1f))
        Stat("${days.size}", "days logged", Modifier.weight(1f))
        Stat(units.amount(avg), "avg ${units.label} / day", Modifier.weight(1f))
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) =
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
    }

@Composable
private fun DayDetail(p: Profile, d: LocalDate, stat: DayStat?, entries: List<Entry>, onAdd: () -> Unit, onDelete: (Entry) -> Unit, onEdit: (Entry) -> Unit) {
    Card {
        Text(d.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")), style = MaterialTheme.typography.titleLarge)
        val goal = stat?.goal ?: p.goalMl
        val ml = stat?.ml ?: 0
        Text("${p.units.amount(ml)} of ${p.units.format(goal)} · ${percentOf(ml, goal)}%" + if (stat?.hit == true) " · goal hit" else "",
            style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))
        val f by animateFloatAsState((ml / goal.toFloat()).coerceIn(0f, 1f), spring(.8f, Spring.StiffnessLow), label = "bar")
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxWidth(f).height(10.dp).clip(CircleShape).background(fillColor(p.buddy)))
        }
        Spacer(Modifier.height(6.dp))
        if (entries.isEmpty()) Text("No drinks logged this day.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
        entries.reversed().forEach { e ->
            SwipeDeleteCollapseRow(
                key = e.id,
                onDelete = { onDelete(e) },
            ) { triggerDelete ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .clickable(onClickLabel = "Edit") { onEdit(e) }
                        .semantics { customActions = listOf(CustomAccessibilityAction("Delete") { triggerDelete(); true }) }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(e.drink.color.copy(alpha = .15f)), contentAlignment = Alignment.Center) {
                        Droplet(e.drink.color, Modifier.height(16.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${e.drink.label} · ${p.units.format(e.ml)}", style = MaterialTheme.typography.titleMedium)
                        Text(e.at.format(timeFmt) + if (e.drink.hydration < 1f) " · counts ${p.units.format(e.effectiveMl)}" else "",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        TextButton(onAdd, Modifier.fillMaxWidth()) { Text("+ Add drink for ${d.format(DateTimeFormatter.ofPattern("MMM d"))}", style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.primary)) }
    }
}
