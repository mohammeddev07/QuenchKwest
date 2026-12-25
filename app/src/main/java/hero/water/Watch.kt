package hero.water

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.core.net.toUri
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

object Watch {
    private val queue = Executors.newSingleThreadExecutor()

    private fun ids(c: Context) = c.getSharedPreferences("watch", Context.MODE_PRIVATE)

    private fun publish(c: Context) = Wearable.getDataClient(c).putDataItem(
        PutDataRequest.create(PHONE_STATE).setData(encodeState(state(c)).toByteArray()).setUrgent())

    private fun state(c: Context): PhoneState {
        val store = Store(c)
        val p = store.profile()
        val today = LocalDate.now()
        val (drink, ml) = store.last
        val seen = ids(c)
        return PhoneState(
            ready = store.onboarded, date = today, log = store.rawDay(today).first, goalMl = p.goalMl, wake = p.wake, sleep = p.sleep,
            units = p.units, streak = currentStreak(store.logs().keys, today), drink = drink, ml = ml,
            handled = seen.getStringSet("handled", emptySet())!!.toSet(), undone = seen.getStringSet("undone", emptySet())!!.toSet(),
            hiddenDrinks = p.hiddenDrinks,
        )
    }

    fun push(c: Context) {
        publish(c)
    }

    fun catchUp(c: Context) {
        val app = c.applicationContext
        push(app)
        queue.execute { receive(app) }
    }

    @Synchronized
    fun receive(c: Context) {
        try {
            val client = Wearable.getDataClient(c)
            val items = Tasks.await(client.getDataItems("wear://*/watch/".toUri(), DataClient.FILTER_PREFIX)).use { buffer ->
                buffer.map { it.uri to (it.data?.decodeToString() ?: "") }
            }
            if (items.isEmpty() || !Store(c).onboarded) return
            fun read(prefix: String) = items.filter { it.first.path!!.startsWith(prefix) }
                .mapNotNull { (uri, text) -> decodeDrink(uri.lastPathSegment!!, text) }
            runBlocking(Dispatchers.Main) { apply(c, read(WATCH_DRINKS), read(WATCH_UNDOS)) }
            Tasks.await(publish(c))
            items.forEach { (uri, _) -> Tasks.await(client.deleteDataItems(uri)) }
        } catch (e: Exception) {
            Log.w("QuenchKwest", "Watch sync will retry", e)
        }
    }

    private fun apply(c: Context, drinks: List<WatchDrink>, undos: List<WatchDrink>) {
        val seen = ids(c)
        val inbox = sortInbox(drinks, undos, seen.getStringSet("handled", emptySet())!!, seen.getStringSet("undone", emptySet())!!)
        seen.edit(commit = true) { putStringSet("handled", inbox.handled).putStringSet("undone", inbox.undone) }
        val store = Store(c)
        fun goal(d: LocalDate) = if (d == LocalDate.now()) store.profile().goalMl else store.goalOn(d)
        inbox.add.forEach { store.change(it.date, null, it.entry, goal(it.date)) }
        inbox.remove.forEach { store.change(it.date, it.entry, null, goal(it.date)) }
        inbox.add.filter { it.date == LocalDate.now() }.maxByOrNull { it.id }?.let { store.last = it.entry.drink to it.entry.ml }
        if (inbox.add.isNotEmpty() || inbox.remove.isNotEmpty()) Sync.version.intValue++
    }
}

class WatchService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        Watch.receive(applicationContext)
        val written = CountDownLatch(1)
        Health.after { written.countDown() }
        written.await(10, TimeUnit.SECONDS)
    }
}
