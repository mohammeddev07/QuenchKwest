package hero.water

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import kotlin.math.roundToInt

data class WidgetState(val percent: Int, val total: String, val button: String)

fun widgetState(p: Profile, drank: Int, drink: Drink, ml: Int) = WidgetState(
    (drank * 100f / p.goalMl).roundToInt(),
    "${p.units.amount(drank)} of ${p.units.format(p.goalMl)}",
    "+ ${p.units.format(ml)} ${drink.label.lowercase()}",
)

/** Home screen widget: today's progress and one button that logs the last drink again. */
class Widget : AppWidgetProvider() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != ADD) return super.onReceive(c, i)
        val store = Store(c)
        if (!store.onboarded) return
        val (drink, ml) = store.last
        store.addNow(drink, ml, store.profile().goalMl) // saving redraws the widget
        val pending = goAsync() // keeps the process alive until Health Connect has the drink
        Health.after { pending.finish() }
    }

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = refresh(c)

    companion object {
        private const val ADD = "hero.water.WIDGET_ADD"

        fun refresh(c: Context) {
            val manager = AppWidgetManager.getInstance(c) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(c, Widget::class.java))
            if (ids.isEmpty()) return
            val store = Store(c)
            val v = RemoteViews(c.packageName, R.layout.widget)
            v.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            val ready = store.onboarded
            listOf(R.id.percent, R.id.bar, R.id.add).forEach { v.setViewVisibility(it, if (ready) View.VISIBLE else View.GONE) }
            if (!ready) v.setTextViewText(R.id.total, "Open QuenchKwest to set up")
            else {
                val p = store.profile()
                val (drink, ml) = store.last
                val s = widgetState(p, store.today().sumOf { it.effectiveMl }, drink, ml)
                val accent = p.buddy.accent.toArgb()
                v.setTextViewText(R.id.title, p.buddy.cat)
                v.setTextViewText(R.id.percent, "${s.percent}%")
                v.setTextColor(R.id.percent, accent)
                v.setProgressBar(R.id.bar, 100, s.percent.coerceAtMost(100), false)
                v.setColorStateList(R.id.bar, "setProgressTintList", ColorStateList.valueOf(accent))
                v.setTextViewText(R.id.total, s.total)
                v.setTextViewText(R.id.add, s.button)
                v.setColorStateList(R.id.add, "setBackgroundTintList", ColorStateList.valueOf(accent))
                v.setOnClickPendingIntent(R.id.add, PendingIntent.getBroadcast(c, 0, Intent(c, Widget::class.java).setAction(ADD), PendingIntent.FLAG_IMMUTABLE))
            }
            manager.updateAppWidget(ids, v)
        }
    }
}
