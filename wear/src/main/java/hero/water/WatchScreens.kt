package hero.water

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.BasicSwipeToDismissBox
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text as WearText
import hero.water.shared.R
import kotlinx.coroutines.delay

private val Sky = Color(0xFF8CC8FF)
private val Ink = Color(0xFF00325A)
private val Muted = Color(0xFFB4BFCC)

@OptIn(ExperimentalTextApi::class)
private fun outfit(w: Int) = Font(R.font.outfit, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

private val Outfit = FontFamily(outfit(400), outfit(500), outfit(600), outfit(700))

@Composable
fun WatchTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = ColorScheme(primary = Sky, onPrimary = Ink),
    content = content,
)

@Composable
fun WatchApp(
    day: WatchDay?, loading: Boolean, failed: Boolean, added: Entry?,
    onAdd: (Drink, Int) -> Unit, onUndo: () -> Unit, onAddedShown: () -> Unit,
) {
    var picked by remember { mutableStateOf<Drink?>(null) }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(added) { if (added != null) { picked = null; haptic.performHapticFeedback(HapticFeedbackType.Confirm); delay(4_000); onAddedShown() } }
    AppScaffold {
        when {
            loading -> Box(Modifier.fillMaxSize().background(Color.Black))
            day == null -> Message(if (failed) "Can't reach Google Play services. Try again in a moment." else "Open QuenchKwest on your phone to get started.")
            else -> BasicSwipeToDismissBox(
                onDismissed = { if (added != null) onAddedShown() else picked = null },
                userSwipeEnabled = added != null || picked != null,
            ) { behind ->
                val drink = picked
                when {
                    !behind && added != null -> Added(day.units, added, onUndo)
                    !behind && drink != null -> Amounts(day.units, drink) { onAdd(drink, it) }
                    else -> Today(day, onQuick = { onAdd(day.quick.first, day.quick.second) }, onPick = { picked = it })
                }
            }
        }
    }
}

@Composable
private fun Scrolling(content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    val focus = remember { FocusRequester() }
    ScreenScaffold(scroll) {
        Column(
            Modifier.fillMaxSize().background(Color.Black)
                .rotaryScrollable(RotaryScrollableDefaults.behavior(scroll), focus).verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp), content = content,
        )
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun Today(day: WatchDay, onQuick: () -> Unit, onPick: (Drink) -> Unit) = Scrolling {
    val screen = LocalConfiguration.current.screenHeightDp.dp
    Box(Modifier.fillMaxWidth().heightIn(min = screen), contentAlignment = Alignment.TopCenter) {
        CircularProgressIndicator(
            progress = { (day.ml / day.goalMl.toFloat()).coerceIn(0f, 1f) }, Modifier.size(screen).padding(3.dp),
            startAngle = 305f, endAngle = 235f, strokeWidth = 6.dp,
            colors = ProgressIndicatorDefaults.colors(indicatorColor = Sky, trackColor = Color(0xFF23303D)),
        )
        Column(Modifier.padding(top = 23.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            MoodCat(day.mood, Modifier.height(52.dp).semantics { contentDescription = "Your cat, ${day.mood.label}" })
            Text("${day.percent}%", color = Sky, fontSize = 28.sp, lineHeight = 30.sp, fontWeight = FontWeight(700))
            Text("${day.units.amount(day.ml)} of ${day.units.format(day.goalMl)}", color = Muted, fontSize = 13.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(5.dp))
            val (drink, ml) = day.quick
            Button(onQuick, Modifier.widthIn(max = 106.dp).height(36.dp).semantics { contentDescription = "Add ${day.units.format(ml)} ${drink.label.lowercase()}" },
                contentPadding = PaddingValues(horizontal = 14.dp)) {
                Text("+ ${day.units.format(ml)}", fontSize = 15.sp, fontWeight = FontWeight(700), maxLines = 1)
            }
        }
    }
    if (day.streak > 0) Text("${day.streak} day streak", color = Color(0xFFFFB273), fontSize = 15.sp, fontWeight = FontWeight(600))
    if (day.waiting > 0) Text("Will sync when your phone is near", Modifier.padding(horizontal = 24.dp), color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
    Heading("Add a drink")
    Drink.entries.forEach { drink -> Row(drink.label, drink) { onPick(drink) } }
    Spacer(Modifier.height(40.dp))
}

@Composable
private fun Amounts(units: Units, drink: Drink, onPick: (Int) -> Unit) = Scrolling {
    Spacer(Modifier.height(26.dp))
    Heading(drink.label)
    units.presets.forEach { ml -> Row(units.format(ml), drink) { onPick(ml) } }
    Spacer(Modifier.height(40.dp))
}

@Composable
private fun Added(units: Units, entry: Entry, onUndo: () -> Unit) = ScreenScaffold {
    Column(Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 20.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Cat(CatAnim.Jump, Modifier.height(64.dp))
        Text("Added ${units.format(entry.ml)}", fontSize = 17.sp, fontWeight = FontWeight(700), textAlign = TextAlign.Center)
        Text(entry.drink.label, color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        FilledTonalButton(onUndo, Modifier.height(40.dp)) { Text("Undo", fontSize = 15.sp, fontWeight = FontWeight(600)) }
    }
}

@Composable
private fun Message(text: String) = ScreenScaffold {
    Column(Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Cat(CatAnim.Idle, Modifier.height(64.dp))
        Spacer(Modifier.height(8.dp))
        Text(text, textAlign = TextAlign.Center, fontSize = 15.sp)
    }
}

@Composable
private fun MoodCat(mood: CatMood, modifier: Modifier) {
    val now = when (mood) {
        CatMood.Asleep -> CatAnim.Sleep
        CatMood.Dozy -> CatAnim.Doze
        CatMood.Content -> CatAnim.Idle
        CatMood.Thrilled -> CatAnim.Jump
    }
    var resting by remember(mood) { mutableStateOf(false) }
    LaunchedEffect(mood, resting) { if (resting) { delay(2_500); resting = false } }
    Cat(if (resting) CatAnim.Idle else now, modifier) { resting = true }
}

@Composable
private fun Heading(text: String) =
    Text(text, Modifier.padding(top = 8.dp, bottom = 2.dp).semantics { heading() }, fontSize = 16.sp, fontWeight = FontWeight(600))

@Composable
private fun Row(label: String, drink: Drink, onClick: () -> Unit) =
    FilledTonalButton(onClick, Modifier.fillMaxWidth(.84f), shape = CircleShape, colors = ButtonDefaults.filledTonalButtonColors()) {
        Droplet(drink.color, Modifier.height(18.dp).padding(end = 8.dp))
        Text(label, fontSize = 15.sp, fontWeight = FontWeight(500))
    }

@Composable
private fun Text(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified, fontWeight: FontWeight? = null, textAlign: TextAlign? = null, maxLines: Int = Int.MAX_VALUE,
) = WearText(text, modifier, color = color, fontSize = fontSize, lineHeight = lineHeight, fontWeight = fontWeight,
    fontFamily = Outfit, textAlign = textAlign, maxLines = maxLines)
