package hero.water

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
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

internal fun liquidSloshWaveY(
    xFraction: Float,
    surfaceY: Float,
    tiltPx: Float,
    amplitudePx: Float,
    phase: Float,
): Float = surfaceY + (xFraction - 0.5f) * tiltPx + sin(phase + xFraction * 2f * PI.toFloat() * 1.35f) * amplitudePx

internal fun originTransform(anchor: Rect, menuSize: IntSize, screenSize: IntSize): Pair<IntOffset, TransformOrigin> {
    val w = menuSize.width.coerceAtLeast(1)
    val h = menuSize.height.coerceAtLeast(1)
    val sw = screenSize.width.coerceAtLeast(w)
    val sh = screenSize.height.coerceAtLeast(h)
    val spaceAbove = anchor.top
    val spaceBelow = sh - anchor.bottom
    val openAbove = spaceAbove >= h || spaceAbove > spaceBelow
    val rawY = if (openAbove) (anchor.top - h - 12f) else (anchor.bottom + 12f)
    val y = rawY.roundToInt().coerceIn(16, (sh - h - 16).coerceAtLeast(16))
    val rawX = anchor.center.x - w / 2f
    val x = rawX.roundToInt().coerceIn(16, (sw - w - 16).coerceAtLeast(16))
    val pivotX = ((anchor.center.x - x) / w.toFloat()).coerceIn(0.08f, 0.92f)
    val pivotY = if (openAbove) 1f else 0f
    return IntOffset(x, y) to TransformOrigin(pivotX, pivotY)
}

