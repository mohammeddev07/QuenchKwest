package hero.water

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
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
import androidx.compose.foundation.clickable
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

// ---------- Cat sprites ----------

/** Frame-by-frame cat animations: (drawable, milliseconds). */
enum class CatAnim(val loop: Boolean, vararg val frames: Pair<Int, Long>) {
    Idle(true, R.drawable.cat_i0 to 2400, R.drawable.cat_i1 to 110, R.drawable.cat_i2 to 110, R.drawable.cat_i3 to 160,
        R.drawable.cat_i0 to 1600, R.drawable.cat_i2 to 120),
    Run(true, R.drawable.cat_r0 to 70, R.drawable.cat_r1 to 70, R.drawable.cat_r2 to 70, R.drawable.cat_r3 to 70,
        R.drawable.cat_r4 to 70, R.drawable.cat_r5 to 70, R.drawable.cat_r6 to 70, R.drawable.cat_r7 to 70),
    Jump(false, R.drawable.cat_j0 to 80, R.drawable.cat_j1 to 90, R.drawable.cat_j2 to 120, R.drawable.cat_j3 to 90,
        R.drawable.cat_j4 to 120, R.drawable.cat_j5 to 90, R.drawable.cat_j6 to 220),
    Sleep(true, R.drawable.cat_z0 to 520, R.drawable.cat_z1 to 520, R.drawable.cat_z2 to 620, R.drawable.cat_z1 to 520),
    Wake(false, R.drawable.cat_z3 to 240, R.drawable.cat_z4 to 240, R.drawable.cat_z3 to 240, R.drawable.cat_z4 to 300,
        R.drawable.cat_z5 to 160, R.drawable.cat_z6 to 120, R.drawable.cat_z7 to 120, R.drawable.cat_z8 to 160, R.drawable.cat_z9 to 200),
}

/** Whose cat is on screen; set by [HeroTheme]. */
val LocalBuddy = staticCompositionLocalOf { Buddy.Water }

/**
 * There is one set of cat frames, so each buddy gets its own coat by recolouring them: how strongly each channel follows
 * the fur's brightness, then a lift. Null leaves the original ginger.
 */
internal fun coatOf(buddy: Buddy): List<Float>? {
    fun coat(r: Float, g: Float, b: Float, liftR: Float, liftG: Float, liftB: Float) = listOf(r to liftR, g to liftG, b to liftB)
        .flatMap { (k, lift) -> listOf(.3f * k, .59f * k, .11f * k, 0f, lift) } + listOf(0f, 0f, 0f, 1f, 0f)
    return when (buddy) {
        Buddy.Water -> null
        Buddy.Milk -> coat(.9f, .9f, .9f, 68f, 62f, 52f) // cream
        Buddy.Coffee -> coat(.72f, .52f, .4f, 8f, 4f, 2f) // chocolate
        Buddy.Cola -> coat(.55f, .55f, .6f, 10f, 10f, 14f) // smoke
    }
}

private val frameCache = HashMap<Int, ImageBitmap>()
private fun frame(res: Resources, id: Int) = frameCache.getOrPut(id) { android.graphics.BitmapFactory.decodeResource(res, id).asImageBitmap() }

/** Plays [anim]; when a one-shot finishes it calls [onDone] and holds the last frame. Change the key to replay. */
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
    val buddy = LocalBuddy.current
    val coat = remember(buddy) { coatOf(buddy)?.let { ColorFilter.colorMatrix(ColorMatrix(it.toFloatArray())) } }
    Image(frame(res, id), contentDescription = null, modifier = modifier.aspectRatio(89f / 99f), contentScale = ContentScale.Fit, colorFilter = coat)
}

/**
 * The home-screen cat with a life of its own: sits and watches, strolls, jumps, pounces, gets the zoomies, naps.
 * [override] (a drink logged, a tap) interrupts whatever it's doing; [onDone] clears it and the routine resumes.
 * x = -1 / +1 are its resting spots left and right of the vessel, so it never parks in front of the progress.
 */
