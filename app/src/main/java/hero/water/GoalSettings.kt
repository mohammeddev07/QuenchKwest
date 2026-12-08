package hero.water

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Settings' goal row. Editing happens in a panel of its own, with tap-only controls: anything draggable inside a
 * scrolling list gets changed by accident.
 */
@Composable
fun GoalSettings(p: Profile, onProfile: (Profile) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    OptionCard(false, { editing = true }, Modifier.fillMaxWidth()) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Daily goal: ${p.units.format(p.goalMl)}", style = MaterialTheme.typography.titleMedium)
                Text("${p.units.weight(p.weightKg)} · ${p.activity.label.lowercase()} · ${p.climate.label.lowercase()} weather", style = MaterialTheme.typography.bodyMedium)
            }
            Text("›", style = MaterialTheme.typography.titleLarge.copy(color = Muted))
        }
    }
    if (editing) GoalSheet(p, onProfile) { editing = false }
}

/** The number itself and what the suggestion is based on. Every tap saves at once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalSheet(p: Profile, onProfile: (Profile) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Cream) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Daily goal", style = MaterialTheme.typography.headlineLarge)
            Amount(p.units.amount(p.goalMl), "${p.units.label} a day", "goal",
                { onProfile(p.copy(goalMl = p.units.stepGoal(p.goalMl, -1))) }, { onProfile(p.copy(goalMl = p.units.stepGoal(p.goalMl, 1))) })
            // Only a suggestion: the goal never moves unless it's tapped.
            val suggested = suggestedGoal(p.gender, p.weightKg, p.activity, p.climate)
            if (suggested != p.goalMl) TextButton({ onProfile(p.copy(goalMl = suggested)) }, Modifier.fillMaxWidth()) {
                Text("Use suggested ${p.units.format(suggested)}", style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.primary))
            }
            Amount(p.units.weight(p.weightKg), "your weight", "weight",
                { onProfile(p.copy(weightKg = (p.weightKg - 1).coerceAtLeast(30))) }, { onProfile(p.copy(weightKg = (p.weightKg + 1).coerceAtMost(200))) })
            Picks(Activity.entries, p.activity, { it.label }) { onProfile(p.copy(activity = it)) }
            Picks(Climate.entries, p.climate, { it.label }) { onProfile(p.copy(climate = it)) }
        }
    }
}

@Composable
private fun Amount(value: String, caption: String, name: String, less: () -> Unit, more: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Stepper("−", "Decrease $name", less)
        Column(Modifier.width(200.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineLarge)
            Text(caption, style = MaterialTheme.typography.bodyMedium)
        }
        Stepper("+", "Increase $name", more)
    }
}

@Composable
fun <T> Picks(options: List<T>, selected: T, label: (T) -> String, pick: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            OptionCard(o == selected, { pick(o) }, Modifier.weight(1f).fillMaxHeight()) {
                Text(label(o), Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 14.dp), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
