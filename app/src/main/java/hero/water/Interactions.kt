package hero.water

import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import kotlinx.coroutines.Job
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun magneticOffset(pointer: Offset, size: IntSize, maxPx: Float): Offset {
    if (size.width <= 0 || size.height <= 0) return Offset.Zero
    val nx = ((pointer.x / size.width) * 2f - 1f).coerceIn(-1f, 1f)
    val ny = ((pointer.y / size.height) * 2f - 1f).coerceIn(-1f, 1f)
    return Offset(nx * maxPx, ny * maxPx * 0.65f)
}

internal fun velocitySpinDegrees(velocityPxPerSec: Float): Float =
    (velocityPxPerSec * 0.022f).coerceIn(-42f, 42f)

@Composable
private fun Modifier.buttonAccess(enabled: Boolean, shape: Shape, onTap: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    return semantics(mergeDescendants = true) {
        role = Role.Button
        if (!enabled) disabled()
        onClick { if (enabled) onTap(); enabled }
    }.onKeyEvent {
        val activates = it.key == Key.Enter || it.key == Key.NumPadEnter || it.key == Key.DirectionCenter || it.key == Key.Spacebar
        if (enabled && activates && it.type == KeyEventType.KeyUp) onTap()
        enabled && activates
    }.focusable(enabled, source)
        .then(if (focused) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, shape) else Modifier)
}

@Composable
fun MagneticButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onDragStep: ((Int) -> Unit)? = null,
    onClick: () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val maxLeanPx = with(density) { 7.dp.toPx() }
    val stepPx = with(density) { 32.dp.toPx() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var leanTarget by remember { mutableStateOf(Offset.Zero) }
    var pressed by remember { mutableStateOf(false) }
    var spinTarget by remember { mutableFloatStateOf(0f) }
    var tiltYTarget by remember { mutableFloatStateOf(0f) }
    val currentClick by rememberUpdatedState(onClick)
    val currentDragStep by rememberUpdatedState(onDragStep)

    val animOuterX by animateFloatAsState(if (reducedMotion) 0f else leanTarget.x, spring(0.55f, Spring.StiffnessMediumLow), label = "magOuterX")
    val animOuterY by animateFloatAsState(if (reducedMotion) 0f else leanTarget.y, spring(0.55f, Spring.StiffnessMediumLow), label = "magOuterY")
    val animLabelX by animateFloatAsState(if (reducedMotion) 0f else leanTarget.x * 0.85f, spring(0.45f, Spring.StiffnessMediumLow), label = "magLabelX")
    val animLabelY by animateFloatAsState(if (reducedMotion) 0f else leanTarget.y * 0.85f, spring(0.45f, Spring.StiffnessMediumLow), label = "magLabelY")
    val animScale by animateFloatAsState(if (pressed && !reducedMotion) 0.95f else 1f, spring(0.5f, Spring.StiffnessMedium), label = "magScale")
    val animSpin by animateFloatAsState(if (reducedMotion) 0f else spinTarget, spring(0.45f, Spring.StiffnessMediumLow), label = "velSpin")
    val animTiltY by animateFloatAsState(if (reducedMotion) 0f else tiltYTarget, spring(0.5f, Spring.StiffnessMediumLow), label = "velTiltY")
    val outerX = if (reducedMotion) 0f else animOuterX
    val outerY = if (reducedMotion) 0f else animOuterY
    val labelX = if (reducedMotion) 0f else animLabelX
    val labelY = if (reducedMotion) 0f else animLabelY
    val scale = if (reducedMotion) 1f else animScale
    val spin = if (reducedMotion) 0f else animSpin
    val tiltY = if (reducedMotion) 0f else animTiltY

    Box(
        modifier
            .onSizeChanged { size = it }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        when (event.type) {
                            PointerEventType.Move -> {
                                val p = event.changes.firstOrNull()?.position ?: continue
                                leanTarget = magneticOffset(p, size, maxLeanPx)
                            }
                            PointerEventType.Exit -> if (!pressed) leanTarget = Offset.Zero
                            else -> {}
                        }
                    }
                }
            }
            .pointerInput(enabled, onDragStep != null) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    leanTarget = magneticOffset(down.position, size, maxLeanPx)
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var dragged = false
                    var dragAccum = 0f
                    var totalDx = 0f
                    var totalDy = 0f
                    var prev = down.position
                    val slop = viewConfiguration.touchSlop
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            pressed = false
                            leanTarget = Offset.Zero
                            spinTarget = 0f
                            tiltYTarget = 0f
                            if (!dragged) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                currentClick()
                            }
                            break
                        }
                        val delta = change.position - prev
                        prev = change.position
                        totalDx += delta.x
                        totalDy += delta.y
                        tracker.addPosition(change.uptimeMillis, change.position)
                        leanTarget = magneticOffset(change.position, size, maxLeanPx)
                        if (!dragged && hypot(totalDx, totalDy) > slop) {
                            dragged = true
                        }
                        if (dragged) {
                            change.consume()
                            val vel = tracker.calculateVelocity()
                            spinTarget += (delta.x * 0.25f) + velocitySpinDegrees(vel.x) * 0.18f
                            spinTarget = spinTarget.coerceIn(-48f, 48f)
                            tiltYTarget = (vel.x * 0.012f).coerceIn(-18f, 18f)
                            currentDragStep?.let { step ->
                                dragAccum += delta.x
                                while (dragAccum >= stepPx) {
                                    dragAccum -= stepPx
                                    step(1)
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                }
                                while (dragAccum <= -stepPx) {
                                    dragAccum += stepPx
                                    step(-1)
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                }
                            }
                        }
                    }
                }
            }
            .graphicsLayer {
                translationX = outerX
                translationY = outerY
                scaleX = scale
                scaleY = scale
                rotationZ = spin
                rotationY = tiltY
                cameraDistance = 12f * density.density
            }
            .buttonAccess(enabled, RoundedCornerShape(30.dp)) { currentClick() },
    ) {
        val bg = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        val fg = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(bg)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                color = fg,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.graphicsLayer {
                    translationX = labelX
                    translationY = labelY
                },
            )
        }
    }
}

