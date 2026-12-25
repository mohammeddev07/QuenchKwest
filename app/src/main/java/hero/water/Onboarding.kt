package hero.water

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.BorderStroke
import android.Manifest
import android.app.Activity as AndroidActivity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Step { Welcome, Buddy, Gender, Weight, Mouthful, Activity, Climate, Schedule, Goal, Reminders, Ready }


@Composable
fun Onboarding(onDone: (Profile) -> Unit, onRestored: () -> Unit = {}) {
    var step by rememberSaveable { mutableStateOf(Step.Welcome) }
    var p by rememberSaveable { mutableStateOf(Profile()) }
    var goalTouched by rememberSaveable { mutableStateOf(false) }
    var answered by rememberSaveable { mutableStateOf(setOf<Step>()) }
    fun go(to: Step) {
        if (to == Step.Goal && !goalTouched) p = p.copy(goalMl = suggestedGoal(p.gender, p.weightKg, p.activity, p.climate))
        answered += step
        step = to
    }
    BackHandler(step != Step.Welcome) { step = Step.entries[step.ordinal - 1] }

    HeroTheme(p.buddy) { Column(Modifier.fillMaxSize().systemBarsPadding()) {
        val showBar = step != Step.Welcome && step != Step.Ready
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedVisibility(showBar, enter = fadeIn(), exit = fadeOut()) {
                Surface(onClick = { step = Step.entries[step.ordinal - 1] }, shape = CircleShape, color = Color.Transparent,
                    modifier = Modifier.size(48.dp).semantics { contentDescription = "Back" }) {
                    val ink = MaterialTheme.colorScheme.onSurface
                    Canvas(Modifier.padding(16.dp)) {
                        val w = size.width; val h = size.height
                        drawLine(ink, Offset(w * .65f, 0f), Offset(w * .25f, h / 2), 2.5.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                        drawLine(ink, Offset(w * .25f, h / 2), Offset(w * .65f, h), 2.5.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                    }
                }
            }
            if (showBar) {
                val progress by animateFloatAsState(step.ordinal / (Step.entries.size - 2f), spring(.8f, Spring.StiffnessLow), label = "progress")
                Box(Modifier.weight(1f).semantics { contentDescription = "Step ${step.ordinal} of ${Step.entries.size - 2}" }.padding(end = 56.dp).height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline)) {
                    Box(Modifier.fillMaxWidth(progress).height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                }
            }
        }

        AnimatedContent(step, Modifier.weight(1f), transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            (slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { dir * it / 3 } + fadeIn(tween(300, 90))) togetherWith
                (slideOutHorizontally(tween(420, easing = FastOutSlowInEasing)) { -dir * it / 3 } + fadeOut(tween(160)))
        }, label = "step") { s ->
            val next = { if (step == s) go(Step.entries[s.ordinal + 1]) }
            BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 640.dp
            val pageHeight = if (s == Step.Welcome) maxHeight else maxOf(maxHeight, 600.dp * LocalDensity.current.fontScale)
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).height(pageHeight).padding(horizontal = 24.dp)) {
                when (s) {
                    Step.Welcome -> Welcome(compact, next, onRestored)
                    Step.Buddy -> BuddyPage(p.buddy, next) { p = p.copy(buddy = it) }
                    Step.Gender -> Question("How should we size your goal?", "Bodies use water differently. This only tunes the math.") {
                        Gender.entries.forEachIndexed { i, g ->
                            Choice(g.label, null, s in answered && p.gender == g, i) { p = p.copy(gender = g); next() }
                        }
                    }
                    Step.Weight -> WeightPage(p.weightKg, p.lb, { p = p.copy(lb = it) }, next) { p = p.copy(weightKg = it) }
                    Step.Mouthful -> MouthfulPage(p.units, { p = p.copy(units = it) }, next)
                    Step.Activity -> Question("How active is a usual day?", "Sweat counts. More movement, more sips.", mascot = false) {
                        Activity.entries.forEachIndexed { i, a ->
                            Choice(a.label, a.note, s in answered && p.activity == a, i, cat = listOf(CatAnim.Sleep, CatAnim.Idle, CatAnim.Run)[i]) {
                                p = p.copy(activity = a); next()
                            }
                        }
                    }
                    Step.Climate -> Question("What's the weather like?", "Warm days pull more water out of you.") {
                        Climate.entries.forEachIndexed { i, c ->
                            Choice("${listOf("❄️", "⛅", "☀️")[i]}  ${c.label}", listOf("Below 15°C", "15–25°C", "Above 25°C")[i], s in answered && p.climate == c, i) {
                                p = p.copy(climate = c); next()
                            }
                        }
                    }
                    Step.Schedule -> SchedulePage(p, next) { p = it }
                    Step.Goal -> GoalPage(p, next) { goalTouched = true; p = p.copy(goalMl = it) }
                    Step.Reminders -> RemindersPage(p) { on -> p = p.copy(reminders = on); next() }
                    Step.Ready -> ReadyPage(p) { onDone(p) }
                }
            }
            }
        }
    } }
}


