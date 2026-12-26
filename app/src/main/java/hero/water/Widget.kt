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
import java.time.LocalDate
import java.time.LocalTime

data class WidgetState(val percent: Int, val total: String, val button: String)

fun widgetState(p: Profile, drank: Int, drink: Drink, ml: Int) = WidgetState(
    percentOf(drank, p.goalMl),
    "${p.units.amount(drank)} of ${p.units.format(p.goalMl)}",
    "+ ${p.units.format(ml)} ${drink.label.lowercase()}",
)

private fun secondaryDrink(p: Profile, last: Pair<Drink, Int>): Pair<Drink, Int> =
    if (last.first != Drink.Water) last
    else p.presets.firstOrNull { it.drink != Drink.Water }?.let { it.drink to it.ml } ?: (Drink.Water to p.units.guide.last())

private fun catDrawable(mood: CatMood) = when (mood) {
    CatMood.Asleep -> hero.water.shared.R.drawable.cat_z0
    CatMood.Dozy -> hero.water.shared.R.drawable.cat_z10
    CatMood.Content -> hero.water.shared.R.drawable.cat_i0
    CatMood.Thrilled -> hero.water.shared.R.drawable.cat_j2
}

class Widget : AppWidgetProvider() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != ADD && i.action != ADD_WATER) return super.onReceive(c, i)
        val store = Store(c)
        if (!store.onboarded) return
        val p = store.profile()
        val goal = store.goalOn(LocalDate.now())
        if (i.action == ADD_WATER) {
            store.addNow(Drink.Water, p.units.usual, goal)
        } else {
            val (drink, ml) = secondaryDrink(p, store.last)
            store.addNow(drink, ml, goal)
        }
        val pending = goAsync()
        Health.after { pending.finish() }
    }

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = refresh(c)

    companion object {
        private const val ADD = "hero.water.WIDGET_ADD"
        private const val WIDGET_CAT_PX = 300
        private const val ADD_WATER = "hero.water.WIDGET_ADD_WATER"

        fun refresh(c: Context) {
            val manager = AppWidgetManager.getInstance(c) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(c, Widget::class.java))
            if (ids.isEmpty()) return
            val store = Store(c)
            val v = RemoteViews(c.packageName, R.layout.widget)
            v.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            val ready = store.onboarded
            listOf(R.id.cat, R.id.percent, R.id.bar, R.id.add_water, R.id.add).forEach { v.setViewVisibility(it, if (ready) View.VISIBLE else View.GONE) }
            if (!ready) v.setTextViewText(R.id.total, "Open QuenchKwest to set up")
            else {
                val p = store.profile()
                val goal = store.goalOn(LocalDate.now())
                val todayProfile = p.copy(goalMl = goal)
                val drank = store.today().sumOf { it.effectiveMl }
                val (drink, ml) = secondaryDrink(p, store.last)
                val s = widgetState(todayProfile, drank, drink, ml)
                val accent = p.buddy.accent.toArgb()
                val mood = moodOf(todayProfile, drank, LocalTime.now())
                val outfit = catOutfit(LocalDate.now())
                if (outfit.plain) v.setImageViewResource(R.id.cat, catDrawable(mood))
                else v.setImageViewBitmap(R.id.cat, catStill(c.resources, catDrawable(mood), outfit, WIDGET_CAT_PX))
                v.setTextViewText(R.id.title, p.buddy.cat)
                v.setTextViewText(R.id.percent, "${s.percent}%")
                v.setTextColor(R.id.percent, accent)
                v.setProgressBar(R.id.bar, 100, s.percent.coerceAtMost(100), false)
                v.setColorStateList(R.id.bar, "setProgressTintList", ColorStateList.valueOf(accent))
                v.setTextViewText(R.id.total, s.total)
                v.setTextViewText(R.id.add_water, "+ ${p.units.format(p.units.usual)} water")
                v.setColorStateList(R.id.add_water, "setBackgroundTintList", ColorStateList.valueOf(accent))
                v.setOnClickPendingIntent(R.id.add_water, PendingIntent.getBroadcast(c, 2, Intent(c, Widget::class.java).setAction(ADD_WATER), PendingIntent.FLAG_IMMUTABLE))
                v.setTextViewText(R.id.add, s.button)
                v.setColorStateList(R.id.add, "setBackgroundTintList", ColorStateList.valueOf(0xFF475569.toInt()))
                v.setOnClickPendingIntent(R.id.add, PendingIntent.getBroadcast(c, 1, Intent(c, Widget::class.java).setAction(ADD), PendingIntent.FLAG_IMMUTABLE))
            }
            manager.updateAppWidget(ids, v)
        }
    }
}
