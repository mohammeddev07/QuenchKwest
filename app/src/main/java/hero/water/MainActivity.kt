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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextAlign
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
    override fun onStart() { super.onStart(); Sync.start(this); Health.catchUp(this); Watch.catchUp(this) }
    override fun onStop() { super.onStop(); Sync.stop() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        val store = Store(this)
        setContent {
            var profile by remember { mutableStateOf(if (store.onboarded) store.profile() else null) }
            val synced = Sync.version.intValue
            LaunchedEffect(synced) { if (synced > 0 && store.onboarded) profile = store.profile() }
            fun update(p: Profile) {
                store.save(p)
                val today = LocalDate.now()
                if (p.goalMl != profile?.goalMl && store.today().isNotEmpty()) store.putDay(today, store.rawDay(today).first, p.goalMl)
                profile = p
            }
            val dark = profile?.dark ?: false
            val reducedMotion = remember {
                android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            }
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
            }
            CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
                InkRevealHost(dark, onToggle = { nextDark -> profile?.let { update(it.copy(dark = nextDark)) } }) { toggleTheme ->
                    HeroTheme(profile?.buddy ?: Buddy.Water, dark) {
                        Surface(color = MaterialTheme.colorScheme.background) {
                            AnimatedContent(profile, transitionSpec = {
                                (fadeIn(tween(500, 200)) + scaleIn(tween(500, 200), .94f)) togetherWith fadeOut(tween(250))
                            }, contentKey = { it == null }, label = "root") { p ->
                                if (p == null) Onboarding(onDone = ::update, onRestored = { if (store.onboarded) profile = store.profile() })
                                else Home(p, store, ::update, toggleTheme)
                            }
                        }
                    }
                }
            }
        }
    }
}


val Cream = Color(0xFFFFF7EC)
val Ink = Color(0xFF1E2A3B)
val Muted = Color(0xFF525F73)
val Line = Color(0xFFEADFCF)

val NightBg = Color(0xFF12161F)
val NightSurface = Color(0xFF1B2230)
val NightSurfaceVariant = Color(0xFF252E40)
val NightInk = Color(0xFFF5EFE6)
val NightMuted = Color(0xFF9AA5B8)
val NightLine = Color(0xFF2E384B)

val LocalDarkTheme = compositionLocalOf { false }
val LocalReducedMotion = compositionLocalOf { false }

private fun outfit(w: Int) = Font(hero.water.shared.R.font.outfit, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Outfit = FontFamily(outfit(400), outfit(500), outfit(600), outfit(700), outfit(800))

@Composable
fun HeroTheme(buddy: Buddy, dark: Boolean = LocalDarkTheme.current, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val reducedMotion = remember {
        android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val onSurface = if (dark) NightInk else Ink
    val muted = if (dark) NightMuted else Muted
    val t = TextStyle(fontFamily = Outfit, color = onSurface)
    val colors = if (dark) darkColorScheme(
        primary = when (buddy) {
            Buddy.Water -> Color(0xFF6BB8FF)
            Buddy.Milk -> Color(0xFF93B4E8)
            Buddy.Coffee -> Color(0xFFE29D67)
            Buddy.Cola -> Color(0xFFFF7A61)
        },
        onPrimary = when (buddy) {
            Buddy.Water -> Color(0xFF0A1F38)
            Buddy.Milk -> Color(0xFF0F1D33)
            Buddy.Coffee -> Color(0xFF2C1506)
            Buddy.Cola -> Color(0xFF330C06)
        },
        inversePrimary = when (buddy) {
            Buddy.Water -> Color(0xFF1161B5)
            Buddy.Milk -> Color(0xFF435F90)
            Buddy.Coffee -> Color(0xFF85491F)
            Buddy.Cola -> Color(0xFFAD3420)
        },
        secondaryContainer = NightLine, background = NightBg, surface = NightSurface,
        onSurface = NightInk, onBackground = NightInk, onSurfaceVariant = NightMuted,
        surfaceVariant = NightSurfaceVariant, outline = NightLine,
        inverseSurface = Color(0xFFF5EFE6), inverseOnSurface = Ink,
    ) else lightColorScheme(
        primary = when (buddy) {
            Buddy.Water -> Color(0xFF1161B5)
            Buddy.Milk -> Color(0xFF435F90)
            Buddy.Coffee -> Color(0xFF85491F)
            Buddy.Cola -> Color(0xFFAD3420)
        },
        onPrimary = Color.White, inversePrimary = Color(0xFFACD9FF),
        secondaryContainer = Line, background = Cream, surface = Color.White,
        onSurface = Ink, onBackground = Ink, onSurfaceVariant = Muted,
        surfaceVariant = Color(0xFFF6EEE2), outline = Line,
        inverseSurface = Ink, inverseOnSurface = Color.White,
    )
    CompositionLocalProvider(LocalDarkTheme provides dark, LocalReducedMotion provides reducedMotion) {
        MaterialTheme(
            colorScheme = colors,
            typography = Typography(
                displayLarge = t.copy(fontSize = 64.sp, fontWeight = FontWeight(800), letterSpacing = (-1.5).sp, lineHeight = 66.sp),
                headlineLarge = t.copy(fontSize = 32.sp, fontWeight = FontWeight(700), letterSpacing = (-.5).sp, lineHeight = 38.sp),
                titleLarge = t.copy(fontSize = 22.sp, fontWeight = FontWeight(700), lineHeight = 28.sp),
                titleMedium = t.copy(fontSize = 17.sp, fontWeight = FontWeight(600), lineHeight = 22.sp),
                bodyLarge = t.copy(fontSize = 17.sp, fontWeight = FontWeight(400), lineHeight = 24.sp, color = muted),
                bodyMedium = t.copy(fontSize = 15.sp, fontWeight = FontWeight(400), lineHeight = 21.sp, color = muted),
                labelLarge = t.copy(fontSize = 17.sp, fontWeight = FontWeight(700), color = Color.Unspecified),
                labelMedium = t.copy(fontSize = 13.sp, fontWeight = FontWeight(600), letterSpacing = .4.sp),
            ),
            content = content,
        )
    }
}


fun Modifier.enter(index: Int): Modifier = composed {
    if (LocalReducedMotion.current) return@composed this
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(80L + index * 70L); a.animateTo(1f, spring(.8f, Spring.StiffnessLow)) }
    graphicsLayer { alpha = a.value.coerceIn(0f, 1f); translationY = (1 - a.value) * 24.dp.toPx() }
}

@Composable
fun rememberSquish(): Pair<MutableInteractionSource, Float> {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) .95f else 1f, spring(.5f, Spring.StiffnessMedium), label = "squish")
    return src to s
}

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    MagneticButton(text = text, modifier = modifier, enabled = enabled, onClick = onClick)
}

@Composable
fun OptionCard(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val (src, s) = rememberSquish()
    val accent = MaterialTheme.colorScheme.primary
    val haptic = LocalHapticFeedback.current
    val dark = LocalDarkTheme.current
    Surface(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick); onClick() },
        modifier = modifier.scale(s), interactionSource = src, shape = RoundedCornerShape(24.dp),
        color = if (selected) accent.copy(alpha = if (dark) .16f else .08f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) accent else MaterialTheme.colorScheme.outline),
        shadowElevation = if (selected || dark) 0.dp else 1.dp,
    ) { content() }
}
