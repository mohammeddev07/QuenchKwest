package hero.water

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val NightInkEdge = Color(0xFF0A0E17)
private val LightInkEdge = Color(0xFFFFF2DF)
private val InkEasing = CubicBezierEasing(0.18f, 0.88f, 0.28f, 1f)

internal fun inkMaxRadius(origin: Offset, size: Size): Float {
    val dx = maxOf(origin.x, size.width - origin.x)
    val dy = maxOf(origin.y, size.height - origin.y)
    return hypot(dx, dy)
}

internal fun inkRadiusAt(angle: Float, baseRadius: Float, progress: Float, seed: Float): Float {
    if (baseRadius <= 0f) return 0f
    val wobbleEnv = sin(progress.coerceIn(0f, 1f) * PI).toFloat()
    val drift = progress * 1.4f
    val wave =
        0.40f * sin(3f * angle + seed + drift) +
        0.26f * sin(5f * angle - seed * 1.3f - drift * 0.8f) +
        0.18f * sin(7f * angle + seed * 0.7f + drift * 1.2f) +
        0.10f * sin(11f * angle - seed * 1.9f + drift * 0.6f) +
        0.06f * sin(13f * angle + seed * 2.1f - drift)
    return baseRadius * (1f + 0.13f * wobbleEnv * wave)
}

internal fun buildInkPath(path: Path, origin: Offset, maxRadius: Float, progress: Float, seed: Float, steps: Int = 120) {
    path.rewind()
    val baseRadius = maxRadius * 1.05f * progress.coerceIn(0f, 1f)
    if (baseRadius <= 0.5f) return
    val step = (2.0 * PI / steps).toFloat()
    for (i in 0 until steps) {
        val angle = i * step
        val r = inkRadiusAt(angle, baseRadius, progress, seed)
        val x = origin.x + r * cos(angle)
        val y = origin.y + r * sin(angle)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
}

@Composable
fun InkRevealHost(
    dark: Boolean,
    onToggle: (Boolean) -> Unit,
    content: @Composable (toggleTheme: (Offset) -> Unit) -> Unit,
) {
    val ctx = LocalContext.current
    val calm = remember {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val scope = rememberCoroutineScope()
    val captureLayer = rememberGraphicsLayer()
    val inkPath = remember { Path() }
    val progress = remember { Animatable(1f) }
    var snapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var revealOrigin by remember { mutableStateOf(Offset.Zero) }
    var revealDark by remember { mutableStateOf(dark) }
    var revealSeed by remember { mutableFloatStateOf(0.7f) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var job by remember { mutableStateOf<Job?>(null) }

    val currentDark by rememberUpdatedState(dark)
    val currentOnToggle by rememberUpdatedState(onToggle)

    fun toggle(origin: Offset) {
        val nextDark = !currentDark
        if (calm || rootSize.width <= 0 || rootSize.height <= 0) {
            currentOnToggle(nextDark)
            return
        }
        job?.cancel()
        job = scope.launch {
            val shot = captureLayer.toImageBitmap()
            snapshot = shot
            revealOrigin = origin
            revealDark = nextDark
            revealSeed = (revealSeed + 2.39996f) % 62.83185f
            progress.snapTo(0f)
            currentOnToggle(nextDark)
            progress.animateTo(1f, tween(720, easing = InkEasing))
            snapshot = null
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { rootSize = it }
            .drawWithContent {
                captureLayer.record { this@drawWithContent.drawContent() }
                drawLayer(captureLayer)
            },
    ) {
        val shot = snapshot
        if (shot != null) {
            Image(
                bitmap = shot,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (shot == null) {
                        drawContent()
                    } else {
                        val t = progress.value
                        val maxR = inkMaxRadius(revealOrigin, size)
                        buildInkPath(inkPath, revealOrigin, maxR, t, revealSeed)
                        clipPath(inkPath) {
                            this@drawWithContent.drawContent()
                        }
                        if (t > 0.005f && t < 0.995f) {
                            val edgeAlpha = (1f - t).coerceIn(0f, 1f) * 0.45f
                            val edgeColor = if (revealDark) NightInkEdge else LightInkEdge
                            drawPath(inkPath, edgeColor.copy(alpha = edgeAlpha * 0.4f), style = Stroke(width = 22.dp.toPx()))
                            drawPath(inkPath, edgeColor.copy(alpha = edgeAlpha * 0.7f), style = Stroke(width = 10.dp.toPx()))
                            drawPath(inkPath, edgeColor.copy(alpha = edgeAlpha), style = Stroke(width = 3.dp.toPx()))
                        }
                    }
                },
        ) {
            content(::toggle)
        }
    }
}
