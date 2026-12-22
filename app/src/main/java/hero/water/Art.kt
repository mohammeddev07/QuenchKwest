package hero.water

import android.content.res.Resources
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch


enum class CatAnim(val loop: Boolean, vararg val frames: Pair<Int, Long>) {
    Idle(true, R.drawable.cat_i0 to 2400, R.drawable.cat_i1 to 110, R.drawable.cat_i2 to 110, R.drawable.cat_i3 to 160,
        R.drawable.cat_i0 to 1600, R.drawable.cat_i2 to 120),
    SlowBlink(false, R.drawable.cat_i1 to 150, R.drawable.cat_i2 to 230, R.drawable.cat_i3 to 560,
        R.drawable.cat_i2 to 180, R.drawable.cat_i1 to 150, R.drawable.cat_i0 to 180),
    Doze(false, R.drawable.cat_z8 to 300, R.drawable.cat_z9 to 450, R.drawable.cat_z10 to 680,
        R.drawable.cat_z11 to 740, R.drawable.cat_z10 to 660, R.drawable.cat_z9 to 440, R.drawable.cat_z8 to 220),
    Run(true, R.drawable.cat_r0 to 70, R.drawable.cat_r1 to 70, R.drawable.cat_r2 to 70, R.drawable.cat_r3 to 70,
        R.drawable.cat_r4 to 70, R.drawable.cat_r5 to 70, R.drawable.cat_r6 to 70, R.drawable.cat_r7 to 70),
    Jump(false, R.drawable.cat_j0 to 80, R.drawable.cat_j1 to 90, R.drawable.cat_j2 to 120, R.drawable.cat_j3 to 90,
        R.drawable.cat_j4 to 120, R.drawable.cat_j5 to 90, R.drawable.cat_j6 to 220),
    Sleep(true, R.drawable.cat_z0 to 520, R.drawable.cat_z1 to 520, R.drawable.cat_z2 to 620, R.drawable.cat_z1 to 520),
    Wake(false, R.drawable.cat_z3 to 240, R.drawable.cat_z4 to 240, R.drawable.cat_z3 to 240, R.drawable.cat_z4 to 300,
        R.drawable.cat_z5 to 160, R.drawable.cat_z6 to 120, R.drawable.cat_z7 to 120, R.drawable.cat_z8 to 160, R.drawable.cat_z9 to 200),
}

private val frameCache = HashMap<Int, ImageBitmap>()
private fun frame(res: Resources, id: Int) = frameCache.getOrPut(id) { android.graphics.BitmapFactory.decodeResource(res, id).asImageBitmap() }

@Composable
fun Cat(anim: CatAnim, modifier: Modifier = Modifier, playing: Boolean = true, replayKey: Any? = null, onDone: () -> Unit = {}) {
    val res = LocalResources.current
    val done by rememberUpdatedState(onDone)
    var id by remember(anim) { mutableStateOf(anim.frames[0].first) }
    LaunchedEffect(anim, playing, replayKey) {
        if (!playing) { id = anim.frames[0].first; return@LaunchedEffect }
        do { for ((f, ms) in anim.frames) { id = f; delay(ms) } } while (anim.loop)
        done()
    }
    Image(
        frame(res, id), contentDescription = null, modifier = modifier.aspectRatio(89f / 99f),
        contentScale = ContentScale.Fit, filterQuality = FilterQuality.High,
    )
}

private enum class CatAction { Pet, Dash }

private fun Modifier.affection(progress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>) =
    drawWithCache {
        val heart = Path().apply {
            moveTo(0f, 8f)
            cubicTo(-18f, -4f, -6f, -13f, 0f, -6f)
            cubicTo(6f, -13f, 18f, -4f, 0f, 8f)
            close()
        }
        val unit = 1.dp.toPx()
        onDrawWithContent {
            drawContent()
            val t = progress.value
            if (t > 0f && t < 1f) {
                for (i in 0..2) {
                    val u = (t * 1.4f - i * .2f).coerceIn(0f, 1f)
                    val opacity = sin(u * PI).toFloat()
                    val radius = unit * (if (i == 1) 1.1f else .76f) * opacity
                    if (radius <= 0f) continue
                    translate(size.width * (.5f + (i - 1) * (.22f + u * .14f)), unit * (10 - 34 * u)) {
                        scale(radius, radius, Offset.Zero) {
                            drawPath(heart, Color(0xFFD63D62), alpha = opacity)
                        }
                    }
                }
            }
        }
    }

