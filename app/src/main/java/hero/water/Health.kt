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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Write-only copy of the drink log in Health Connect (Android 14+), in counted (hydration-adjusted) ml so totals match.
 * One thread, one call at a time: a "replace this day" can never interleave with another and duplicate drinks.
 * A failed write is logged and made up for by [catchUp]; logging a drink never waits on this.
 */
object Health {
    const val PERMISSION = "android.permission.health.WRITE_HYDRATION"
    val supported get() = Build.VERSION.SDK_INT >= 34
    private val queue = Executors.newSingleThreadExecutor()

    fun granted(c: Context) = supported && c.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** Replaces what Health Connect holds from this app for one day with the day's log as it is when the job runs. */
    fun mirror(c: Context, d: LocalDate) = job(c) { app, hc ->
        val zone = ZoneId.systemDefault()
        replace(hc, d.atStartOfDay(zone).toInstant(), d.plusDays(1).atStartOfDay(zone).toInstant(), mapOf(d to Store(app).day(d)))
    }

    /** The whole history, for when sharing is switched on. */
    fun mirrorAll(c: Context) = job(c) { app, hc ->
        Store(app).healthBehind = false // a failure below sets it again
        replace(hc, Instant.EPOCH, Instant.now().plusSeconds(86_400), Store(app).logs())
    }

    /** On app start: resends everything if sharing is on and something was missed. */
    fun catchUp(c: Context) {
        val store = Store(c)
        if (store.health && store.healthBehind && granted(c)) mirrorAll(c)
    }

    /** Runs [block] once everything queued so far has finished, e.g. to let a broadcast receiver go. */
    fun after(block: () -> Unit) = queue.execute(block)

    private fun job(c: Context, block: (Context, HealthConnectManager) -> Unit) {
        if (!supported) return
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
                if (at > now) null // one future time (after a time-zone change) would fail the whole batch
                // The id makes a resend replace the record, so a write that lands late can't leave a second copy.
                else HydrationRecord.Builder(Metadata.Builder().setClientRecordId("$d/${e.at.toSecondOfDay()},${e.drink.name},${e.ml}").build(), at, at.plusMillis(1), Volume.fromLiters(e.effectiveMl / 1000.0)).build()
            }
        }
        records.chunked(500).forEach { chunk -> await { run, done -> hc.insertRecords(chunk, run, done) } }
    }

    // T is left nullable on purpose: a successful delete answers onResult(null).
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
