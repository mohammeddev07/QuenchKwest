package hero.water

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SCRAMBLE_GLYPHS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"

internal fun decodeFrame(target: String, progress: Float, tick: Int): String {
    if (progress >= 1f || target.isEmpty()) return target
    val locked = (target.length * progress.coerceIn(0f, 1f)).toInt()
    val sb = StringBuilder(target.length)
    for (i in target.indices) {
        val ch = target[i]
        if (i < locked || ch.isWhitespace() || ch in ".,!?'’-–—:") {
            sb.append(ch)
        } else {
            val idx = abs(i * 17 + tick * 13 + ch.code * 7) % SCRAMBLE_GLYPHS.length
            sb.append(SCRAMBLE_GLYPHS[idx])
        }
    }
    return sb.toString()
}

internal fun checkmarkPhases(progress: Float): Pair<Float, Float> {
    val p = progress.coerceIn(0f, 1f)
    val circle = (p / 0.55f).coerceIn(0f, 1f)
    val tick = ((p - 0.52f) / 0.48f).coerceIn(0f, 1f)
    return circle to tick
}

@Composable
internal fun rememberPage(open: Boolean) =
    remember { MutableTransitionState(open) }.apply { targetState = open }

internal val MutableTransitionState<Boolean>.covering get() = isIdle && currentState

private const val REST_AFTER = 10f
private const val SLOW_DOWN = 2f

internal fun motionPace(awake: Float) = ((REST_AFTER + SLOW_DOWN - awake) / SLOW_DOWN).coerceIn(0f, 1f)

@Composable
internal fun rememberRestingClock(wake: Any?, playing: Boolean): FloatState {
    val clock = remember { mutableFloatStateOf(0f) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(wake, playing, owner) {
        if (playing) owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var awake = 0f
            var last = withInfiniteAnimationFrameNanos { it }
            while (motionPace(awake) > 0f) withInfiniteAnimationFrameNanos { now ->
                val step = (now - last) / 1_000_000_000f
                last = now
                awake += step
                clock.floatValue += step * motionPace(awake)
            }
        }
    }
    return clock
}

@Composable
fun NumberOdometer(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    if (LocalReducedMotion.current) {
        Text(text, style = style, modifier = modifier)
        return
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        text.forEachIndexed { index, ch ->
            if (ch.isDigit()) {
                val digit = ch - '0'
                AnimatedContent(
                    targetState = digit,
                    modifier = Modifier.clipToBounds(),
                    transitionSpec = {
                        val up = targetState > initialState || (initialState == 9 && targetState == 0)
                        (slideInVertically(spring(0.65f, Spring.StiffnessMediumLow)) { if (up) it else -it } + fadeIn(tween(140))) togetherWith
                            (slideOutVertically(tween(180)) { if (up) -it else it } + fadeOut(tween(120)))
                    },
                    label = "odo_$index",
                ) { d ->
                    Text("$d", style = style)
                }
            } else {
                Text("$ch", style = style)
            }
        }
    }
}

@Composable
fun DecodeText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
) {
    if (LocalReducedMotion.current) {
        Text(text, style = style, textAlign = textAlign, modifier = modifier)
        return
    }
    var shown by remember(text) { mutableStateOf(decodeFrame(text, 0f, 0)) }
    LaunchedEffect(text) {
        val steps = 16
        for (i in 0..steps) {
            shown = decodeFrame(text, i / steps.toFloat(), i)
            delay(26)
        }
        shown = text
    }
    Text(shown, style = style, textAlign = textAlign, modifier = modifier)
}