@Composable
fun RoamingCat(override: CatAnim?, mood: CatMood, replayKey: Any?, onDone: () -> Unit, modifier: Modifier = Modifier, onTap: () -> Unit) {
    val ctx = LocalContext.current
    val sleepy = mood == CatMood.Asleep
    val calm = remember { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val x = remember { Animatable(1f) }
    var anim by remember { mutableStateOf(CatAnim.Idle) }
    var facingLeft by remember { mutableStateOf(true) }
    var action by remember { mutableStateOf<CatAction?>(null) }
    val hearts = remember { Animatable(0f) }
    LaunchedEffect(override, mood, action, calm) {
        hearts.snapTo(0f)
        if (override != null) {
            action = null
            return@LaunchedEffect
        }
        suspend fun runTo(to: Float, msPerUnit: Int = 650) {
            if (abs(to - x.value) < .05f) return
            facingLeft = to < x.value; anim = CatAnim.Run
            x.animateTo(to, tween((abs(to - x.value) * msPerUnit).toInt(), easing = LinearEasing))
            anim = CatAnim.Idle
        }
        suspend fun toSide() { if (abs(x.value) < .8f) runTo(if (x.value < 0) -1f else 1f) }
        suspend fun jump() { anim = CatAnim.Jump; delay(jumpMs); anim = CatAnim.Idle }
        if (action != null) {
            x.snapTo(x.value.coerceIn(-1f, 1f))
            if (calm) {
                anim = CatAnim.Idle
                hearts.snapTo(.5f)
                delay(900)
            } else if (action == CatAction.Pet) {
                anim = CatAnim.SlowBlink
                hearts.animateTo(1f, tween(CatAnim.SlowBlink.frames.sumOf { it.second }.toInt(), easing = LinearEasing))
            } else {
                runTo(if (x.value > 0f) -1f else 1f, 390)
                jump()
            }
            action = null
            return@LaunchedEffect
        }
        if (sleepy || calm) {
            anim = if (sleepy) CatAnim.Sleep else CatAnim.Idle
            return@LaunchedEffect
        }
        anim = CatAnim.Idle
        toSide()
        while (mood == CatMood.Dozy) {
            anim = CatAnim.Doze
            delay(anim.frames.sumOf { it.second })
            if (Random.nextInt(4) == 0) {
                anim = CatAnim.Sleep
                delay(Random.nextLong(8_000, 15_000))
                anim = CatAnim.Wake
                delay(wakeMs)
            }
            anim = CatAnim.Idle
            delay(Random.nextLong(1_000, 3_000))
        }
        while (mood == CatMood.Thrilled) {
            if (Random.nextInt(3) == 0) runTo(if (x.value > 0) -1f else 1f, 450) else jump()
            delay(Random.nextLong(700, 2_200))
        }
        while (true) {
            when (Random.nextInt(100)) {
                in 0..11 -> {
                    toSide()
                    anim = CatAnim.SlowBlink
                    delay(anim.frames.sumOf { it.second })
                    anim = CatAnim.Idle
                }
                in 12..34 -> { toSide(); delay(Random.nextLong(3_000, 8_000)) }
                in 35..59 -> runTo(if (x.value > 0) -1f else 1f)
                in 60..69 -> jump()
                in 70..79 -> coroutineScope {
                    facingLeft = x.value > 0
                    launch { x.animateTo(x.value + if (facingLeft) -.3f else .3f, tween(jumpMs.toInt())) }
                    jump()
                }
                in 80..87 -> {
                    val out = if (Random.nextBoolean()) 1.9f else -1.9f
                    runTo(out, 380); delay(Random.nextLong(600, 1_500)); x.snapTo(-out); runTo(if (out > 0) -1f else 1f, 380)
                }
                else -> { toSide(); delay(Random.nextLong(5_000, 10_000)) }
            }
            delay(Random.nextLong(400, 1_500))
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        val catH = minOf(150.dp, maxHeight * .78f)
        val span = (maxWidth - catH * (89f / 99f)) / 2
        val shown = override ?: anim
        val hop = remember { Animatable(0f) }
        LaunchedEffect(shown == CatAnim.Jump, replayKey) { if (shown == CatAnim.Jump) { hop.snapTo(0f); hop.animateTo(1f, tween(jumpMs.toInt(), easing = LinearEasing)) } else hop.snapTo(0f) }
        val flip = facingLeft && (shown == CatAnim.Run || shown == CatAnim.Jump)
        Cat(shown, Modifier.height(catH).offset { IntOffset((span * x.value).roundToPx(), 0) }.graphicsLayer {
            scaleX = if (flip) -1f else 1f
            translationY = -4 * hop.value * (1 - hop.value) * 46.dp.toPx()
        }
            .affection(hearts)
            .semantics {
                contentDescription = "Your cat, ${mood.label}"
                customActions = listOf(CustomAccessibilityAction("Play chase") { action = CatAction.Dash; true })
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClickLabel = if (sleepy) "Wake up" else "Jump",
                onClick = onTap,
                onLongClickLabel = "Pet your cat",
                onLongClick = { action = CatAction.Pet },
                onDoubleClick = { action = CatAction.Dash },
            ),
            replayKey = if (override != null) replayKey else null) { if (override != null) onDone() }
    }
}

private val jumpMs = CatAnim.Jump.frames.sumOf { it.second }
private val wakeMs = CatAnim.Wake.frames.sumOf { it.second }


private fun smooth(pts: List<Offset>, s: Size, closed: Boolean): Path {
    val p = pts.map { Offset(it.x * s.width, it.y * s.height) }
    val mid = { a: Offset, b: Offset -> Offset((a.x + b.x) / 2, (a.y + b.y) / 2) }
    return Path().apply {
        if (closed) {
            moveTo(mid(p.last(), p[0]).x, mid(p.last(), p[0]).y)
            for (i in p.indices) { val m = mid(p[i], p[(i + 1) % p.size]); quadraticTo(p[i].x, p[i].y, m.x, m.y) }
            close()
        } else {
            moveTo(p[0].x, p[0].y)
            for (i in 1 until p.size - 1) { val m = mid(p[i], p[i + 1]); quadraticTo(p[i].x, p[i].y, m.x, m.y) }
            lineTo(p.last().x, p.last().y)
        }
    }
}

private fun o(x: Float, y: Float) = Offset(x, y)
private fun mirror(right: List<Offset>) = right + right.reversed().map { o(1 - it.x, it.y) }

private class Shape(val outline: List<Offset>, val open: Boolean, val liquidTop: Float, val liquidBottom: Float, val aspect: Float)

private val glass = Shape(
    listOf(o(.06f, .03f), o(.06f, .03f), o(.16f, .93f), o(.17f, .985f), o(.83f, .985f), o(.84f, .93f), o(.94f, .03f), o(.94f, .03f)),
    open = true, liquidTop = .1f, liquidBottom = .9f, aspect = .74f)
private val round = Shape(
    listOf(o(.17f, .17f), o(.17f, .17f), o(.18f, .3f), o(.03f, .56f), o(.04f, .84f), o(.2f, .985f), o(.8f, .985f), o(.96f, .84f), o(.97f, .56f), o(.82f, .3f), o(.83f, .17f), o(.83f, .17f)),
    open = true, liquidTop = .24f, liquidBottom = .94f, aspect = .8f)
private val mug = Shape(
    listOf(o(.06f, .16f), o(.06f, .16f), o(.08f, .9f), o(.11f, .985f), o(.68f, .985f), o(.71f, .9f), o(.73f, .16f), o(.73f, .16f)),
    open = true, liquidTop = .24f, liquidBottom = .93f, aspect = 1.02f)
private val bottle = Shape(
    mirror(listOf(o(.62f, .08f), o(.62f, .08f), o(.63f, .2f), o(.9f, .44f), o(.8f, .6f), o(.92f, .8f), o(.88f, .985f), o(.84f, .985f))),
    open = false, liquidTop = .17f, liquidBottom = .965f, aspect = .42f)

private fun shapeOf(v: Vessel) = when (v) { Vessel.Glass -> glass; Vessel.Round -> round; Vessel.Mug -> mug; Vessel.Bottle -> bottle }
fun aspectOf(v: Vessel) = shapeOf(v).aspect

@Composable
fun VesselArt(
    buddy: Buddy, fill: Float, modifier: Modifier = Modifier, slosh: Int = 0, liquid: Color = buddy.liquid,
    layers: List<Pair<Drink, Float>>? = null,
    stiffness: Float = Spring.StiffnessVeryLow,
) {
    val level by animateFloatAsState(fill.coerceIn(0f, 1f), spring(dampingRatio = .62f, stiffness = stiffness), label = "level")
    val color by animateColorAsState(liquid, tween(600), label = "liquid")
    val wobble = remember { Animatable(0f) }
    LaunchedEffect(slosh) { if (slosh != 0) { wobble.snapTo(1f); wobble.animateTo(0f, tween(1800)) } }
    val t = rememberInfiniteTransition(label = "vessel")
    val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "phase")
    val rise by t.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "rise")
    val steam by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "steam")
    val shape = shapeOf(buddy.vessel)

    Canvas(modifier.aspectRatio(shape.aspect)) {
        val s = size
        val stroke = s.minDimension * .028f
        val body = smooth(shape.outline, s, closed = true)
        val rim = if (buddy.vessel == Vessel.Bottle) Color(0xFF9BB8A8) else Color(0xFFA9BCD3)

        drawOval(Color.Black.copy(alpha = .07f), Offset(s.width * .08f, s.height * .955f), Size(s.width * .84f, s.height * .07f))
        drawPath(body, if (buddy.vessel == Vessel.Bottle) Color(0x33A8E0C0) else Color(0x40DCEBFA))
        if (buddy.vessel == Vessel.Round) {
            val from = Offset(s.width * .4f, s.height * .88f); val to = Offset(s.width * .74f, s.height * .02f)
            drawLine(Color.White, from, to, stroke * 2.6f, StrokeCap.Round)
            drawLine(Color(0xFFE86A6A), from, to, stroke * 2.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke * 2f, stroke * 2f)))
        }

        val top = shape.liquidTop * s.height
        val bottom = shape.liquidBottom * s.height
        val surface = bottom - level * (bottom - top)
        val amp = s.height * (.008f + .03f * wobble.value) * if (level > .001f) 1f else 0f
        clipPath(body) {
            if (level > .001f) {
                val segs: List<Pair<Drink?, Float>> = layers?.takeIf { it.isNotEmpty() } ?: listOf(null to 1f)
                val squeeze = 1f / maxOf(1f, segs.sumOf { it.second.toDouble() }.toFloat())
                var acc = 0f
                val ys = segs.mapIndexed { i, (_, f) ->
                    acc += f * squeeze
                    if (i == segs.lastIndex) surface else bottom - minOf(acc, level) * (bottom - top)
                }
                val colorOf = { d: Drink? -> d?.color ?: color }
                val topDrink = segs.last().first
                drawPath(wave(s, surface - amp * .6f, amp, phase * 1.3f + 1.7f, bottom), lerp(colorOf(topDrink), Color.White, .35f))
                for (i in segs.indices.reversed()) {
                    val d = segs[i].first
                    val y = ys[i]
                    val below = if (i == 0) bottom else ys[i - 1]
                    drawPath(wave(s, y, if (i == segs.lastIndex) amp else amp * .35f + s.height * .002f, phase + i * .9f, bottom), colorOf(d))
                    val fizzy = d == Drink.Soda || d == Drink.Sparkling || (d == null && buddy != Buddy.Coffee && buddy != Buddy.Milk)
                    if (fizzy) bubbles(s, y, below, rise, if (d == Drink.Soda || buddy == Buddy.Cola && d == null) 16 else 6)
                }
                drawRect(Color.Black.copy(alpha = if (topDrink == Drink.Milk || (topDrink == null && buddy == Buddy.Milk)) .03f else .08f),
                    Offset(0f, surface + (bottom - surface) * .55f), Size(s.width, bottom))
                when {
                    topDrink == Drink.Coffee || (topDrink == null && buddy == Buddy.Coffee) ->
                        drawPath(wave(s, surface, amp, phase, surface + s.height * .035f), Color(0xFFD7A971))
                    topDrink == Drink.Milk || (topDrink == null && buddy == Buddy.Milk) ->
                        drawPath(wave(s, surface, amp, phase, surface + s.height * .02f), Color(0xFFF7F1E4))
                }
            }
            drawRect(Color.White.copy(alpha = .35f), Offset(0f, bottom), Size(s.width, s.height - bottom))
        }

        val hx = s.width * if (buddy.vessel == Vessel.Bottle) .3f else .2f
        drawLine(Color.White.copy(alpha = .75f), Offset(hx, s.height * .3f), Offset(hx + s.width * .025f, s.height * .72f), stroke * 1.4f, StrokeCap.Round)
        drawCircle(Color.White.copy(alpha = .75f), stroke * .8f, Offset(hx - s.width * .005f, s.height * .22f))

        drawPath(smooth(shape.outline, s, closed = !shape.open), rim, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        when (buddy.vessel) {
            Vessel.Glass, Vessel.Round, Vessel.Mug -> {
                val l = shape.outline.first().x * s.width; val r = shape.outline.last().x * s.width
                val y = shape.outline.first().y * s.height
                drawOval(rim, Offset(l, y - s.height * .02f), Size(r - l, s.height * .04f), style = Stroke(stroke))
            }
            Vessel.Bottle -> {
                val cx = s.width / 2; val w = s.width * .3f; val h = s.height * .065f
                drawRoundRect(Color(0xFFB8C2CC), Offset(cx - w / 2, s.height * .02f), Size(w, h), androidx.compose.ui.geometry.CornerRadius(stroke))
                for (i in 1..4) { val x = cx - w / 2 + w * i / 5; drawLine(Color(0xFF8E99A5), Offset(x, s.height * .03f), Offset(x, s.height * .075f), stroke * .4f) }
            }
        }
        if (buddy.vessel == Vessel.Mug) {
            val handle = smooth(listOf(o(.72f, .33f), o(.97f, .3f), o(.97f, .75f), o(.7f, .76f)), s, closed = false)
            drawPath(handle, rim, style = Stroke(stroke * 2.6f, cap = StrokeCap.Round))
            drawPath(handle, Color.White.copy(alpha = .5f), style = Stroke(stroke * .9f, cap = StrokeCap.Round))
            if (level > .05f) steam(s, steam, stroke)
        }
    }
}

