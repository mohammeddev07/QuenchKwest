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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import hero.water.shared.R
import kotlinx.coroutines.delay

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
