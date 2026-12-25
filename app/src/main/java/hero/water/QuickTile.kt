package hero.water

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import java.time.LocalDate

class QuickTile : TileService() {
    override fun onStartListening() {
        update()
    }

    override fun onClick() {
        val store = Store(this)
        if (!store.onboarded) {
            val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
            return
        }
        val p = store.profile()
        val ml = store.today().lastOrNull { it.drink == Drink.Water }?.ml ?: p.units.usual
        store.addNow(Drink.Water, ml, store.goalOn(LocalDate.now()))
        update()
    }

    private fun update() {
        val tile = qsTile ?: return
        val store = Store(this)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_notif_droplet)
        if (!store.onboarded) {
            tile.state = Tile.STATE_INACTIVE
            tile.label = "Log water"
            tile.subtitle = "Open QuenchKwest"
        } else {
            val p = store.profile()
            val today = store.today()
            val ml = today.lastOrNull { it.drink == Drink.Water }?.ml ?: p.units.usual
            val drank = today.sumOf { it.effectiveMl }
            val goal = store.goalOn(LocalDate.now())
            tile.state = Tile.STATE_ACTIVE
            tile.label = "Add ${p.units.format(ml)}"
            tile.subtitle = "${percentOf(drank, goal)}% today"
        }
        tile.updateTile()
    }

    companion object {
        fun refresh(c: Context) {
            runCatching { requestListeningState(c, ComponentName(c, QuickTile::class.java)) }
        }
    }
}