private fun wave(s: Size, y: Float, amp: Float, phase: Float, bottom: Float) = Path().apply {
    moveTo(0f, bottom)
    val n = 24
    for (i in 0..n) {
        val x = s.width * i / n
        lineTo(x, y + amp * sin(phase + i * (2 * PI / n * 1.4)).toFloat())
    }
    lineTo(s.width, bottom)
    close()
}

private fun DrawScope.bubbles(s: Size, surface: Float, bottom: Float, rise: Float, n: Int) {
    for (i in 0 until n) {
        val seed = (i * 0.618f) % 1f
        val p = (rise * (0.7f + seed * .6f) + seed) % 1f
        val y = bottom - p * (bottom - surface)
        if (y < surface + 6) continue
        val x = s.width * (.25f + .5f * ((i * .371f) % 1f)) + sin(p * 9 + i) * s.width * .02f
        drawCircle(Color.White.copy(alpha = .55f * (1 - p * .5f)), s.minDimension * (.008f + .01f * seed), Offset(x, y))
    }
}

private fun DrawScope.steam(s: Size, t: Float, stroke: Float) {
    for (k in 0..2) {
        val p = (t + k / 3f) % 1f
        val x0 = s.width * (.22f + .16f * k)
        val path = Path().apply {
            for (j in 0..24) {
                val y = s.height * (.14f - .12f * j / 24f) - p * s.height * .04f
                val x = x0 + sin(j * .3f + p * 6f + k) * s.width * .025f
                if (j == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        drawPath(path, Color(0xFFB5A08E).copy(alpha = .55f * sin(p * PI).toFloat()), style = Stroke(stroke, cap = StrokeCap.Round))
    }
}


@Composable
fun Burst(key: Int, colors: List<Color>, modifier: Modifier = Modifier) {
    val p = remember { Animatable(1f) }
    LaunchedEffect(key) { if (key != 0) { p.snapTo(0f); p.animateTo(1f, tween(1300, easing = LinearEasing)) } }
    Canvas(modifier) {
        if (p.value >= 1f) return@Canvas
        val c = Offset(size.width / 2, size.height * .45f)
        for (i in 0 until 32) {
            val a = i / 32f * 2 * PI + (i % 3) * .2
            val v = size.minDimension * (.35f + .25f * ((i * .53f) % 1f))
            val t = p.value
            val pos = c + Offset((cos(a) * v * t).toFloat(), (sin(a) * v * t).toFloat() + size.height * .5f * t * t)
            val r = size.minDimension * (.012f + .008f * (i % 3)) * (1 - t * .4f)
            val col = colors[i % colors.size].copy(alpha = 1 - t)
            drawCircle(col, r, pos)
            val tip = pos - Offset((cos(a) * r * 2).toFloat(), (sin(a) * r * 2).toFloat())
            drawPath(Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(pos.x + (sin(a) * r).toFloat(), pos.y - (cos(a) * r).toFloat())
                lineTo(pos.x - (sin(a) * r).toFloat(), pos.y + (cos(a) * r).toFloat()); close()
            }, col)
        }
    }
}

@Composable
fun Droplet(color: Color, modifier: Modifier = Modifier) = Canvas(modifier.aspectRatio(.8f)) {
    val w = size.width; val h = size.height
    val path = Path().apply {
        moveTo(w / 2, 0f)
        cubicTo(w * .9f, h * .4f, w, h * .55f, w, h * .66f)
        cubicTo(w, h * .9f, w * .76f, h, w / 2, h)
        cubicTo(w * .24f, h, 0f, h * .9f, 0f, h * .66f)
        cubicTo(0f, h * .55f, w * .1f, h * .4f, w / 2, 0f); close()
    }
    drawPath(path, color)
    drawPath(path, Color.Black.copy(alpha = .16f), style = Stroke(w * .06f))
    drawCircle(Color.White.copy(alpha = .7f), w * .1f, Offset(w * .34f, h * .62f))
}
