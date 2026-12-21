package hero.water

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun GoalSettings(p: Profile, onProfile: (Profile) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    Surface(onClick = { editing = true }, modifier = Modifier.fillMaxWidth(),
        color = androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surface, accent, if (LocalDarkTheme.current) .16f else .09f), shape = RoundedCornerShape(24.dp)) {
        Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Daily goal", style = MaterialTheme.typography.titleMedium)
                Text(p.units.format(p.goalMl), style = MaterialTheme.typography.headlineLarge.copy(color = accent))
                Text("Edit goal and profile  ›", style = MaterialTheme.typography.bodyMedium.copy(color = accent),
                    modifier = Modifier.padding(top = 4.dp))
            }
            if (LocalDensity.current.fontScale < 1.5f) {
                Cat(CatAnim.Idle, Modifier.height(96.dp), playing = false)
            }
        }
    }
    if (editing) GoalSheet(p, onProfile) { editing = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalSheet(p: Profile, onProfile: (Profile) -> Unit, onDismiss: () -> Unit) {
    HeroSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Daily goal", style = MaterialTheme.typography.headlineLarge)
            Amount(p.units.amount(p.goalMl), "${p.units.label} a day", "goal",
                { onProfile(p.copy(goalMl = p.units.stepGoal(p.goalMl, -1))) }, { onProfile(p.copy(goalMl = p.units.stepGoal(p.goalMl, 1))) })
            val suggested = suggestedGoal(p.gender, p.weightKg, p.activity, p.climate)
            if (suggested != p.goalMl) TextButton({ onProfile(p.copy(goalMl = suggested)) }, Modifier.fillMaxWidth()) {
                Text("Use suggested ${p.units.format(suggested)}", style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.primary))
            }
            Amount(p.weightUnit.weight(p.weightKg), "your weight", "weight",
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
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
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
