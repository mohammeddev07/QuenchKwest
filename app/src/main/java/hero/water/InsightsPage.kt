package hero.water

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun InsightsPage(p: Profile, insights: Insights?, diary: String, onShare: () -> Unit = {}, onBack: () -> Unit) {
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
                    DiaryCard(diary)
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
private fun DiaryCard(diary: String) = Card {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Cat(CatAnim.Idle, Modifier.height(96.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Cat diary", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(diary, style = MaterialTheme.typography.bodyLarge)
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