@Composable
private fun Title(title: String, sub: String?) {
    Spacer(Modifier.height(12.dp))
    DecodeText(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.enter(0))
    if (sub != null) {
        Spacer(Modifier.height(8.dp))
        Text(sub, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.enter(1))
    }
    Spacer(Modifier.height(28.dp))
}

@Composable
private fun Question(title: String, sub: String, mascot: Boolean = true, options: @Composable () -> Unit) {
    Title(title, sub)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { options() }
    if (mascot) Box(Modifier.fillMaxSize().enter(6), contentAlignment = Alignment.BottomEnd) { Cat(CatAnim.Idle, Modifier.height(140.dp).padding(bottom = 12.dp)) }
}

@Composable
private fun Choice(label: String, note: String?, selected: Boolean, index: Int, cat: CatAnim? = null, onClick: () -> Unit) {
    OptionCard(selected, onClick, Modifier.fillMaxWidth().enter(index + 2)) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = if (cat != null) 10.dp else 20.dp), verticalAlignment = Alignment.CenterVertically) {
            if (cat != null) { Cat(cat, Modifier.size(64.dp), playing = selected); Spacer(Modifier.width(14.dp)) }
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium)
            }
            Radio(selected)
        }
    }
}

@Composable
private fun Radio(selected: Boolean) {
    val accent = MaterialTheme.colorScheme.primary
    val dot by animateDpAsState(if (selected) 12.dp else 0.dp, spring(.45f, Spring.StiffnessMedium), label = "dot")
    Box(Modifier.size(26.dp).clip(CircleShape).background(if (selected) accent.copy(alpha = .15f) else MaterialTheme.colorScheme.outline), contentAlignment = Alignment.Center) {
        Box(Modifier.size(dot).clip(CircleShape).background(accent))
    }
}

@Composable
private fun Bottom(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Spacer(Modifier.height(12.dp))
    BigButton(text, Modifier.padding(bottom = 16.dp), enabled, onClick)
}


