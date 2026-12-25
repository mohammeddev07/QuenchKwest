package hero.water

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.BasicSwipeToDismissBox
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.requestFocusOnHierarchyActive
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ButtonColors
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TextButton
import androidx.wear.compose.material3.TextButtonDefaults
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.material3.Typography
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.material3.timeTextCurvedText
import hero.water.shared.R
import kotlin.math.abs
import kotlinx.coroutines.delay

private val CROWN_STEP = 24.dp
private const val DOUBLE_TAP_MS = 600L

@OptIn(ExperimentalTextApi::class)
private fun outfit(w: Int) = Font(R.font.outfit, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

private val Outfit = FontFamily(outfit(400), outfit(500), outfit(600), outfit(700))

fun watchColors(buddy: Buddy): ColorScheme {
    val (primary, dim, onPrimary, container, onContainer) = when (buddy) {
        Buddy.Water -> listOf(Color(0xFF8CC8FF), Color(0xFF6FB2EE), Color(0xFF00325A), Color(0xFF12456F), Color(0xFFD3E9FF))
        Buddy.Milk -> listOf(Color(0xFFA6C4F5), Color(0xFF8AAEE8), Color(0xFF0F2C59), Color(0xFF1E3A63), Color(0xFFDCEAFF))
        Buddy.Coffee -> listOf(Color(0xFFF0AD77), Color(0xFFDC965F), Color(0xFF4A2200), Color(0xFF5D3413), Color(0xFFFFE2C9))
        Buddy.Cola -> listOf(Color(0xFFFF8C73), Color(0xFFE8735A), Color(0xFF541206), Color(0xFF6B2113), Color(0xFFFFDAD2))
    }
    return ColorScheme(
        primary = primary, primaryDim = dim, onPrimary = onPrimary,
        primaryContainer = container, onPrimaryContainer = onContainer,
        tertiary = Color(0xFFFFB273), onTertiary = Color(0xFF4A2300),
        surfaceContainerLow = Color(0xFF18222C), surfaceContainer = Color(0xFF1E2A36), surfaceContainerHigh = Color(0xFF2B3A49),
        onSurface = Color(0xFFF1F5FA), onSurfaceVariant = Color(0xFFB4BFCC),
    )
}

private val Type = Typography().run {
    copy(
        titleLarge = titleLarge.copy(fontFamily = Outfit), titleMedium = titleMedium.copy(fontFamily = Outfit),
        labelMedium = labelMedium.copy(fontFamily = Outfit), bodyLarge = bodyLarge.copy(fontFamily = Outfit),
        bodySmall = bodySmall.copy(fontFamily = Outfit), bodyExtraSmall = bodyExtraSmall.copy(fontFamily = Outfit),
        numeralSmall = numeralSmall.copy(fontFamily = Outfit), numeralExtraSmall = numeralExtraSmall.copy(fontFamily = Outfit),
    )
}

@Composable
fun WatchTheme(buddy: Buddy = Buddy.Water, content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = watchColors(buddy),
    typography = Type,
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
    WatchTheme(day?.buddy ?: Buddy.Water) {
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
                        !behind && drink != null -> Amount(day.units, drink, if (drink == Drink.Water) day.water else day.units.usual) { onAdd(drink, it) }
                        else -> Today(day, onAdd = onAdd, onPick = { picked = it })
                    }
                }
            }
        }
    }
}

@Composable
private fun Today(day: WatchDay, onAdd: (Drink, Int) -> Unit, onPick: (Drink) -> Unit) {
    val list = rememberTransformingLazyColumnState()
    val morph = rememberTransformationSpec()
    ScreenScaffold(list, timeText = { TimeText(contentPadding = PaddingValues(top = 12.dp)) { timeTextCurvedText(it) } }) {
        TransformingLazyColumn(
            Modifier.fillMaxSize().background(Color.Black), list, contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item { Glance(day) { onAdd(Drink.Water, day.water) } }
            if (day.streak > 0) item { Text("${day.streak} day streak", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.titleMedium) }
            if (day.waiting > 0) item { Note("Will sync when your phone is near") }
            if (day.presets.isNotEmpty()) {
                item { Heading("Favorites") }
                day.presets.forEach { preset ->
                    val label = "${preset.name.ifEmpty { preset.drink.label }} · ${day.units.format(preset.ml)}"
                    item { DrinkButton(label, preset.drink, Modifier.transformedHeight(this, morph), SurfaceTransformation(morph)) { onAdd(preset.drink, preset.ml) } }
                }
            }
            item { Heading("More water") }
            item { Sizes(day) { onAdd(Drink.Water, it) } }
            item {
                DrinkButton("Other amount", Drink.Water, Modifier.transformedHeight(this, morph), SurfaceTransformation(morph)) { onPick(Drink.Water) }
            }
            val others = Drink.entries.filter { it != Drink.Water && it !in day.hiddenDrinks }
            if (others.isNotEmpty()) {
                item { Heading("Other drinks") }
                others.forEach { drink ->
                    item { DrinkButton(drink.label, drink, Modifier.transformedHeight(this, morph), SurfaceTransformation(morph)) { onPick(drink) } }
                }
            }
        }
    }
}

