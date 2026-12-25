package hero.water

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

private val shortDate = DateTimeFormatter.ofPattern("MMM d")

@Composable
fun InsightsPage(
    p: Profile,
    insights: Insights?,
    logs: Map<LocalDate, List<Entry>>,
    goalOn: (LocalDate) -> Int,
    streak: Streak,
    today: LocalDate,
    onShare: () -> Unit = {},
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton("Back to history", onBack) { Chevron(left = true) }
                    Text(stringResource(R.string.history_insights), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    IconButton(stringResource(R.string.share_weekly_card), onShare) { ShareGlyph(Modifier.fillMaxSize()) }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    DiaryCard(p.buddy, logs, goalOn, streak.frozen, today)
                    TrendCard(p.units, remember(logs, today) { trendOf(logs, goalOn, today, 14) }, p.goalMl)
                    MilestonesCard(remember(logs, streak) { milestonesOf(logs, goalOn, streak) })
                    if (insights == null) Card {
                        Text("Patterns are on the way", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text("Log drinks on 3 different days and your patterns show up here the day after.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        TimeOfDayCard(p.units, insights)
                        WeekCard(p.units, insights)
                        MixCard(insights)
                        Text("From the ${insights.days} days you logged in the 30 days before today.", Modifier.padding(horizontal = 24.dp),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryCard(
    buddy: Buddy,
    logs: Map<LocalDate, List<Entry>>,
    goalOn: (LocalDate) -> Int,
    frozen: Set<LocalDate>,
    today: LocalDate,
) = Card {
    var weeksAgo by remember { mutableIntStateOf(0) }
    val monday = today.with(DayOfWeek.MONDAY).minusDays(7L * (weeksAgo + 1))
    val range = "${monday.format(shortDate)} – ${monday.plusDays(6).format(shortDate)}"
    val diary = remember(logs, frozen, today, buddy, weeksAgo) { catDiary(logs, goalOn, frozen, today, buddy, weeksAgo) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("${buddy.cat}’s diary", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Text(range, style = MaterialTheme.typography.bodyMedium)
        }
        IconButton("Previous week", { weeksAgo++ }, enabled = weeksAgo < 12) { Chevron(left = true) }
        IconButton("Next week", { weeksAgo-- }, enabled = weeksAgo > 0) { Chevron(left = false) }
    }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Cat(CatAnim.Idle, Modifier.height(92.dp))
        Spacer(Modifier.width(14.dp))
        Text(diary, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun TrendCard(units: Units, points: List<TrendPoint>, fallbackGoal: Int) = Card {
    val logged = points.filter { it.ml > 0 }
    val avg = if (logged.isEmpty()) 0 else logged.sumOf { it.ml } / logged.size
    val hits = points.count { it.ml >= it.goal && it.goal > 0 }
    Title("14-day trend", "Avg ${units.format(avg)} · $hits/${points.size} goals hit")
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(if (shown) 1f else 0f, spring(.9f, Spring.StiffnessLow), label = "trend")
    val refGoal = points.lastOrNull()?.goal?.coerceAtLeast(1) ?: fallbackGoal.coerceAtLeast(1)
    val ceiling = (maxOf(points.maxOfOrNull { maxOf(it.ml, it.goal) } ?: refGoal, refGoal) * 1.12f).coerceAtLeast(1f)
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val goalColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    Spacer(Modifier.height(4.dp))
    Canvas(Modifier.fillMaxWidth().height(132.dp)) {
        val count = points.size.coerceAtLeast(1)
        val gap = 6.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4.dp.toPx())
        val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        val goalY = size.height * (1f - (refGoal / ceiling).coerceIn(0f, 1f))
        drawLine(
            color = goalColor,
            start = Offset(0f, goalY),
            end = Offset(size.width, goalY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
        )
        points.forEachIndexed { index, point ->
            val left = index * (barWidth + gap)
            val fraction = (point.ml / ceiling).coerceIn(0f, 1f) * progress
            val minTick = 4.dp.toPx()
            val h = if (point.ml > 0) maxOf(size.height * fraction, minTick) else minTick
            val color = when {
                point.ml <= 0 -> track
                point.ml >= point.goal -> primary
                else -> primary.copy(alpha = 0.45f)
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(left, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = radius,
            )
        }
    }
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(points.firstOrNull()?.date?.format(shortDate) ?: "", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Goal ${units.format(refGoal)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Today", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MilestonesCard(milestones: List<Milestone>) = Card {
    val unlocked = milestones.count { it.unlocked }
    Title("Milestones", "$unlocked of ${milestones.size} unlocked")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        milestones.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { m -> MilestoneTile(m, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MilestoneTile(m: Milestone, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        modifier = modifier.alpha(if (m.unlocked) 1f else 0.6f),
        shape = RoundedCornerShape(18.dp),
        color = if (m.unlocked) primary.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, if (m.unlocked) primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier.size(10.dp).clip(CircleShape)
                        .background(if (m.unlocked) primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                )
                Text(m.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
            Text(m.detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun TimeOfDayCard(units: Units, insights: Insights) = Card {
    val top = insights.parts.maxBy { it.value }
    Title("You drink most in the ${top.key.label.lowercase()}".replace("in the night", "at night"), "Average per day, by time of day")
    insights.parts.forEach { (part, ml) ->
        BarRow(part.label, units.format(ml), ml / top.value.coerceAtLeast(1).toFloat(), note = part.hours)
    }
}

@Composable
private fun WeekCard(units: Units, insights: Insights) = Card {
    val now = insights.lastSeven
    val before = insights.sevenBefore
    val change = if (now != null && before != null && before > 0) ((now - before) * 100f / before).roundToInt() else null
    Title(
        when {
            change == null -> "Your week"
            abs(change) < 5 -> "Steady week"
            change > 0 -> "Up $change% this week"
            else -> "Down ${-change}% this week"
        }, "Average per logged day",
    )
    val rows = listOf("Last 7 days" to now, "7 days before" to before, "Weekdays" to insights.weekday, "Weekends" to insights.weekend)
    val top = rows.maxOf { it.second ?: 0 }.coerceAtLeast(1)
    rows.forEachIndexed { index, (label, ml) ->
        if (index == 2) Spacer(Modifier.height(12.dp))
        BarRow(label, ml?.let(units::format) ?: "No drinks", (ml ?: 0) / top.toFloat())
    }
}

@Composable
private fun MixCard(insights: Insights) = Card {
    val poured = insights.mix.sumOf { it.second }.coerceAtLeast(1)
    Title("Mostly ${insights.mix.first().first.label.lowercase()}", "Share of everything you drank")
    insights.mix.forEach { (drink, ml) ->
        val share = ml / poured.toFloat()
        val percent = (share * 100).roundToInt()
        BarRow(drink.label, if (percent == 0) "Under 1%" else "$percent%", share, drink = drink)
    }
}

@Composable
private fun Title(title: String, note: String) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    Text(note, style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun BarRow(label: String, value: String, fraction: Float, note: String? = null, drink: Drink? = null) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val width by animateFloatAsState(if (shown) fraction.coerceIn(0f, 1f) else 0f, spring(.9f, Spring.StiffnessLow), label = "bar")
    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp).semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (drink != null) {
                Droplet(drink.color, Modifier.height(16.dp))
                Spacer(Modifier.width(8.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.width(12.dp))
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxWidth(width).height(10.dp).clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)).background(MaterialTheme.colorScheme.primary))
        }
    }
}