private tailrec fun Context.findActivity(): AndroidActivity? = when (this) {
    is AndroidActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Welcome(compact: Boolean, next: () -> Unit, onRestored: () -> Unit) {
    val reducedMotion = LocalReducedMotion.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var arrived by remember { mutableStateOf(reducedMotion) }
    val x = remember { Animatable(if (reducedMotion) 0f else -1.4f) }
    var restoring by remember { mutableStateOf(false) }
    var restoreMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            x.snapTo(0f)
            arrived = true
        } else {
            x.animateTo(0f, tween(1500, easing = FastOutSlowInEasing))
            arrived = true
        }
    }
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        BoxWithConstraints(Modifier.fillMaxWidth().height(if (compact) 150.dp else 240.dp), contentAlignment = Alignment.BottomCenter) {
            val w = maxWidth
            val animPop by animateFloatAsState(if (arrived) 1f else 0f, spring(.45f, Spring.StiffnessLow), label = "bubble")
            val pop = if (reducedMotion) (if (arrived) 1f else 0f) else animPop
            Box(Modifier.align(Alignment.TopCenter).offset(x = 70.dp).graphicsLayer {
                alpha = pop.coerceIn(0f, 1f); scaleX = .6f + .4f * pop; scaleY = .6f + .4f * pop
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f)
            }) {
                Surface(shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                    Text("Meow! Thirsty?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                }
            }
            Cat(if (arrived) CatAnim.Idle else CatAnim.Run, Modifier.height(if (compact) 105.dp else 180.dp).offset(x = w * x.value))
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Bottom) {
            Buddy.entries.forEachIndexed { i, b -> Bobbing(i) { VesselArt(b, .35f + i * .15f, Modifier.height(if (compact) 44.dp else 64.dp)) } }
        }
        Spacer(Modifier.weight(1f))
        if (arrived) {
            Text("QuenchKwest", autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 64.sp), maxLines = 1, softWrap = false, style = MaterialTheme.typography.displayLarge, modifier = Modifier.enter(0))
            Spacer(Modifier.height(10.dp))
            Text("Every sip fills your buddy up.\nKeep them topped up and they'll keep you going.",
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.enter(1))
        } else Spacer(Modifier.height(130.dp))
        Spacer(Modifier.height(24.dp))
    }
    Box(Modifier.enter(3)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(12.dp))
            BigButton("Get started", enabled = !restoring, onClick = next)
            TextButton(
                onClick = {
                    val activity = ctx.findActivity() ?: return@TextButton
                    restoring = true
                    restoreMessage = null
                    scope.launch {
                        try {
                            if (Sync.signInAndRestore(activity)) {
                                onRestored()
                            } else {
                                restoreMessage = ctx.getString(R.string.onboarding_no_backup)
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: GetCredentialCancellationException) {
                        } catch (_: NoCredentialException) {
                            restoreMessage = ctx.getString(R.string.onboarding_no_account)
                        } catch (_: Exception) {
                            restoreMessage = ctx.getString(R.string.onboarding_signin_error)
                        } finally {
                            restoring = false
                        }
                    }
                },
                enabled = !restoring,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
            ) {
                Text(
                    stringResource(if (restoring) R.string.onboarding_restoring else R.string.onboarding_restore_button),
                    style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                )
            }
            restoreMessage?.let { msg ->
                Text(
                    msg,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Bobbing(i: Int, content: @Composable () -> Unit) {
    if (LocalReducedMotion.current) {
        content()
        return
    }
    val y = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(i * 180L)
        while (true) { y.animateTo(-6f, tween(900, easing = FastOutSlowInEasing)); y.animateTo(0f, tween(900, easing = FastOutSlowInEasing)) }
    }
    Box(Modifier.graphicsLayer { translationY = y.value * density }) { content() }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.BuddyPage(buddy: Buddy, next: () -> Unit, pick: (Buddy) -> Unit) {
    Title("Pick your hydration buddy", "Their drink fills up as you do.")
    var jumps by remember { mutableIntStateOf(0) }
    var jumping by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
        Row(verticalAlignment = Alignment.Bottom) {
            AnimatedContent(buddy, transitionSpec = {
                (fadeIn(tween(220, 120)) + scaleIn(spring(.55f, Spring.StiffnessLow), .7f)) togetherWith (fadeOut(tween(120)) + scaleOut(tween(160), .8f))
            }, label = "vessel") { b -> VesselArt(b, .62f, Modifier.sizeIn(maxWidth = 200.dp, maxHeight = 250.dp), slosh = jumps) }
            Cat(if (jumping) CatAnim.Jump else CatAnim.Idle, Modifier.height(130.dp).offset(x = (-10).dp), replayKey = jumps) { jumping = false }
        }
    }
    AnimatedContent(buddy, transitionSpec = { (fadeIn() + slideInVertically { it / 2 }) togetherWith (fadeOut() + slideOutVertically { -it / 2 }) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp), label = "name") { b ->
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Meet ${b.cat}", style = MaterialTheme.typography.titleLarge)
            Text(b.tagline, style = MaterialTheme.typography.bodyMedium)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Buddy.entries.chunked(2).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { c, b ->
                    OptionCard(buddy == b, { if (buddy != b) { pick(b); jumping = true; jumps++ } }, Modifier.weight(1f).enter(2 + r * 2 + c)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            VesselArt(b, .55f, Modifier.height(48.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(b.cat, style = MaterialTheme.typography.titleMedium)
                                Text(b.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                            }
                        }
                    }
                }
            }
        }
    }
    Bottom("Choose ${buddy.cat}", onClick = next)
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.WeightPage(kg: Int, lb: Boolean, setLb: (Boolean) -> Unit, next: () -> Unit, set: (Int) -> Unit) {
    Title("What do you weigh?", "Drag the ruler. It's the biggest factor in your goal.")
    Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        val shown = if (lb) (kg * 2.20462).roundToInt() else kg
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.enter(2)) {
            AnimatedContent(shown, transitionSpec = {
                val up = targetState > initialState
                (slideInVertically(tween(160)) { if (up) it / 2 else -it / 2 } + fadeIn(tween(160))) togetherWith
                    (slideOutVertically(tween(160)) { if (up) -it / 2 else it / 2 } + fadeOut(tween(120)))
            }, label = "weight") { Text("$it", style = MaterialTheme.typography.displayLarge.copy(fontSize = 88.sp, lineHeight = 90.sp)) }
            Text(if (lb) " lb" else " kg", style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant), modifier = Modifier.padding(bottom = 16.dp))
        }
        Spacer(Modifier.height(20.dp))
        Segmented(listOf("kg", "lb"), if (lb) 1 else 0, Modifier.enter(3)) { setLb(it == 1) }
        Spacer(Modifier.height(36.dp))
        Ruler(kg, 30..200, if (lb) Units.FlOz else Units.Ml, set, Modifier.enter(4))
    }
    Bottom("Continue", onClick = next)
}