@Composable
private fun Glance(day: WatchDay, onAdd: () -> Unit) {
    val screen = LocalConfiguration.current.screenHeightDp.dp
    val amount = day.units.format(day.water)
    Box(Modifier.fillMaxWidth().height(screen)) {
        CircularProgressIndicator(
            progress = { (day.ml / day.goalMl.toFloat()).coerceIn(0f, 1f) }, Modifier.size(screen).padding(3.dp),
            startAngle = 155f, endAngle = 25f, strokeWidth = 6.dp,
        )
        Column(Modifier.fillMaxWidth().padding(top = screen * .18f), horizontalAlignment = Alignment.CenterHorizontally) {
            MoodCat(day.mood, Modifier.height(screen * .22f).semantics { contentDescription = "Your cat, ${day.mood.label}" })
            Text("${day.percent}%", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.numeralSmall)
            Text("${day.units.amount(day.ml)} of ${day.units.format(day.goalMl)}", color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
        }
        EdgeAction("+ $amount", "Add $amount water", "water", onClick = onAdd)
    }
}

@Composable
private fun BoxScope.EdgeAction(label: String, description: String, note: String? = null, colors: ButtonColors = ButtonDefaults.buttonColors(), onClick: () -> Unit) =
    EdgeButton(onClick, Modifier.align(Alignment.BottomCenter).semantics { contentDescription = description }, buttonSize = EdgeButtonSize.Small, colors = colors) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            if (note != null) Text(note, style = MaterialTheme.typography.bodyExtraSmall, maxLines = 1)
        }
    }

@Composable
private fun Sizes(day: WatchDay, onAdd: (Int) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    day.units.presets.filter { it != day.water }.takeLast(3).forEach { ml ->
        TextButton({ onAdd(ml) }, Modifier.size(52.dp).semantics { contentDescription = "Add ${day.units.format(ml)} water" },
            shapes = TextButtonDefaults.animatedShapes(), colors = TextButtonDefaults.filledTonalTextButtonColors()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(day.units.amount(ml), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                Text(day.units.label, style = MaterialTheme.typography.bodyExtraSmall, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Amount(units: Units, drink: Drink, start: Int, onAdd: (Int) -> Unit) {
    var ml by remember { mutableIntStateOf(start) }
    var turned by remember { mutableFloatStateOf(0f) }
    val haptic = LocalHapticFeedback.current
    val notch = with(LocalDensity.current) { CROWN_STEP.toPx() }
    fun step(direction: Int) {
        val next = units.stepDrink(ml, direction)
        if (next == ml) return
        ml = next
        haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    ScreenScaffold {
        Box(Modifier.fillMaxSize().background(Color.Black)
            .onRotaryScrollEvent { event ->
                turned += event.verticalScrollPixels
                while (abs(turned) >= notch) {
                    val direction = if (turned > 0) 1 else -1
                    step(direction)
                    turned -= direction * notch
                }
                true
            }
            .requestFocusOnHierarchyActive().focusTarget()) {
            Column(Modifier.align(Alignment.Center).padding(bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(drink.label, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepButton("\u2212", "Less") { step(-1) }
                    Column(Modifier.width(78.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(units.amount(ml), color = MaterialTheme.colorScheme.primary, maxLines = 1,
                            style = if (ml < 1000) MaterialTheme.typography.numeralSmall else MaterialTheme.typography.numeralExtraSmall)
                        Text(units.label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    StepButton("+", "More") { step(1) }
                }
            }
            EdgeAction("Add", "Add ${units.format(ml)} ${drink.label.lowercase()}") { onAdd(ml) }
        }
    }
}

@Composable
private fun StepButton(sign: String, description: String, onClick: () -> Unit) =
    TextButton(onClick, Modifier.size(48.dp).semantics { contentDescription = description },
        shapes = TextButtonDefaults.animatedShapes(), colors = TextButtonDefaults.filledTonalTextButtonColors()) {
        Text(sign, style = MaterialTheme.typography.titleLarge)
    }

@Composable
private fun Added(units: Units, entry: Entry, onUndo: () -> Unit) = ScreenScaffold {
    var ready by remember(entry) { mutableStateOf(false) }
    LaunchedEffect(entry) { delay(DOUBLE_TAP_MS); ready = true }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.align(Alignment.Center).padding(bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Cat(CatAnim.Jump, Modifier.height(60.dp))
            Text("Added ${units.format(entry.ml)}", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(entry.drink.label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        EdgeAction("Undo", "Undo ${units.format(entry.ml)} ${entry.drink.label.lowercase()}", colors = ButtonDefaults.filledTonalButtonColors()) { if (ready) onUndo() }
    }
}

@Composable
private fun Message(text: String) = ScreenScaffold {
    Column(Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 24.dp), Arrangement.spacedBy(8.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Cat(CatAnim.Idle, Modifier.height(64.dp))
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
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
    Text(text, Modifier.padding(top = 8.dp, bottom = 2.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)

@Composable
private fun Note(text: String) =
    Text(text, Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)

@Composable
private fun DrinkButton(label: String, drink: Drink, modifier: Modifier, transformation: SurfaceTransformation, onClick: () -> Unit) =
    FilledTonalButton(onClick, modifier.fillMaxWidth(.84f), transformation = transformation,
        icon = { Droplet(drink.color, Modifier.height(20.dp)) }) {
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
