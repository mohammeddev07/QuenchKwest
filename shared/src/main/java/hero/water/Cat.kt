package hero.water

import android.content.res.Resources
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import hero.water.shared.R
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

enum class CatAnim(val loop: Boolean, vararg val frames: Pair<Int, Long>) {
    Idle(true, R.drawable.cat_i0 to 2400, R.drawable.cat_i1 to 110, R.drawable.cat_i2 to 110, R.drawable.cat_i3 to 160,
        R.drawable.cat_i0 to 1600, R.drawable.cat_i2 to 120),
    SlowBlink(false, R.drawable.cat_i1 to 150, R.drawable.cat_i2 to 230, R.drawable.cat_i3 to 560,
        R.drawable.cat_i2 to 180, R.drawable.cat_i1 to 150, R.drawable.cat_i0 to 180),
    TailSwish(false, R.drawable.cat_t0 to 100, R.drawable.cat_t1 to 200, R.drawable.cat_t0 to 100, R.drawable.cat_i0 to 200,
        R.drawable.cat_t0 to 100, R.drawable.cat_t1 to 200, R.drawable.cat_t0 to 100, R.drawable.cat_i0 to 300),
    EarTwitch(false, R.drawable.cat_e0 to 120, R.drawable.cat_i0 to 80, R.drawable.cat_e0 to 140, R.drawable.cat_i0 to 300),
    Glance(false, R.drawable.cat_g0 to 700, R.drawable.cat_g1 to 700, R.drawable.cat_i0 to 300),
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

private const val SIDE_ON_SCALE = 1.3f
internal val sideOnFrames = CatAnim.Run.frames.map { it.first }.toSet() +
    setOf(R.drawable.cat_j1, R.drawable.cat_j2, R.drawable.cat_j3, R.drawable.cat_j4, R.drawable.cat_j5)

private val frameCache = HashMap<Int, ImageBitmap>()
private fun frame(res: Resources, id: Int) = frameCache.getOrPut(id) { android.graphics.BitmapFactory.decodeResource(res, id).asImageBitmap() }

internal const val FRAME_W = 445f
internal const val HAT_W = 64f
internal const val HAT_H = 56f
internal const val BRIM_X = 32f
internal const val BRIM_Y = 45f
internal const val LANTERN_X = 372f
internal const val LANTERN_W = 84f
internal const val LANTERN_H = 149f
internal const val FLOOR = 492f
private val lanternLight = Color(0xFFFFC25A)

private fun DrawScope.art(image: ImageBitmap, x: Float, y: Float, w: Float, h: Float) = drawImage(
    image, dstOffset = IntOffset(x.roundToInt(), y.roundToInt()), dstSize = IntSize(w.roundToInt(), h.roundToInt()),
    filterQuality = FilterQuality.High,
)

private fun DrawScope.wear(id: Int, hat: ImageBitmap?, lantern: ImageBitmap?, lit: Boolean) {
    val unit = size.width / FRAME_W
    val spot = hatSpots[id]
    if (hat != null && spot != null) rotate(spot.tilt, Offset(spot.x * unit, spot.y * unit)) {
        val s = spot.size * unit
        art(hat, spot.x * unit - BRIM_X * s, spot.y * unit - BRIM_Y * s, HAT_W * s, HAT_H * s)
    }
    if (lantern != null && id !in sideOnFrames) {
        art(lantern, LANTERN_X * unit, (FLOOR - LANTERN_H) * unit, LANTERN_W * unit, LANTERN_H * unit)
        if (lit) {
            val flame = Offset((LANTERN_X + LANTERN_W / 2) * unit, (FLOOR - LANTERN_H * .38f) * unit)
            drawCircle(Brush.radialGradient(listOf(lanternLight.copy(alpha = .6f), Color.Transparent), flame, 110f * unit), 110f * unit, flame)
        }
    }
}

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
    val today = LocalDate.now()
    val outfit = remember(today) { catOutfit(today) }
    val hat = outfit.hat?.let { frame(res, it.art) }
    val lantern = if (outfit.lantern) frame(res, R.drawable.cat_lantern) else null
    val lit = LocalTime.now().hour.let { it >= 17 || it < 6 }
    Image(
        frame(res, id), contentDescription = null, modifier = modifier.aspectRatio(89f / 99f).graphicsLayer {
            val scale = if (id in sideOnFrames) SIDE_ON_SCALE else 1f
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(.5f, 1f)
        }.drawWithContent {
            drawContent()
            wear(id, hat, lantern, lit)
        },
        contentScale = ContentScale.Fit, filterQuality = FilterQuality.High,
    )
}
