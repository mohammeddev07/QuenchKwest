package hero.water

import android.content.Context
import androidx.wear.tiles.TileService
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

data class Held(val state: PhoneState?, val drinks: List<WatchDrink>, val undos: List<WatchDrink>) {
    fun day(now: LocalDateTime) = state?.takeIf { it.ready }?.let { watchDay(it, drinks, undos, now) }
    fun knows(id: String) = drinks.any { it.id == id } || state?.handled?.contains(id) == true
    fun undid(id: String) = undos.any { it.id == id } || state?.undone?.contains(id) == true
}

fun newDrinkId() = "${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}"

class WatchLink(context: Context) {
    private val app = context.applicationContext
    val client = Wearable.getDataClient(app)

    suspend fun held(): Held = runInterruptible(Dispatchers.IO) {
        val items = Tasks.await(client.dataItems).use { buffer -> buffer.map { it.uri.path.orEmpty() to (it.data?.decodeToString() ?: "") } }
        fun drinks(prefix: String) = items.filter { it.first.startsWith(prefix) }.mapNotNull { (path, text) -> decodeDrink(path.removePrefix(prefix), text) }
        Held(items.firstOrNull { it.first == PHONE_STATE }?.let { decodeState(it.second) }, drinks(WATCH_DRINKS), drinks(WATCH_UNDOS))
    }

    suspend fun add(drink: Drink, ml: Int, id: String = newDrinkId()) =
        WatchDrink(id, LocalDate.now(), Entry(LocalTime.now().withNano(0), drink, ml)).also { put(WATCH_DRINKS, it) }

    suspend fun undo(drink: WatchDrink) = put(WATCH_UNDOS, drink)

    private suspend fun put(prefix: String, drink: WatchDrink) {
        runInterruptible(Dispatchers.IO) {
            Tasks.await(client.putDataItem(PutDataRequest.create(prefix + drink.id).setData(encodeDrink(drink).toByteArray()).setUrgent()))
        }
        refreshTile(app)
    }
}

fun refreshTile(c: Context) = TileService.getUpdater(c).requestUpdate(WatchTile::class.java)

class PhoneListener : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) = refreshTile(this)
}