@Composable
fun MagneticButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onDragStep: ((Int) -> Unit)? = null,
    onClick: () -> Unit,
) {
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

    val outerX by animateFloatAsState(leanTarget.x, spring(0.55f, Spring.StiffnessMediumLow), label = "magOuterX")
    val outerY by animateFloatAsState(leanTarget.y, spring(0.55f, Spring.StiffnessMediumLow), label = "magOuterY")
    val labelX by animateFloatAsState(leanTarget.x * 0.85f, spring(0.45f, Spring.StiffnessMediumLow), label = "magLabelX")
    val labelY by animateFloatAsState(leanTarget.y * 0.85f, spring(0.45f, Spring.StiffnessMediumLow), label = "magLabelY")
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(0.5f, Spring.StiffnessMedium), label = "magScale")
    val spin by animateFloatAsState(spinTarget, spring(0.45f, Spring.StiffnessMediumLow), label = "velSpin")
    val tiltY by animateFloatAsState(tiltYTarget, spring(0.5f, Spring.StiffnessMediumLow), label = "velTiltY")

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
            },
    ) {
        val bg = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        val fg = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(bg)
                .semantics { role = Role.Button }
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
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val maxLeanPx = with(density) { 7.dp.toPx() }
    val stepPx = with(density) { 32.dp.toPx() }

    var phase by remember { mutableStateOf(ProgressButtonPhase.Idle) }
    val barProgress = remember { Animatable(0f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var leanTarget by remember { mutableStateOf(Offset.Zero) }
    var pressed by remember { mutableStateOf(false) }
    var spinTarget by remember { mutableFloatStateOf(0f) }
    var tiltYTarget by remember { mutableFloatStateOf(0f) }
    val currentClick by rememberUpdatedState(onClick)
    val currentDragStep by rememberUpdatedState(onDragStep)

    LaunchedEffect(busy) {
        if (busy == null) return@LaunchedEffect
        if (busy) {
            phase = ProgressButtonPhase.Filling
            barProgress.snapTo(0.08f)
            barProgress.animateTo(0.86f, tween(1600, easing = CubicBezierEasing(0.15f, 0.85f, 0.3f, 1f)))
        } else if (phase == ProgressButtonPhase.Filling) {
            barProgress.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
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
        if (phase != ProgressButtonPhase.Idle) return
        currentClick()
        scope.launch {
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

    val outerX by animateFloatAsState(leanTarget.x, spring(0.55f, Spring.StiffnessMediumLow), label = "pMagX")
    val outerY by animateFloatAsState(leanTarget.y, spring(0.55f, Spring.StiffnessMediumLow), label = "pMagY")
    val labelX by animateFloatAsState(leanTarget.x * 0.85f, spring(0.45f, Spring.StiffnessMediumLow), label = "pLabX")
    val labelY by animateFloatAsState(leanTarget.y * 0.85f, spring(0.45f, Spring.StiffnessMediumLow), label = "pLabY")
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(0.5f, Spring.StiffnessMedium), label = "pScale")
    val spin by animateFloatAsState(spinTarget, spring(0.45f, Spring.StiffnessMediumLow), label = "pSpin")
    val tiltY by animateFloatAsState(tiltYTarget, spring(0.5f, Spring.StiffnessMediumLow), label = "pTilt")

    val barHeight by animateDpAsState(
        when (phase) {
            ProgressButtonPhase.Idle -> 60.dp
            ProgressButtonPhase.Filling -> 22.dp
            ProgressButtonPhase.BlueDone -> 60.dp
        },
        spring(0.65f, Spring.StiffnessMediumLow),
        label = "morphH",
    )
    val containerColor by animateColorAsState(
        when {
            !enabled && phase == ProgressButtonPhase.Idle -> MaterialTheme.colorScheme.outline
            phase == ProgressButtonPhase.Filling -> MaterialTheme.colorScheme.surfaceVariant
            phase == ProgressButtonPhase.BlueDone -> ProgressBlue
            else -> MaterialTheme.colorScheme.primary
        },
        tween(260),
        label = "morphCol",
    )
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
            },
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
fun OriginAwareMenu(
    expanded: Boolean,
    anchorBounds: Rect,
    screenSize: IntSize,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    var mounted by remember { mutableStateOf(expanded) }
    val reveal = remember { Animatable(0f) }
    var menuSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(expanded) {
        if (expanded) {
            mounted = true
            reveal.animateTo(1f, spring(0.72f, Spring.StiffnessMediumLow))
        } else if (mounted) {
            reveal.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
            mounted = false
        }
    }

    if (!mounted) return
    val (offset, pivot) = originTransform(anchorBounds, menuSize, screenSize)
    val dark = LocalDarkTheme.current
    val p = reveal.value.coerceIn(0f, 1f)

    Popup(
        offset = offset,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 210.dp, max = 260.dp)
                .onSizeChanged { menuSize = it }
                .graphicsLayer {
                    val s = 0.18f + 0.82f * p
                    scaleX = s
                    scaleY = s
                    alpha = p
                    transformOrigin = pivot
                },
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = if (dark) 6.dp else 14.dp,
        ) {
            Column(Modifier.padding(vertical = 8.dp), content = content)
        }
    }
}

@Composable
fun ExpandingSearch(
    expanded: Boolean,
    query: String,
    placeholder: String,
    onExpandedChange: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val progress by animateFloatAsState(if (expanded) 1f else 0f, spring(0.75f, Spring.StiffnessMediumLow), label = "searchExpand")

    LaunchedEffect(expanded) {
        if (expanded) {
            delay(120)
            focus.requestFocus()
        }
    }

    val shape = CircleShape
    Row(
        modifier
            .height(44.dp)
            .clip(shape)
            .background(if (progress > 0.05f) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = progress) else Color.Transparent)
            .then(
                if (progress > 0.05f) Modifier.background(Color.Transparent) else Modifier,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) {
                    if (!expanded) onExpandedChange(true)
                    else {
                        onQueryChange("")
                        onExpandedChange(false)
                    }
                }
                .semantics { contentDescription = if (expanded) "Close search" else "Search drinks" },
            contentAlignment = Alignment.Center,
        ) {
            SearchGlyph(ink, Modifier.size(18.dp).graphicsLayer {
                rotationZ = progress * -12f
            })
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandHorizontally(spring(0.78f, Spring.StiffnessMediumLow)) + fadeIn(tween(200, 60)),
            exit = shrinkHorizontally(tween(220)) + fadeOut(tween(140)),
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Row(Modifier.fillMaxWidth().padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyMedium.copy(color = muted), maxLines = 1)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) {
                            if (query.isNotEmpty()) onQueryChange("") else onExpandedChange(false)
                        }
                        .semantics { contentDescription = if (query.isNotEmpty()) "Clear search" else "Collapse search" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("×", style = MaterialTheme.typography.titleMedium.copy(color = muted))
                }
            }
        }
    }
}

@Composable
private fun SearchGlyph(color: Color, modifier: Modifier = Modifier) = Canvas(modifier) {
    val sw = 2.dp.toPx()
    val r = size.minDimension * 0.34f
    val c = Offset(size.width * 0.42f, size.height * 0.42f)
    drawCircle(color, r, c, style = Stroke(sw))
    val d = r * 0.72f
    drawLine(color, Offset(c.x + d, c.y + d), Offset(size.width * 0.92f, size.height * 0.92f), sw, StrokeCap.Round)
}