@Composable
fun CheckmarkDraw(
    visible: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 2.2.dp,
) {
    val reducedMotion = LocalReducedMotion.current
    val progress = remember { Animatable(if (reducedMotion && visible) 1f else 0f) }
    LaunchedEffect(visible, reducedMotion) {
        if (visible) {
            if (reducedMotion) {
                progress.snapTo(1f)
            } else {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
            }
        } else {
            progress.snapTo(0f)
        }
    }
    val fullTick = remember { Path() }
    val drawnTick = remember { Path() }
    val measure = remember { PathMeasure() }

    Canvas(modifier) {
        val (circleP, tickP) = checkmarkPhases(progress.value)
        val sw = strokeWidth.toPx()
        val inset = sw / 2f
        val diameter = size.minDimension - sw
        if (circleP > 0f) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * circleP,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(diameter, diameter),
                style = Stroke(sw, cap = StrokeCap.Round),
            )
        }
        if (tickP > 0f) {
            fullTick.rewind()
            fullTick.moveTo(size.width * 0.27f, size.height * 0.52f)
            fullTick.lineTo(size.width * 0.44f, size.height * 0.69f)
            fullTick.lineTo(size.width * 0.74f, size.height * 0.34f)
            measure.setPath(fullTick, false)
            drawnTick.rewind()
            measure.getSegment(0f, measure.length * tickP, drawnTick, true)
            drawPath(drawnTick, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

data class ToastItem(
    val id: Long,
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

class ToastStackState {
    val items = mutableStateListOf<ToastItem>()
    private var nextId = 1L

    fun show(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null): Long {
        val id = nextId++
        items.add(0, ToastItem(id, message, actionLabel, onAction))
        if (items.size > 4) items.removeAt(items.lastIndex)
        return id
    }

    fun dismiss(id: Long) {
        items.removeAll { it.id == id }
    }
}

@Composable
fun rememberToastStackState() = remember { ToastStackState() }

@Composable
fun ToastStack(
    state: ToastStackState,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val count = state.items.size
    LaunchedEffect(count) {
        if (count <= 1) expanded = false
    }
    state.items.forEach { item ->
        LaunchedEffect(item.id, expanded) {
            if (!expanded) {
                delay(3600)
                state.dismiss(item.id)
            }
        }
    }
    if (count == 0) return

    val reducedMotion = LocalReducedMotion.current
    val animatedExpand by animateFloatAsState(if (expanded) 1f else 0f, spring(0.68f, Spring.StiffnessMediumLow), label = "toastExp")
    val expandProgress = if (reducedMotion) (if (expanded) 1f else 0f) else animatedExpand
    val itemH = 56.dp
    val stackH = if (count == 1) itemH else (itemH + 10.dp * (count - 1).coerceAtMost(2)) +
        ((itemH + 8.dp) * (count - 1) - 10.dp * (count - 1).coerceAtMost(2)) * expandProgress

    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .height(stackH)
            .pointerInput(count) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        when (event.type) {
                            PointerEventType.Enter -> if (count > 1) expanded = true
                            PointerEventType.Exit -> expanded = false
                            else -> {}
                        }
                    }
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        val visible = state.items.take(3)
        visible.asReversed().forEach { item ->
            val rank = visible.indexOf(item)
            val collapsedY = -rank * 9f
            val expandedY = -rank * 64f
            val yDp = collapsedY + (expandedY - collapsedY) * expandProgress
            val collapsedScale = 1f - rank * 0.055f
            val scale = collapsedScale + (1f - collapsedScale) * expandProgress
            val collapsedAlpha = (1f - rank * 0.16f).coerceIn(0.6f, 1f)
            val alpha = collapsedAlpha + (1f - collapsedAlpha) * expandProgress

            Surface(
                onClick = { if (count > 1) expanded = !expanded },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemH)
                    .zIndex((visible.size - rank).toFloat())
                    .graphicsLayer {
                        translationY = yDp * density
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                shadowElevation = (8 - rank * 2).coerceAtLeast(2).dp,
            ) {
                Row(
                    Modifier.fillMaxSize().padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        item.message,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                    if (rank == 0 && count > 1 && !expanded) {
                        Text(
                            "+${count - 1}",
                            color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                    }
                    item.actionLabel?.let { label ->
                        TextButton(onClick = {
                            item.onAction?.invoke()
                            state.dismiss(item.id)
                        }) {
                            Text(label, color = MaterialTheme.colorScheme.inversePrimary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SwipeDeleteCollapseRow(
    key: Any,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (triggerDelete: () -> Unit) -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val maxSwipePx = with(density) { 148.dp.toPx() }
    val deleteThresholdPx = with(density) { 96.dp.toPx() }
    val swipeX = remember(key) { Animatable(0f) }
    var collapsing by remember(key) { mutableStateOf(false) }
    var crossed by remember(key) { mutableStateOf(false) }
    val currentDelete by rememberUpdatedState(onDelete)

    fun triggerDelete() {
        if (collapsing) return
        collapsing = true
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        if (reducedMotion) {
            currentDelete()
        } else {
            scope.launch {
                delay(270)
                currentDelete()
            }
        }
    }

    val animatedFold by animateFloatAsState(if (collapsing) 1f else 0f, tween(250, easing = FastOutSlowInEasing), label = "fold")
    val foldProgress = if (reducedMotion) 0f else animatedFold

    AnimatedVisibility(
        visible = !collapsing,
        enter = if (reducedMotion) EnterTransition.None else expandVertically(),
        exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(260, easing = FastOutSlowInEasing)) + fadeOut(tween(200)),
        modifier = modifier
            .graphicsLayer {
                scaleY = 1f - 0.65f * foldProgress
                rotationX = -32f * foldProgress
                alpha = 1f - foldProgress
                transformOrigin = TransformOrigin(0.5f, 0f)
                cameraDistance = 12f * density.density
            },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 4.dp),
        ) {
            val revealedPx = (-swipeX.value).coerceAtLeast(0f)
            if (revealedPx > 2f) {
                val stretchW = with(density) { revealedPx.toDp() }.coerceAtLeast(20.dp)
                val ready = revealedPx >= deleteThresholdPx
                val animatedActionScale by animateFloatAsState(if (ready) 1.16f else 0.92f, spring(0.5f, Spring.StiffnessMedium), label = "actS")
                val actionScale = if (reducedMotion) 1f else animatedActionScale
                Box(Modifier.matchParentSize()) {
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .width(stretchW)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (ready) Color(0xFFD93025) else Color(0xFFE85D54))
                            .clickable { triggerDelete() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Delete",
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.graphicsLayer {
                                scaleX = actionScale
                                scaleY = actionScale
                            },
                        )
                    }
                }
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(swipeX.value.roundToInt(), 0) }
                    .draggable(
                        orientation = Orientation.Horizontal,
                        enabled = !collapsing,
                        state = rememberDraggableState { dx ->
                            val next = (swipeX.value + dx).coerceIn(-maxSwipePx, 0f)
                            val nowCrossed = -next >= deleteThresholdPx
                            if (nowCrossed != crossed) {
                                crossed = nowCrossed
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            }
                            scope.launch { swipeX.snapTo(next) }
                        },
                        onDragStopped = {
                            if (-swipeX.value >= deleteThresholdPx) {
                                triggerDelete()
                            } else {
                                crossed = false
                                scope.launch {
                                    if (reducedMotion) swipeX.snapTo(0f)
                                    else swipeX.animateTo(0f, spring(0.65f, Spring.StiffnessMediumLow))
                                }
                            }
                        },
                    ),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                content(::triggerDelete)
            }
        }
    }
}
