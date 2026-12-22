package hero.water

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke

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