@Composable
fun LiquidHeart(
    filled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val fill by animateFloatAsState(if (filled) 0.84f else 0.12f, spring(0.55f, Spring.StiffnessVeryLow), label = "heartFill")
    val slosh = remember { Animatable(0f) }
    var sloshDir by remember { mutableFloatStateOf(1f) }
    val pop = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val t = rememberInfiniteTransition(label = "heartLiquid")
    val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "hPhase")
    val rise by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "hRise")
    val dark = LocalDarkTheme.current

    fun triggerSlosh() {
        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        sloshDir = -sloshDir
        onToggle()
        scope.launch {
            launch {
                pop.snapTo(1.22f)
                pop.animateTo(1f, spring(0.42f, Spring.StiffnessMediumLow))
            }
            slosh.snapTo(1f)
            slosh.animateTo(0f, tween(2100, easing = LinearEasing))
        }
    }

    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onClick = ::triggerSlosh,
            )
            .semantics { contentDescription = if (filled) "Loved buddy" else "Send love to buddy" }
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(34.dp).aspectRatio(1f)) {
            val w = size.width
            val h = size.height
            val sw = 2.dp.toPx()
            val heart = Path().apply {
                moveTo(w * 0.5f, h * 0.90f)
                cubicTo(w * 0.14f, h * 0.66f, w * 0.04f, h * 0.42f, w * 0.08f, h * 0.26f)
                cubicTo(w * 0.12f, h * 0.10f, w * 0.34f, h * 0.06f, w * 0.5f, h * 0.24f)
                cubicTo(w * 0.66f, h * 0.06f, w * 0.88f, h * 0.10f, w * 0.92f, h * 0.26f)
                cubicTo(w * 0.96f, h * 0.42f, w * 0.86f, h * 0.66f, w * 0.5f, h * 0.90f)
                close()
            }

            val glassFill = if (dark) Color(0x30DCEBFA) else Color(0x45DCEBFA)
            val glassRim = if (filled) Color(0xFFE8456B).copy(alpha = 0.72f) else if (dark) Color(0xFF7B8CA6) else Color(0xFFA9BCD3)
            drawPath(heart, glassFill)

            val decay = slosh.value
            val dampedOsc = decay * exp(-2.4f * (1f - decay)) * sin((1f - decay) * 4.5f * 2f * PI.toFloat())
            val tiltPx = dampedOsc * h * 0.42f * sloshDir
            val amp = h * (0.018f + 0.085f * decay * decay)
            val surfaceY = h * (0.90f - fill * 0.76f)
            val liquidFront = Color(0xFFE8456B)
            val liquidBack = lerp(liquidFront, Color.White, 0.32f)

            clipPath(heart) {
                if (fill > 0.02f) {
                    val back = Path().apply {
                        moveTo(0f, h)
                        for (i in 0..24) {
                            val xf = i / 24f
                            lineTo(w * xf, liquidSloshWaveY(xf, surfaceY - amp * 0.4f, -tiltPx * 0.6f, amp * 0.85f, phase * 1.25f + 1.6f))
                        }
                        lineTo(w, h)
                        close()
                    }
                    val front = Path().apply {
                        moveTo(0f, h)
                        for (i in 0..24) {
                            val xf = i / 24f
                            lineTo(w * xf, liquidSloshWaveY(xf, surfaceY, tiltPx, amp, phase))
                        }
                        lineTo(w, h)
                        close()
                    }
                    drawPath(back, liquidBack)
                    drawPath(front, liquidFront)
                    if (decay > 0.05f || filled) {
                        for (i in 0 until 4) {
                            val seed = (i * 0.618f) % 1f
                            val p = (rise * (0.8f + seed * 0.5f) + seed) % 1f
                            val by = h * 0.88f - p * (h * 0.88f - surfaceY)
                            if (by > surfaceY + 3f) {
                                val bx = w * (0.30f + 0.40f * ((i * 0.371f) % 1f)) + sin(p * 8f + i) * w * 0.03f
                                drawCircle(Color.White.copy(alpha = 0.5f * (1f - p * 0.5f)), w * (0.025f + 0.015f * seed), Offset(bx, by))
                            }
                        }
                    }
                }
            }

            drawPath(heart, glassRim, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            val shine = Path().apply {
                moveTo(w * 0.22f, h * 0.24f)
                cubicTo(w * 0.17f, h * 0.30f, w * 0.17f, h * 0.39f, w * 0.23f, h * 0.46f)
            }
            drawPath(shine, Color.White.copy(alpha = 0.72f), style = Stroke(sw * 0.9f, cap = StrokeCap.Round))
        }
    }
}

@Composable
fun VelocityTiltBox(
    onDragStep: (Int) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val stepPx = with(density) { 28.dp.toPx() }
    var spinTarget by remember { mutableFloatStateOf(0f) }
    var pressed by remember { mutableStateOf(false) }
    val currentClick by rememberUpdatedState(onClick)
    val currentStep by rememberUpdatedState(onDragStep)
    val spin by animateFloatAsState(spinTarget, spring(0.42f, Spring.StiffnessMediumLow), label = "vtSpin")
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(0.5f, Spring.StiffnessMedium), label = "vtScale")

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
            },
        content = content,
    )
}
