package hero.water

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.blur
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

internal fun carouselDepthMetrics(pageOffset: Float): Triple<Float, Float, Float> {
    val dist = abs(pageOffset).coerceIn(0f, 1.5f)
    val scale = (1f - 0.16f * dist.coerceAtMost(1f)).coerceIn(0.8f, 1f)
    val blurDp = (dist.coerceAtMost(1f) * 3.5f)
    val alpha = (1f - 0.30f * dist.coerceAtMost(1f)).coerceIn(0.65f, 1f)
    return Triple(scale, blurDp, alpha)
}

@Composable
fun NumberOdometer(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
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
    val ctx = LocalContext.current
    val calm = remember {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var shown by remember(text) { mutableStateOf(if (calm) text else decodeFrame(text, 0f, 0)) }
    LaunchedEffect(text, calm) {
        if (calm) {
            shown = text
            return@LaunchedEffect
        }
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
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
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

@Composable
fun AvatarFanOut(
    current: Buddy,
    onPick: (Buddy) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var fanned by remember { mutableStateOf(false) }
    val spread by animateFloatAsState(if (fanned) 1f else 0f, spring(0.58f, Spring.StiffnessMediumLow), label = "fan")
    val ordered = remember(current) { listOf(current) + Buddy.entries.filter { it != current } }
    val avatarSize = 36.dp
    val collapsedStep = 14.dp
    val expandedStep = 42.dp
    val step = collapsedStep + (expandedStep - collapsedStep) * spread
    val totalW = avatarSize + step * (ordered.size - 1)

    Box(
        modifier
            .width(totalW)
            .height(44.dp)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        when (event.type) {
                            PointerEventType.Enter, PointerEventType.Move -> fanned = true
                            PointerEventType.Exit -> fanned = false
                            else -> {}
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        ordered.forEachIndexed { index, buddy ->
            val selected = buddy == current
            val xOff = step * index
            val tilt = ((index - (ordered.size - 1) / 2f) * 6f) * spread
            val lift = (-3f * spread * if (selected) 1.2f else 0.7f)
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    if (!fanned) {
                        fanned = true
                    } else {
                        onPick(buddy)
                        fanned = false
                    }
                },
                modifier = Modifier
                    .offset(x = xOff)
                    .zIndex((ordered.size - index).toFloat())
                    .size(avatarSize)
                    .graphicsLayer {
                        rotationZ = tilt
                        translationY = lift * density
                    }
                    .semantics { contentDescription = "${buddy.cat} (${buddy.title})" },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    if (selected) 2.dp else 1.5.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                ),
                shadowElevation = if (fanned) 4.dp else 1.dp,
            ) {
                Box(Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
                    VesselArt(buddy, 0.7f, Modifier.height(24.dp))
                }
            }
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

    val expandProgress by animateFloatAsState(if (expanded) 1f else 0f, spring(0.68f, Spring.StiffnessMediumLow), label = "toastExp")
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
    isDragging: Boolean,
    dragOffsetY: Float,
    partOffsetY: Float,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (triggerDelete: () -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val maxSwipePx = with(density) { 148.dp.toPx() }
    val deleteThresholdPx = with(density) { 96.dp.toPx() }
    val swipeX = remember(key) { Animatable(0f) }
    var collapsing by remember(key) { mutableStateOf(false) }
    var crossed by remember(key) { mutableStateOf(false) }
    val currentDelete by rememberUpdatedState(onDelete)
    val currentDragStart by rememberUpdatedState(onDragStart)
    val currentDragDelta by rememberUpdatedState(onDragDelta)
    val currentDragEnd by rememberUpdatedState(onDragEnd)

    fun triggerDelete() {
        if (collapsing) return
        collapsing = true
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        scope.launch {
            delay(270)
            currentDelete()
        }
    }

    val foldProgress by animateFloatAsState(if (collapsing) 1f else 0f, tween(250, easing = FastOutSlowInEasing), label = "fold")
    val liftScale by animateFloatAsState(if (isDragging) 1.035f else 1f, spring(0.6f, Spring.StiffnessMediumLow), label = "liftS")
    val liftShadow by animateDpAsState(if (isDragging) 14.dp else 0.dp, spring(0.6f, Spring.StiffnessMediumLow), label = "liftSh")
    val smoothPart by animateFloatAsState(partOffsetY, spring(0.68f, Spring.StiffnessMediumLow), label = "partY")

    AnimatedVisibility(
        visible = !collapsing,
        enter = expandVertically(),
        exit = shrinkVertically(tween(260, easing = FastOutSlowInEasing)) + fadeOut(tween(200)),
        modifier = modifier
            .zIndex(if (isDragging) 10f else 0f)
            .graphicsLayer {
                translationY = if (isDragging) dragOffsetY else smoothPart
                scaleX = liftScale
                scaleY = liftScale * (1f - 0.65f * foldProgress)
                rotationX = -32f * foldProgress
                alpha = 1f - foldProgress
                transformOrigin = TransformOrigin(0.5f, 0f)
                cameraDistance = 12f * density.density
            },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 6.dp),
        ) {
            val revealedPx = (-swipeX.value).coerceAtLeast(0f)
            if (revealedPx > 2f) {
                val stretchW = with(density) { revealedPx.toDp() }.coerceAtLeast(48.dp)
                val ready = revealedPx >= deleteThresholdPx
                val actionScale by animateFloatAsState(if (ready) 1.16f else 0.92f, spring(0.5f, Spring.StiffnessMedium), label = "actS")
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
                            if (ready) "Delete" else "×",
                            color = Color.White,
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
                    .pointerInput(key) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentDragStart()
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                currentDragDelta(amount.y)
                            },
                            onDragEnd = { currentDragEnd() },
                            onDragCancel = { currentDragEnd() },
                        )
                    }
                    .draggable(
                        orientation = Orientation.Horizontal,
                        enabled = !isDragging && !collapsing,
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
                                scope.launch { swipeX.animateTo(0f, spring(0.65f, Spring.StiffnessMediumLow)) }
                            }
                        },
                    ),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = liftShadow,
            ) {
                content(::triggerDelete)
            }
        }
    }
}

@Composable
fun <T> DepthCarousel(
    items: List<T>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    itemContent: @Composable (item: T, selected: Boolean) -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))) { items.size }
    val scope = rememberCoroutineScope()
    val currentOnSelect by rememberUpdatedState(onSelect)

    LaunchedEffect(selectedIndex) {
        if (selectedIndex in items.indices && pagerState.currentPage != selectedIndex) {
            pagerState.animateScrollToPage(selectedIndex)
        }
    }
    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage != selectedIndex && pagerState.settledPage in items.indices) {
            currentOnSelect(pagerState.settledPage)
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 72.dp),
        pageSpacing = 12.dp,
    ) { page ->
        val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
        val (scale, blurDp, alpha) = carouselDepthMetrics(pageOffset)
        val isCenter = page == pagerState.currentPage
        Box(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                }
                .then(if (blurDp > 0.25f) Modifier.blur(blurDp.dp) else Modifier)
                .clickable(role = Role.RadioButton) {
                    if (!isCenter) scope.launch { pagerState.animateScrollToPage(page) }
                    currentOnSelect(page)
                },
        ) {
            itemContent(items[page], isCenter)
        }
    }
}
