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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Settings' goal section: the number itself, what the suggestion is based on, and the buddy. Every change saves at once. */
@Composable
fun GoalSettings(p: Profile, onProfile: (Profile) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Stepper("−", "Decrease goal") { onProfile(p.copy(goalMl = (p.goalMl - 50).coerceAtLeast(1000))) }
        Column(Modifier.width(200.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("%,d".format(p.goalMl), style = MaterialTheme.typography.headlineLarge)
            Text("ml a day", style = MaterialTheme.typography.bodyMedium)
        }
        Stepper("+", "Increase goal") { onProfile(p.copy(goalMl = (p.goalMl + 50).coerceAtMost(6000))) }
    }
    // Only a suggestion: the goal never moves unless it's tapped.
    val suggested = suggestedGoal(p.gender, p.weightKg, p.activity, p.climate)
    if (suggested != p.goalMl) TextButton({ onProfile(p.copy(goalMl = suggested)) }, Modifier.fillMaxWidth()) {
        Text("Use suggested %,d ml".format(suggested), style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.primary))
    }
    var kg by remember(p.weightKg) { mutableIntStateOf(p.weightKg) }
    Text("Weight: $kg kg", style = MaterialTheme.typography.bodyMedium)
    Ruler(p.weightKg, 30..200, { kg = it }, onSettle = { onProfile(p.copy(weightKg = it)) }) // saved on release, not per tick
    Picks(Activity.entries, p.activity, { it.label }) { onProfile(p.copy(activity = it)) }
    Picks(Climate.entries, p.climate, { it.label }) { onProfile(p.copy(climate = it)) }
    Text("Your buddy", style = MaterialTheme.typography.bodyMedium)
    Picks(Buddy.entries, p.buddy, { it.cat }) { onProfile(p.copy(buddy = it)) }
}

@Composable
private fun <T> Picks(options: List<T>, selected: T, label: (T) -> String, pick: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            OptionCard(o == selected, { pick(o) }, Modifier.weight(1f).fillMaxHeight()) {
                Text(label(o), Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 14.dp), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