enum class ProgressButtonPhase { Idle, Filling, BlueDone }

private val ProgressBlue = Color(0xFF1E88E5)
private val ProgressBlueBright = Color(0xFF42A5F5)

@Composable
fun ProgressMorphButton(
    text: String,
    doneText: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean? = null,
    onDragStep: ((Int) -> Unit)? = null,
    onClick: () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val maxLeanPx = with(density) { 7.dp.toPx() }
    val stepPx = with(density) { 32.dp.toPx() }

    var phase by remember { mutableStateOf(ProgressButtonPhase.Idle) }
    val barProgress = remember { Animatable(0f) }
    var animation by remember { mutableStateOf<Job?>(null) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var leanTarget by remember { mutableStateOf(Offset.Zero) }
    var pressed by remember { mutableStateOf(false) }
    var spinTarget by remember { mutableFloatStateOf(0f) }
    var tiltYTarget by remember { mutableFloatStateOf(0f) }
    val currentClick by rememberUpdatedState(onClick)
    val currentDragStep by rememberUpdatedState(onDragStep)

    LaunchedEffect(busy, reducedMotion) {
        if (busy == null) return@LaunchedEffect
        if (busy) {
            phase = ProgressButtonPhase.Filling
            if (reducedMotion) {
                barProgress.snapTo(1f)
            } else {
                barProgress.snapTo(0.08f)
                barProgress.animateTo(0.86f, tween(1600, easing = CubicBezierEasing(0.15f, 0.85f, 0.3f, 1f)))
            }
        } else if (phase == ProgressButtonPhase.Filling) {
            if (reducedMotion) {
                barProgress.snapTo(1f)
            } else {
                barProgress.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
            }
            phase = ProgressButtonPhase.BlueDone
            delay(650)
            phase = ProgressButtonPhase.Idle
            barProgress.snapTo(0f)
        }
    }

    fun triggerLocal() {
        if (busy != null) {
            currentClick()
            return
        }
        currentClick()
        animation?.cancel()
        animation = scope.launch {
            if (reducedMotion) {
                phase = ProgressButtonPhase.BlueDone
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                delay(520)
                phase = ProgressButtonPhase.Idle
            } else {
                phase = ProgressButtonPhase.Filling
                barProgress.snapTo(0f)
                barProgress.animateTo(1f, tween(380, easing = CubicBezierEasing(0.22f, 0.9f, 0.35f, 1f)))
                phase = ProgressButtonPhase.BlueDone
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                delay(520)
                phase = ProgressButtonPhase.Idle
                barProgress.snapTo(0f)
            }
        }
    }

    val animOuterX by animateFloatAsState(if (reducedMotion) 0f else leanTarget.x, spring(0.55f, Spring.StiffnessMediumLow), label = "pMagX")
    val animOuterY by animateFloatAsState(if (reducedMotion) 0f else leanTarget.y, spring(0.55f, Spring.StiffnessMediumLow), label = "pMagY")
    val animLabelX by animateFloatAsState(if (reducedMotion) 0f else leanTarget.x * 0.85f, spring(0.45f, Spring.StiffnessMediumLow), label = "pLabX")
    val animLabelY by animateFloatAsState(if (reducedMotion) 0f else leanTarget.y * 0.85f, spring(0.45f, Spring.StiffnessMediumLow), label = "pLabY")
    val animScale by animateFloatAsState(if (pressed && !reducedMotion) 0.95f else 1f, spring(0.5f, Spring.StiffnessMedium), label = "pScale")
    val animSpin by animateFloatAsState(if (reducedMotion) 0f else spinTarget, spring(0.45f, Spring.StiffnessMediumLow), label = "pSpin")
    val animTiltY by animateFloatAsState(if (reducedMotion) 0f else tiltYTarget, spring(0.5f, Spring.StiffnessMediumLow), label = "pTilt")
    val outerX = if (reducedMotion) 0f else animOuterX
    val outerY = if (reducedMotion) 0f else animOuterY
    val labelX = if (reducedMotion) 0f else animLabelX
    val labelY = if (reducedMotion) 0f else animLabelY
    val scale = if (reducedMotion) 1f else animScale
    val spin = if (reducedMotion) 0f else animSpin
    val tiltY = if (reducedMotion) 0f else animTiltY

    val animatedBarHeight by animateDpAsState(
        when (phase) {
            ProgressButtonPhase.Idle -> 60.dp
            ProgressButtonPhase.Filling -> if (reducedMotion) 60.dp else 22.dp
            ProgressButtonPhase.BlueDone -> 60.dp
        },
        spring(0.65f, Spring.StiffnessMediumLow),
        label = "morphH",
    )
    val barHeight = if (reducedMotion) 60.dp else animatedBarHeight
    val targetContainerColor = when {
        !enabled && phase == ProgressButtonPhase.Idle -> MaterialTheme.colorScheme.outline
        phase == ProgressButtonPhase.Filling -> MaterialTheme.colorScheme.surfaceVariant
        phase == ProgressButtonPhase.BlueDone -> ProgressBlue
        else -> MaterialTheme.colorScheme.primary
    }
    val animatedContainerColor by animateColorAsState(targetContainerColor, tween(260), label = "morphCol")
    val containerColor = if (reducedMotion) targetContainerColor else animatedContainerColor
    val labelColor = when {
        !enabled && phase == ProgressButtonPhase.Idle -> MaterialTheme.colorScheme.onSurfaceVariant
        phase == ProgressButtonPhase.BlueDone -> Color.White
        else -> MaterialTheme.colorScheme.onPrimary
    }

    Box(
        modifier
            .heightIn(min = 60.dp)
            .onSizeChanged { size = it }
            .pointerInput(enabled, phase == ProgressButtonPhase.Idle) {
                if (!enabled) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        when (event.type) {
                            PointerEventType.Move -> {
                                val p = event.changes.firstOrNull()?.position ?: continue
                                leanTarget = magneticOffset(p, size, maxLeanPx)
                            }
                            PointerEventType.Exit -> if (!pressed) leanTarget = Offset.Zero
                            else -> {}
                        }
                    }
                }
            }
            .pointerInput(enabled, onDragStep != null) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    leanTarget = magneticOffset(down.position, size, maxLeanPx)
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var dragged = false
                    var dragAccum = 0f
                    var totalDx = 0f
                    var totalDy = 0f
                    var prev = down.position
                    val slop = viewConfiguration.touchSlop
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            pressed = false
                            leanTarget = Offset.Zero
                            spinTarget = 0f
                            tiltYTarget = 0f
                            if (!dragged) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                triggerLocal()
                            }
                            break
                        }
                        val delta = change.position - prev
                        prev = change.position
                        totalDx += delta.x
                        totalDy += delta.y
                        tracker.addPosition(change.uptimeMillis, change.position)
                        leanTarget = magneticOffset(change.position, size, maxLeanPx)
                        if (!dragged && hypot(totalDx, totalDy) > slop) {
                            dragged = true
                        }
                        if (dragged) {
                            change.consume()
                            val vel = tracker.calculateVelocity()
                            spinTarget = (spinTarget + delta.x * 0.25f + velocitySpinDegrees(vel.x) * 0.18f).coerceIn(-48f, 48f)
                            tiltYTarget = (vel.x * 0.012f).coerceIn(-18f, 18f)
                            currentDragStep?.let { step ->
                                dragAccum += delta.x
                                while (dragAccum >= stepPx) {
                                    dragAccum -= stepPx
                                    step(1)
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                }
                                while (dragAccum <= -stepPx) {
                                    dragAccum += stepPx
                                    step(-1)
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                }
                            }
                        }
                    }
                }
            }
            .graphicsLayer {
                translationX = outerX
                translationY = outerY
                scaleX = scale
                scaleY = scale
                rotationZ = spin
                rotationY = tiltY
                cameraDistance = 12f * density.density
            }
            .buttonAccess(enabled, RoundedCornerShape(30.dp), ::triggerLocal),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(30.dp))
                .background(containerColor),
            contentAlignment = Alignment.Center,
        ) {
            if (phase == ProgressButtonPhase.Filling) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(barProgress.value.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(30.dp))
                        .background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary, ProgressBlueBright))),
                )
            } else if (phase == ProgressButtonPhase.BlueDone) {
                Row(
                    Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CheckmarkDraw(visible = true, color = labelColor, modifier = Modifier.size(20.dp), strokeWidth = 2.2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(doneText, color = labelColor, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Text(
                    text,
                    color = labelColor,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .graphicsLayer {
                            translationX = labelX
                            translationY = labelY
                        },
                )
            }
        }
    }
}

