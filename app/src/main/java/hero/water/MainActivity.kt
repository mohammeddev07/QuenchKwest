package hero.water

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    // Sync only while the app is on screen; the first pass on each start catches up on anything missed.
    override fun onStart() { super.onStart(); Sync.start(this); Health.catchUp(this) }
    override fun onStop() { super.onStop(); Sync.stop() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always light, so ask for dark bar icons even when the phone is in dark mode.
        val bars = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        val store = Store(this)
        setContent {
            var profile by remember { mutableStateOf(if (store.onboarded) store.profile() else null) }
            val synced = Sync.version.intValue
            LaunchedEffect(synced) { if (synced > 0 && store.onboarded) profile = store.profile() } // settings changed on another device
            // Wake/bedtime changes need no reschedule: the receiver reads the profile each time it fires.
            fun update(p: Profile) {
                store.save(p)
                // Today follows a new goal straight away; earlier days keep the goal they had.
                val today = LocalDate.now()
                if (p.goalMl != profile?.goalMl && store.today().isNotEmpty()) store.putDay(today, store.rawDay(today).first, p.goalMl)
                if (p.reminders != profile?.reminders) Reminder.schedule(this@MainActivity, p.reminders)
                profile = p
            }
            HeroTheme(profile?.buddy ?: Buddy.Water) {
                Surface(color = Cream) {
                    AnimatedContent(profile, transitionSpec = {
                        (fadeIn(tween(500, 200)) + scaleIn(tween(500, 200), .94f)) togetherWith fadeOut(tween(250))
                    }, contentKey = { it == null }, label = "root") { p ->
                        if (p == null) Onboarding(::update) else Home(p, store, ::update)
                    }
                }
            }
        }
    }
}

// ---------- Design tokens ----------

val Cream = Color(0xFFFFF7EC)
val Ink = Color(0xFF1E2A3B)
val Muted = Color(0xFF6B7589)
val Line = Color(0xFFEADFCF)

private fun outfit(w: Int) = Font(R.font.outfit, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Outfit = FontFamily(outfit(400), outfit(500), outfit(600), outfit(700), outfit(800))

@Composable
fun HeroTheme(buddy: Buddy, content: @Composable () -> Unit) {
    val t = TextStyle(fontFamily = Outfit, color = Ink)
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = buddy.accent, onPrimary = Color.White, inversePrimary = androidx.compose.ui.graphics.lerp(buddy.accent, Color.White, .45f),
            secondaryContainer = Line, background = Cream, surface = Color.White,
            onSurface = Ink, onBackground = Ink, surfaceVariant = Color(0xFFF6EEE2), outline = Line,
        ),
        typography = Typography(
            displayLarge = t.copy(fontSize = 64.sp, fontWeight = FontWeight(800), letterSpacing = (-1.5).sp, lineHeight = 66.sp),
            headlineLarge = t.copy(fontSize = 32.sp, fontWeight = FontWeight(700), letterSpacing = (-.5).sp, lineHeight = 38.sp),
            titleLarge = t.copy(fontSize = 22.sp, fontWeight = FontWeight(700), lineHeight = 28.sp),
            titleMedium = t.copy(fontSize = 17.sp, fontWeight = FontWeight(600), lineHeight = 22.sp),
            bodyLarge = t.copy(fontSize = 17.sp, fontWeight = FontWeight(400), lineHeight = 24.sp, color = Muted),
            bodyMedium = t.copy(fontSize = 15.sp, fontWeight = FontWeight(400), lineHeight = 21.sp, color = Muted),
            labelLarge = t.copy(fontSize = 17.sp, fontWeight = FontWeight(700), color = Color.Unspecified),
            labelMedium = t.copy(fontSize = 13.sp, fontWeight = FontWeight(600), letterSpacing = .4.sp),
        ),
        content = content,
    )
}

// ---------- Shared components ----------

/** Staggered entrance: fades and rises in [index] * 70 ms after first composition. */
fun Modifier.enter(index: Int): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(80L + index * 70L); a.animateTo(1f, spring(.8f, Spring.StiffnessLow)) }
    graphicsLayer { alpha = a.value.coerceIn(0f, 1f); translationY = (1 - a.value) * 24.dp.toPx() }
}

/** Press-squish: the element shrinks a touch while held, springs back on release. */
@Composable
fun rememberSquish(): Pair<MutableInteractionSource, Float> {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) .95f else 1f, spring(.5f, Spring.StiffnessMedium), label = "squish")
    return src to s
}

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val (src, s) = rememberSquish()
    val haptic = LocalHapticFeedback.current
    Button(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); onClick() },
        modifier.fillMaxWidth().height(60.dp).scale(s), enabled = enabled, interactionSource = src,
        shape = RoundedCornerShape(30.dp), contentPadding = PaddingValues(horizontal = 24.dp),
        colors = ButtonDefaults.buttonColors(disabledContainerColor = Line, disabledContentColor = Muted),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** A selectable card: tinted and outlined in the accent colour when selected. */
@Composable
fun OptionCard(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val (src, s) = rememberSquish()
    val accent = MaterialTheme.colorScheme.primary
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick); onClick() },
        modifier = modifier.scale(s), interactionSource = src, shape = RoundedCornerShape(24.dp),
        color = if (selected) accent.copy(alpha = .08f) else Color.White,
        border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) accent else Line),
        shadowElevation = if (selected) 0.dp else 1.dp,
    ) { content() }
}