@Composable
fun RoamingCat(override: CatAnim?, sleepy: Boolean, replayKey: Any?, onDone: () -> Unit, modifier: Modifier = Modifier, onTap: () -> Unit) {
    val ctx = LocalContext.current
    // "Remove animations" in system settings: keep the cat put.
    val calm = remember { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val x = remember { Animatable(1f) }
    var anim by remember { mutableStateOf(CatAnim.Idle) }
    var facingLeft by remember { mutableStateOf(true) }
    LaunchedEffect(override, sleepy) {
        if (override != null) return@LaunchedEffect
        if (sleepy || calm) { anim = if (sleepy) CatAnim.Sleep else CatAnim.Idle; return@LaunchedEffect }
        suspend fun runTo(to: Float, msPerUnit: Int = 650) {
            if (abs(to - x.value) < .05f) return
            facingLeft = to < x.value; anim = CatAnim.Run
            x.animateTo(to, tween((abs(to - x.value) * msPerUnit).toInt(), easing = LinearEasing))
            anim = CatAnim.Idle
        }
        suspend fun toSide() { if (abs(x.value) < .8f) runTo(if (x.value < 0) -1f else 1f) }
        suspend fun jump() { anim = CatAnim.Jump; delay(jumpMs); anim = CatAnim.Idle }
        anim = CatAnim.Idle
        toSide() // an interruption may have left it mid-stride in front of the vessel
        while (true) {
            when (Random.nextInt(100)) {
                in 0..34 -> { toSide(); delay(Random.nextLong(3_000, 8_000)) } // sit and watch
                in 35..59 -> runTo(if (x.value > 0) -1f else 1f) // stroll to the other side
                in 60..69 -> jump()
                in 70..79 -> coroutineScope { // pounce toward the vessel
                    facingLeft = x.value > 0
                    launch { x.animateTo(x.value + if (facingLeft) -.3f else .3f, tween(jumpMs.toInt())) }
                    jump()
                }
                in 80..87 -> { // zoomies: tear off one edge, burst back in from the other
                    val out = if (Random.nextBoolean()) 1.9f else -1.9f
                    runTo(out, 380); delay(Random.nextLong(600, 1_500)); x.snapTo(-out); runTo(if (out > 0) -1f else 1f, 380)
                }
                else -> { toSide(); anim = CatAnim.Sleep; delay(Random.nextLong(8_000, 15_000)); anim = CatAnim.Wake; delay(wakeMs); anim = CatAnim.Idle } // cat nap
            }
            delay(Random.nextLong(400, 1_500))
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        val catH = 150.dp
        val span = (maxWidth - catH * (89f / 99f)) / 2 // x = 1 puts the cat flush with the right edge
        val shown = override ?: anim
        // The jump frames are drawn in place; lift the sprite along an arc so it actually leaves the ground.
        val hop = remember { Animatable(0f) }
        LaunchedEffect(shown == CatAnim.Jump, replayKey) { if (shown == CatAnim.Jump) { hop.snapTo(0f); hop.animateTo(1f, tween(jumpMs.toInt(), easing = LinearEasing)) } else hop.snapTo(0f) }
        val flip = facingLeft && (shown == CatAnim.Run || shown == CatAnim.Jump) // only these frames are side-on and text-free
        Cat(shown, Modifier.height(catH).offset(x = span * x.value).graphicsLayer {
            scaleX = if (flip) -1f else 1f
            translationY = -4 * hop.value * (1 - hop.value) * 46.dp.toPx() // parabola, peaks mid-jump
        }
            .clickable(remember { MutableInteractionSource() }, null, onClick = onTap),
            replayKey = if (override != null) replayKey else null) { if (override != null) onDone() }
    }
}

private val jumpMs = CatAnim.Jump.frames.sumOf { it.second }
private val wakeMs = CatAnim.Wake.frames.sumOf { it.second }

// ---------- Vessels ----------

/** Closed or open smooth path through [pts] (fractions of size). A repeated point keeps a corner sharp. */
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
private val mug = Shape( // glass mug body; handle drawn separately
    listOf(o(.06f, .16f), o(.06f, .16f), o(.08f, .9f), o(.11f, .985f), o(.68f, .985f), o(.71f, .9f), o(.73f, .16f), o(.73f, .16f)),
    open = true, liquidTop = .24f, liquidBottom = .93f, aspect = 1.02f)
private val bottle = Shape( // generic contour bottle, no label
    mirror(listOf(o(.62f, .08f), o(.62f, .08f), o(.63f, .2f), o(.9f, .44f), o(.8f, .6f), o(.92f, .8f), o(.88f, .985f), o(.84f, .985f))),
    open = false, liquidTop = .17f, liquidBottom = .965f, aspect = .42f)

private fun shapeOf(v: Vessel) = when (v) { Vessel.Glass -> glass; Vessel.Mug -> mug; Vessel.Bottle -> bottle }
fun aspectOf(v: Vessel) = shapeOf(v).aspect

/**
 * A vessel whose liquid level shows [fill] (0..1). Liquid springs to new levels and sloshes when [slosh] changes.
 * Everything is drawn in code: waves, bubbles, crema, steam and glass highlights.
 */
@Composable
fun VesselArt(
    buddy: Buddy, fill: Float, modifier: Modifier = Modifier, slosh: Int = 0, liquid: Color = buddy.liquid,
    /** Drinks stacked bottom-up, each as a fraction of the vessel; null shows one layer of [liquid]. */
    layers: List<Pair<Drink, Float>>? = null,
    /** How fast the liquid chases [fill]: slow and lazy on Home, snappy when a finger is dragging it. */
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

        // floor shadow
        drawOval(Color.Black.copy(alpha = .07f), Offset(s.width * .08f, s.height * .955f), Size(s.width * .84f, s.height * .07f))
        // glass body
        drawPath(body, if (buddy.vessel == Vessel.Bottle) Color(0x33A8E0C0) else Color(0x40DCEBFA))

        // liquid
        val top = shape.liquidTop * s.height
        val bottom = shape.liquidBottom * s.height
        val surface = bottom - level * (bottom - top)
        val amp = s.height * (.008f + .03f * wobble.value) * if (level > .001f) 1f else 0f
        clipPath(body) {
            if (level > .001f) {
                // Layers bottom-up; the top one always reaches the (spring-animated) surface, lower boundaries ripple gently.
                val segs: List<Pair<Drink?, Float>> = layers?.takeIf { it.isNotEmpty() } ?: listOf(null to 1f)
                // Past 100% the layers shrink to fit, so the latest drink always shows on top.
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
                // depth: darker towards the bottom
                drawRect(Color.Black.copy(alpha = if (topDrink == Drink.Milk || (topDrink == null && buddy == Buddy.Milk)) .03f else .08f),
                    Offset(0f, surface + (bottom - surface) * .55f), Size(s.width, bottom))
                when {
                    topDrink == Drink.Coffee || (topDrink == null && buddy == Buddy.Coffee) ->
                        drawPath(wave(s, surface, amp, phase, surface + s.height * .035f), Color(0xFFD7A971))
                    topDrink == Drink.Milk || (topDrink == null && buddy == Buddy.Milk) ->
                        drawPath(wave(s, surface, amp, phase, surface + s.height * .02f), Color(0xFFF7F1E4))
                }
            }
            // glass base thickness
            drawRect(Color.White.copy(alpha = .35f), Offset(0f, bottom), Size(s.width, s.height - bottom))
        }

        // highlights
        val hx = s.width * if (buddy.vessel == Vessel.Bottle) .3f else .2f
        drawLine(Color.White.copy(alpha = .75f), Offset(hx, s.height * .3f), Offset(hx + s.width * .025f, s.height * .72f), stroke * 1.4f, StrokeCap.Round)
        drawCircle(Color.White.copy(alpha = .75f), stroke * .8f, Offset(hx - s.width * .005f, s.height * .22f))

        // outline
        drawPath(smooth(shape.outline, s, closed = !shape.open), rim, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        when (buddy.vessel) {
            Vessel.Glass, Vessel.Mug -> {
                val l = shape.outline.first().x * s.width; val r = shape.outline.last().x * s.width
                val y = shape.outline.first().y * s.height
                drawOval(rim, Offset(l, y - s.height * .02f), Size(r - l, s.height * .04f), style = Stroke(stroke))
            }
            Vessel.Bottle -> { // metal cap with crimp ridges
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

// ---------- Celebration ----------

/** Droplet confetti that bursts from the centre each time [key] changes (not on first composition). */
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
            // teardrop: circle plus a tip pointing back along the path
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

/** A single colour-coded droplet glyph, used for drink chips and the log. */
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
