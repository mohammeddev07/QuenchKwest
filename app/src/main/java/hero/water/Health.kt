package hero.water

import android.content.Context
import android.content.pm.PackageManager
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.TimeInstantRangeFilter
import android.health.connect.datatypes.HydrationRecord
import android.health.connect.datatypes.Metadata
import android.health.connect.datatypes.units.Volume
import android.os.Build
import android.os.OutcomeReceiver
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.runtime.mutableStateOf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object Health {
    const val PERMISSION = "android.permission.health.WRITE_HYDRATION"
    val supported get() = BuildConfig.HEALTH_CONNECT_ENABLED && Build.VERSION.SDK_INT >= 34
    val behind = mutableStateOf(false)
    private val queue = Executors.newSingleThreadExecutor()

    fun granted(c: Context) = supported && c.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun mirror(c: Context, d: LocalDate) {
        if (!BuildConfig.HEALTH_CONNECT_ENABLED || Build.VERSION.SDK_INT < 34) return
        job(c) { app, hc ->
            val zone = ZoneId.systemDefault()
            replace(hc, d.atStartOfDay(zone).toInstant(), d.plusDays(1).atStartOfDay(zone).toInstant(), mapOf(d to Store(app).day(d)))
        }
    }

    fun mirrorAll(c: Context) {
        if (!BuildConfig.HEALTH_CONNECT_ENABLED || Build.VERSION.SDK_INT < 34) return
        job(c) { app, hc ->
            Store(app).healthBehind = false
            replace(hc, Instant.EPOCH, Instant.now().plusSeconds(86_400), Store(app).logs())
        }
    }

    fun catchUp(c: Context) {
        if (!supported) return
        val store = Store(c)
        behind.value = store.healthBehind
        if (store.health && store.healthBehind && granted(c)) mirrorAll(c)
    }

    fun retry(c: Context) {
        if (supported && granted(c)) mirrorAll(c)
    }

    fun after(block: () -> Unit) {
        if (supported) queue.execute(block) else block()
    }

    @RequiresApi(34)
    private fun job(c: Context, block: (Context, HealthConnectManager) -> Unit) {
        val app = c.applicationContext
        queue.execute {
            runCatching { block(app, app.getSystemService(HealthConnectManager::class.java)!!) }
                .onFailure { Log.w("QuenchKwest", "Health Connect write failed", it); Store(app).healthBehind = true }
        }
    }

    @RequiresApi(34)
    private fun replace(hc: HealthConnectManager, from: Instant, to: Instant, days: Map<LocalDate, List<Entry>>) {
        await<Void> { run, done -> hc.deleteRecords(HydrationRecord::class.java, TimeInstantRangeFilter.Builder().setStartTime(from).setEndTime(to).build(), run, done) }
        val now = Instant.now()
        val records = days.flatMap { (d, entries) ->
            entries.mapNotNull { e ->
                val at = d.atTime(e.at).atZone(ZoneId.systemDefault()).toInstant()
                if (at > now) null
                else HydrationRecord.Builder(Metadata.Builder().setClientRecordId("$d/${e.at.toSecondOfDay()},${e.drink.name},${e.ml}").build(), at, at.plusMillis(1), Volume.fromLiters(e.effectiveMl / 1000.0)).build()
            }
        }
        records.chunked(500).forEach { chunk -> await { run, done -> hc.insertRecords(chunk, run, done) } }
    }

    @RequiresApi(34)
    internal fun <T> await(call: (Executor, OutcomeReceiver<T, HealthConnectException>) -> Unit) {
        val latch = CountDownLatch(1)
        var error: Exception? = null
        call(Executor { it.run() }, object : OutcomeReceiver<T, HealthConnectException> {
            override fun onResult(result: T) = latch.countDown()
            override fun onError(e: HealthConnectException) { error = e; latch.countDown() }
        })
        check(latch.await(30, TimeUnit.SECONDS)) { "Health Connect timed out" }
        error?.let { throw it }
    }
}
