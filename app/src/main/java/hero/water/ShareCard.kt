package hero.water

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private data class CardDay(val date: LocalDate, val ml: Int, val goal: Int)

fun shareWeeklyCard(
    c: Context,
    p: Profile,
    logs: Map<LocalDate, List<Entry>>,
    goalOn: (LocalDate) -> Int,
    streak: Streak,
    today: LocalDate = LocalDate.now(),
) {
    val bmp = renderWeeklyCard(c, p, logs, goalOn, streak, today)
    val dir = File(c.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "quenchkwest-card-$today.png")
    FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()
    val uri = FileProvider.getUriForFile(c, "${c.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "QuenchKwest weekly summary")
        clipData = ClipData.newRawUri(file.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    c.startActivity(Intent.createChooser(send, "Share weekly card"))
}

private fun renderWeeklyCard(
    c: Context,
    p: Profile,
    logs: Map<LocalDate, List<Entry>>,
    goalOn: (LocalDate) -> Int,
    streak: Streak,
    today: LocalDate,
): Bitmap {
    val w = 1080
    val h = 1350
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val dark = p.dark
    val accent = p.buddy.accent.toArgb()
    val barColor = fillColor(p.buddy).toArgb()
    val bgOuter = if (dark) Color.parseColor("#111620") else Color.parseColor("#F5EFE4")
    val cardBg = if (dark) Color.parseColor("#1B2230") else Color.parseColor("#FFFDF9")
    val surfaceSoft = if (dark) Color.parseColor("#252E40") else Color.parseColor("#F3ECE0")
    val ink = if (dark) Color.parseColor("#F5F2EB") else Color.parseColor("#1D1B18")
    val muted = if (dark) Color.parseColor("#A4AEC0") else Color.parseColor("#6E655A")
    val gold = Color.parseColor("#FFB833")

    val days = (6L downTo 0L).map { offset ->
        val d = today.minusDays(offset)
        val ml = logs[d].orEmpty().sumOf { p.effectiveMl(it) }
        CardDay(d, ml, goalOn(d).coerceAtLeast(1))
    }
    val weekTotal = days.sumOf { it.ml }
    val goalsHit = days.count { it.ml >= it.goal }
    val avg = weekTotal / 7
    val refGoal = goalOn(today).coerceAtLeast(1)

    canvas.drawColor(bgOuter)

    val cardRect = RectF(44f, 44f, w - 44f, h - 44f)
    val cardRadius = 56f

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg }
    canvas.drawRoundRect(cardRect, cardRadius, cardRadius, fillPaint)

    canvas.save()
    val clipPath = Path().apply { addRoundRect(cardRect, cardRadius, cardRadius, Path.Direction.CW) }
    canvas.clipPath(clipPath)
    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    canvas.drawRect(cardRect.left, cardRect.top, cardRect.right, cardRect.top + 22f, headerPaint)
    canvas.restore()

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.STROKE
        strokeWidth = 6f
        alpha = if (dark) 180 else 140
    }
    canvas.drawRoundRect(cardRect, cardRadius, cardRadius, borderPaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        textSize = 44f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("QuenchKwest · ${p.buddy.cat}", 104f, 160f, titlePaint)

    val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = muted
        textSize = 34f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    canvas.drawText("Last 7 days", 104f, 214f, subtitlePaint)

    val catRes = if (goalsHit >= 4) hero.water.shared.R.drawable.cat_j2 else hero.water.shared.R.drawable.cat_i0
    BitmapFactory.decodeResource(c.resources, catRes)?.let { catBmp ->
        val catH = 220f
        val catW = catH * catBmp.width / catBmp.height.coerceAtLeast(1)
        val catRect = RectF(w - 104f - catW, 108f, w - 104f, 108f + catH)
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(catBmp, null, catRect, bmpPaint)
        catBmp.recycle()
    }

    val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textSize = 92f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("${streak.current} day streak", 104f, 366f, heroPaint)

    val bestPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = muted
        textSize = 38f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    canvas.drawText("Best: ${streak.best} days", 104f, 424f, bestPaint)

    val chartBox = RectF(104f, 492f, w - 104f, 1016f)
    val chartBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfaceSoft }
    canvas.drawRoundRect(chartBox, 36f, 36f, chartBgPaint)

    val chartLeft = chartBox.left + 52f
    val chartRight = chartBox.right - 52f
    val chartTop = chartBox.top + 68f
    val chartBottom = chartBox.bottom - 92f
    val chartHeight = chartBottom - chartTop

    val maxScale = maxOf(days.maxOf { maxOf(it.ml, it.goal) }, refGoal, 1) * 1.12f
    val goalY = chartBottom - (refGoal / maxScale) * chartHeight

    val goalLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = muted
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        alpha = 180
        pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
    }
    val goalPath = Path().apply {
        moveTo(chartLeft, goalY)
        lineTo(chartRight, goalY)
    }
    canvas.drawPath(goalPath, goalLinePaint)

    val goalLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = muted
        textSize = 26f
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    canvas.drawText("Goal ${p.units.format(refGoal)}", chartRight, goalY - 12f, goalLabelPaint)

    val slotW = (chartRight - chartLeft) / 7f
    val barW = slotW * 0.52f
    val barBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (dark) Color.parseColor("#323D52") else Color.parseColor("#E5DDD0")
    }
    val barFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val dayLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 32f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    days.forEachIndexed { idx, day ->
        val cx = chartLeft + slotW * idx + slotW / 2f
        val left = cx - barW / 2f
        val right = cx + barW / 2f

        canvas.drawRoundRect(RectF(left, chartTop, right, chartBottom), 18f, 18f, barBgPaint)

        if (day.ml > 0) {
            val hBar = ((day.ml / maxScale) * chartHeight).coerceAtLeast(20f)
            val top = (chartBottom - hBar).coerceAtLeast(chartTop)
            barFillPaint.color = if (day.ml >= day.goal) accent else barColor
            barFillPaint.alpha = if (day.ml >= day.goal) 255 else 190
            canvas.drawRoundRect(RectF(left, top, right, chartBottom), 18f, 18f, barFillPaint)
            if (day.ml >= day.goal) {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold }
                canvas.drawCircle(cx, top - 16f, 7f, dotPaint)
            }
        }

        val letter = day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH)
        dayLabelPaint.color = if (day.date == today) accent else muted
        canvas.drawText(letter, cx, chartBottom + 54f, dayLabelPaint)
    }

    val pillsTop = 1068f
    val pillsBottom = 1236f
    val gap = 24f
    val pillW = (w - 208f - gap * 2f) / 3f
    val pills = listOf(
        p.units.format(weekTotal) to "Total volume",
        "$goalsHit / 7 goals" to "Goals hit",
        p.units.format(avg) to "Daily average",
    )

    val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfaceSoft }
    val pillValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textSize = 38f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val pillLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = muted
        textSize = 28f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    pills.forEachIndexed { idx, (value, label) ->
        val left = 104f + idx * (pillW + gap)
        val rect = RectF(left, pillsTop, left + pillW, pillsBottom)
        canvas.drawRoundRect(rect, 28f, 28f, pillBgPaint)
        val cx = rect.centerX()
        canvas.drawText(value, cx, pillsTop + 76f, pillValuePaint)
        canvas.drawText(label, cx, pillsTop + 126f, pillLabelPaint)
    }

    return bmp
}
