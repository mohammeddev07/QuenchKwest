package hero.water

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import hero.water.shared.R
import kotlin.math.roundToInt

private const val FRAME_H = 495f
private const val HAT_ROOM = 105f
private const val LANTERN_ROOM = 14f

val CatOutfit.plain get() = hat == null && !lantern
val CatOutfit.stillHeight get() = if (hat == null) 1f else (FRAME_H + HAT_ROOM) / FRAME_H
val CatOutfit.stillWidth get() = if (lantern) (FRAME_W + LANTERN_ROOM) / FRAME_W else 1f

fun catStill(res: Resources, id: Int, outfit: CatOutfit, catHeight: Int): Bitmap {
    val unit = catHeight / FRAME_H
    val still = Bitmap.createBitmap(
        (FRAME_W * outfit.stillWidth * unit).roundToInt(), (catHeight * outfit.stillHeight).roundToInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(still)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    fun draw(art: Int, x: Float, y: Float, w: Float, h: Float) {
        val bitmap = BitmapFactory.decodeResource(res, art)
        canvas.drawBitmap(bitmap, null, RectF(x, y, x + w, y + h), paint)
        bitmap.recycle()
    }
    canvas.translate(0f, still.height - catHeight.toFloat())
    canvas.scale(unit, unit)
    draw(id, 0f, 0f, FRAME_W, FRAME_H)
    val spot = hatSpots[id]
    val hat = outfit.hat
    if (hat != null && spot != null) {
        canvas.save()
        canvas.translate(spot.x, spot.y)
        canvas.rotate(spot.tilt)
        canvas.scale(spot.size, spot.size)
        draw(hat.art, -BRIM_X, -BRIM_Y, HAT_W, HAT_H)
        canvas.restore()
    }
    if (outfit.lantern && id !in sideOnFrames) draw(R.drawable.cat_lantern, LANTERN_X, FLOOR - LANTERN_H, LANTERN_W, LANTERN_H)
    return still
}