@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    BoxWithConstraints(modifier.width(180.dp).height(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        val w = maxWidth / options.size
        val x by animateDpAsState(w * selected, spring(.7f, Spring.StiffnessMediumLow), label = "seg")
        Box(Modifier.offset(x = x).width(w).height(48.dp).padding(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface))
        Row {
            options.forEachIndexed { i, o ->
                Surface(selected = selected == i, onClick = { onSelect(i) }, color = Color.Transparent, modifier = Modifier.width(w).height(48.dp)) {
                    Box(contentAlignment = Alignment.Center) { Text(o, style = MaterialTheme.typography.labelLarge.copy(color = if (i == selected) accent else MaterialTheme.colorScheme.onSurfaceVariant)) }
                }
            }
        }
    }
}

@Composable
private fun Ruler(value: Int, range: IntRange, units: Units, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    val pos = remember { Animatable(value.toFloat()) }
    var last by remember { mutableIntStateOf(value) }
    val spacing = 12.dp
    Canvas(modifier.fillMaxWidth().height(90.dp)
        .semantics { contentDescription = "Weight ruler, ${units.weight(value)}" }
        .pointerInput(Unit) {
            detectHorizontalDragGestures(onDragEnd = {
                scope.launch { pos.animateTo(pos.value.roundToInt().toFloat(), spring(.7f, Spring.StiffnessMediumLow)) }
            }) { change, dx ->
                change.consume()
                val v = (pos.value - dx / spacing.toPx()).coerceIn(range.first.toFloat(), range.last.toFloat())
                scope.launch { pos.snapTo(v) }
                val r = v.roundToInt()
                if (r != last) { last = r; onChange(r); haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
            }
        }) {
        val sp = spacing.toPx(); val cx = size.width / 2
        val (major, mid) = if (units == Units.Ml) 10 to 5 else 20 to 10
        for ((kg, mark) in units.rulerMarks(pos.value - cx / sp - 1, pos.value + cx / sp + 1, range)) {
            val x = cx + (kg - pos.value) * sp
            val fade = 1f - (kotlin.math.abs(x - cx) / cx).coerceIn(0f, 1f) * .85f
            val h = when { mark % major == 0 -> 40.dp.toPx(); mark % mid == 0 -> 28.dp.toPx(); else -> 16.dp.toPx() }
            drawLine(muted.copy(alpha = .6f * fade), Offset(x, 0f), Offset(x, h), 2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
            if (mark % major == 0) {
                val t = measurer.measure("$mark", MaterialTheme_label)
                drawText(t, color = muted.copy(alpha = fade), topLeft = Offset(x - t.size.width / 2, 48.dp.toPx()))
            }
        }
        drawLine(accent, Offset(cx, -6.dp.toPx()), Offset(cx, 48.dp.toPx()), 4.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

private val MaterialTheme_label = androidx.compose.ui.text.TextStyle(fontFamily = Outfit, fontSize = 14.sp)

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.MouthfulPage(units: Units, setUnits: (Units) -> Unit, next: () -> Unit) {
    Title("How big is a mouthful?", "So you can log without a measuring cup.")
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Segmented(Units.entries.map { it.label }, units.ordinal, Modifier.enter(1)) { setUnits(Units.entries[it]) }
        val (lead, size) = units.mouthful
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).enter(2), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(lead, style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
            Text(size, style = MaterialTheme.typography.displayLarge.copy(color = MaterialTheme.colorScheme.primary))
        }
        units.guide.forEachIndexed { i, ml ->
            Surface(Modifier.fillMaxWidth().enter(3 + i), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Text(units.format(ml), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("≈ ${mouthfuls(ml)} mouthfuls", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Text("A rough guide. Big gulps are more.", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().enter(6))
    }
    Bottom("Got it", onClick = next)
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.SchedulePage(p: Profile, next: () -> Unit, set: (Profile) -> Unit) {
    Title("When's your day?", "We'll only nudge you while you're awake.")
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScheduleEditor(p, set, enterFrom = 2)
        Box(Modifier.fillMaxWidth().weight(1f).enter(4), contentAlignment = Alignment.Center) {
            Cat(CatAnim.Sleep, Modifier.height(150.dp))
        }
    }
    Bottom("Continue", onClick = next)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditor(p: Profile, set: (Profile) -> Unit, enterFrom: Int? = null) {
    var editing by remember { mutableStateOf<Boolean?>(null) }
    if (enterFrom == null) {
        ScheduleTime("Wake up", p.wake) { editing = true }
        SettingsDivider()
        ScheduleTime("Bedtime", p.sleep, bedtimeNote(p)) { editing = false }
    } else {
        TimeRow("☀️", "Wake up", p.wake, enterFrom) { editing = true }
        TimeRow("🌙", "Bedtime", p.sleep, enterFrom + 1, bedtimeNote(p)) { editing = false }
    }
    if (awakeHours(p) < 8) Text("That's only ${awakeHours(p)} h awake, so reminders stop at ${timeLabel(p.sleep, true)}. Check AM/PM.",
        style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFD9472B)), modifier = Modifier.padding(horizontal = 4.dp))
    editing?.let { wake ->
        TimeDialog(if (wake) "Wake up" else "Bedtime", if (wake) p.wake else p.sleep, { editing = null }) { v ->
            set(if (wake) p.copy(wake = v) else p.copy(sleep = v)); editing = null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(title: String, t: LocalTime, onDismiss: () -> Unit, onSet: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(t.hour, t.minute)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton({ onSet(LocalTime.of(state.hour, state.minute)) }) { Text("Set") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { TimePicker(state) },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
fun TimeRow(icon: String, label: String, t: LocalTime, index: Int? = null, note: String? = null, onClick: () -> Unit) {
    OptionCard(false, onClick, Modifier.fillMaxWidth().then(if (index != null) Modifier.enter(index) else Modifier)) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 26.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium)
            }
            Text(timeLabel(t), style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.primary))
            Text("  ›", style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.GoalPage(p: Profile, next: () -> Unit, set: (Int) -> Unit) {
    val shown = remember { Animatable(0f) }
    var burst by remember { mutableIntStateOf(0) }
    var jumping by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(350)
        shown.animateTo(p.goalMl.toFloat(), tween(1400, easing = FastOutSlowInEasing))
        burst++; jumping = true
    }
    LaunchedEffect(p.goalMl) { if (burst > 0) shown.animateTo(p.goalMl.toFloat(), spring(.8f, Spring.StiffnessMedium)) }
    Title("Your daily goal", "Based on ${p.weightUnit.weight(p.weightKg)} · ${p.activity.label.lowercase()} · ${p.climate.label.lowercase()} weather")
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.Bottom) {
            VesselArt(p.buddy, if (burst > 0) 1f else shown.value / p.goalMl, Modifier.sizeIn(maxWidth = 180.dp, maxHeight = 220.dp), slosh = burst)
            Cat(if (jumping) CatAnim.Jump else CatAnim.Idle, Modifier.height(120.dp).offset(x = (-8).dp), replayKey = burst) { jumping = false }
        }
        Burst(burst, listOf(p.buddy.accent, p.buddy.liquid, Color(0xFFFFC44D), Color(0xFF7FD3F7)), Modifier.fillMaxSize())
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Stepper(-1, "Decrease goal") { set(p.units.stepGoal(p.goalMl, it)) }
        Column(Modifier.width(200.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(p.units.amount(shown.value.roundToInt()), style = MaterialTheme.typography.displayLarge)
            Text("${p.units.label} a day", style = MaterialTheme.typography.bodyLarge)
        }
        Stepper(1, "Increase goal") { set(p.units.stepGoal(p.goalMl, it)) }
    }
    Text("You can change this any time.", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Bottom("Sounds good", onClick = next)
}

@Composable
fun Stepper(direction: Int, desc: String, onStep: (Int) -> Unit) {
    VelocityTiltBox(
        onDragStep = onStep,
        onClick = { onStep(direction) },
        modifier = Modifier.size(56.dp).semantics { contentDescription = desc },
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(contentAlignment = Alignment.Center) { Text(if (direction < 0) "−" else "+", style = MaterialTheme.typography.headlineLarge) }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.RemindersPage(p: Profile, done: (Boolean) -> Unit) {
    var waking by remember { mutableStateOf(false) }
    var granted by remember { mutableStateOf<Boolean?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok; waking = true }
    Title("Want a gentle nudge?", "${p.buddy.cat} checks in only if you’re behind pace between ${timeLabel(p.wake, true)} and ${timeLabel(p.sleep, true)}, and waits at least 2 hours after a drink.")
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Cat(if (waking) CatAnim.Wake else CatAnim.Sleep, Modifier.height(200.dp).enter(2)) { if (waking) done(granted == true) }
    }
    Bottom("Turn on reminders", enabled = !waking) { ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
    TextButton({ done(false) }, Modifier.fillMaxWidth().height(48.dp).padding(bottom = 8.dp), enabled = !waking) {
        Text("Not now", style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.ReadyPage(p: Profile, start: () -> Unit) {
    var burst by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { delay(300); burst = 1 }
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Cat(CatAnim.Jump, Modifier.height(190.dp), replayKey = burst)
            Spacer(Modifier.height(24.dp))
            Text("You're all set!", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.enter(1))
            Spacer(Modifier.height(8.dp))
            Text("${p.buddy.cat} is waiting with an empty ${p.buddy.title.substringBefore(" of").lowercase()}.\nLet's fill it to ${p.units.format(p.goalMl)} today.",
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.enter(2))
        }
        Burst(burst, listOf(p.buddy.accent, Color(0xFFFFC44D), Color(0xFF7FD3F7), Color(0xFFE35D8F)), Modifier.fillMaxSize())
    }
    Bottom("Start sipping", onClick = start)
}