@Composable
fun SkeletonHandoff(
    ready: Boolean,
    modifier: Modifier = Modifier,
    skeleton: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    if (LocalReducedMotion.current) {
        Box(modifier) {
            if (ready) content() else skeleton()
        }
        return
    }
    val handoff = remember { Animatable(if (ready) 1f else 0f) }
    LaunchedEffect(ready) {
        if (ready) {
            if (handoff.value < 1f) {
                handoff.animateTo(1f, tween(520, easing = CubicBezierEasing(0.22f, 0.9f, 0.36f, 1f)))
            }
        } else {
            handoff.snapTo(0f)
        }
    }
    val t = rememberInfiniteTransition(label = "skelSweep")
    val shimmer by t.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer",
    )
    val dark = LocalDarkTheme.current
    val base = if (dark) Color(0xFF252E40) else Color(0xFFEDE4D7)
    val glow = if (dark) Color(0xFF425372) else Color(0xFFFFFCF7)
    val progress = handoff.value

    Box(modifier) {
        if (progress < 1f) {
            Box(
                Modifier.drawWithContent {
                    val splitX = size.width * progress
                    clipRect(left = splitX) {
                        this@drawWithContent.drawContent()
                        val bandW = size.width * 0.45f
                        val cx = if (progress > 0f) splitX else size.width * shimmer
                        drawRect(
                            Brush.linearGradient(
                                colors = listOf(Color.Transparent, glow.copy(alpha = 0.65f), Color.Transparent),
                                start = Offset(cx - bandW, 0f),
                                end = Offset(cx + bandW, size.height),
                            ),
                        )
                    }
                },
            ) {
                skeleton()
            }
        }
        if (progress > 0f) {
            Box(
                Modifier.drawWithContent {
                    val splitX = size.width * progress
                    if (progress >= 0.999f) {
                        drawContent()
                    } else {
                        clipRect(right = splitX) {
                            this@drawWithContent.drawContent()
                        }
                        val bandW = size.width * 0.22f
                        drawRect(
                            Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, glow.copy(alpha = 0.85f * (1f - progress)), Color.Transparent),
                                startX = splitX - bandW,
                                endX = splitX + bandW,
                            ),
                        )
                    }
                },
            ) {
                content()
            }
        }
    }
}

@Composable
fun SkeletonBar(modifier: Modifier = Modifier) {
    val dark = LocalDarkTheme.current
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (dark) Color(0xFF252E40) else Color(0xFFEDE4D7)),
    )
}

@Composable
fun VelocityTiltBox(
    onDragStep: (Int) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val stepPx = with(density) { 28.dp.toPx() }
    var spinTarget by remember { mutableFloatStateOf(0f) }
    var pressed by remember { mutableStateOf(false) }
    val currentClick by rememberUpdatedState(onClick)
    val currentStep by rememberUpdatedState(onDragStep)
    val animSpin by animateFloatAsState(if (reducedMotion) 0f else spinTarget, spring(0.42f, Spring.StiffnessMediumLow), label = "vtSpin")
    val animScale by animateFloatAsState(if (pressed && !reducedMotion) 0.94f else 1f, spring(0.5f, Spring.StiffnessMedium), label = "vtScale")
    val spin = if (reducedMotion) 0f else animSpin
    val scale = if (reducedMotion) 1f else animScale

    Box(
        modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var dragged = false
                    var dragAccum = 0f
                    var totalDx = 0f
                    var totalDy = 0f
                    var prev = down.position
                    val slop = viewConfiguration.touchSlop
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            pressed = false
                            spinTarget = 0f
                            if (!dragged) {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                currentClick()
                            }
                            break
                        }
                        val delta = change.position - prev
                        prev = change.position
                        totalDx += delta.x
                        totalDy += delta.y
                        tracker.addPosition(change.uptimeMillis, change.position)
                        if (!dragged && hypot(totalDx, totalDy) > slop) dragged = true
                        if (dragged) {
                            change.consume()
                            val vel = tracker.calculateVelocity()
                            spinTarget = (spinTarget + delta.x * 0.35f + velocitySpinDegrees(vel.x) * 0.25f).coerceIn(-60f, 60f)
                            dragAccum += delta.x
                            while (dragAccum >= stepPx) {
                                dragAccum -= stepPx
                                currentStep(1)
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            }
                            while (dragAccum <= -stepPx) {
                                dragAccum += stepPx
                                currentStep(-1)
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            }
                        }
                    }
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = spin
            }
            .buttonAccess(true, CircleShape) { currentClick() },
        content = content,
    )
}
