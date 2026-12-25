package hero.water

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

fun exportJson(p: Profile, logs: Map<LocalDate, List<Entry>>, goalOn: (LocalDate) -> Int, today: LocalDate = LocalDate.now(), now: LocalDateTime = LocalDateTime.now()): JSONObject {
    val days = logs.toSortedMap()
    val stats = days.mapValues { (d, es) -> DayStat(es.sumOf { p.effectiveMl(it) }, goalOn(d)) }
    val hhmm = DateTimeFormatter.ofPattern("HH:mm")
    fun avg(xs: Collection<DayStat>) = if (xs.isEmpty()) 0 else xs.sumOf { it.ml } / xs.size
    val last7 = stats.filterKeys { it > today.minusDays(7) && it <= today }.values

    val streak = streakOf(days.keys, today)

    return JSONObject()
        .put("app", "QuenchKwest")
        .put("format_version", 1)
        .put("exported_at", now.withNano(0).toString())
        .put("about", "Daily hydration log. All volumes are millilitres. 'ml' is what was drunk; 'effective_ml' is ml × the " +
            "drink's hydration factor (water 1.0, coffee 0.8, …) and is what counts toward 'goal_ml'. Only days with at least " +
            "one drink are listed; a missing date means nothing was logged. Times are local 24-hour clock.")
        .put("profile", JSONObject()
            .put("sex", p.gender.label.lowercase())
            .put("weight_kg", p.weightKg)
            .put("activity_level", p.activity.label.lowercase())
            .put("climate", p.climate.label.lowercase())
            .put("wake_time", p.wake.format(hhmm))
            .put("bed_time", p.sleep.format(hhmm))
            .put("current_daily_goal_ml", p.goalMl))
        .put("hydration_factors", JSONObject().apply { Drink.entries.forEach { put(it.label, Math.round(p.hydrationOf(it) * 100) / 100.0) } })
        .put("summary", JSONObject()
            .put("days_logged", days.size)
            .put("first_day", days.keys.firstOrNull()?.toString() ?: JSONObject.NULL)
            .put("last_day", days.keys.lastOrNull()?.toString() ?: JSONObject.NULL)
            .put("current_streak_days", streak.current)
            .put("best_streak_days", streak.best)
            .put("goal_met_days", stats.values.count { it.hit })
            .put("average_effective_ml_per_logged_day", avg(stats.values))
            .put("average_effective_ml_last_7_logged_days", avg(last7)))
        .put("days", JSONArray().apply {
            for ((d, es) in days) {
                val st = stats.getValue(d)
                put(JSONObject()
                    .put("date", d.toString())
                    .put("weekday", d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH))
                    .put("goal_ml", st.goal)
                    .put("total_ml", es.sumOf { it.ml })
                    .put("effective_ml", st.ml)
                    .put("percent_of_goal", st.ml * 100 / st.goal)
                    .put("goal_met", st.hit)
                    .put("drinks", JSONArray().apply {
                        es.sortedBy { it.at }.forEach {
                            put(JSONObject().put("time", it.at.format(hhmm)).put("drink", it.drink.label)
                                .put("ml", it.ml).put("effective_ml", p.effectiveMl(it)))
                        }
                    }))
            }
        })
}

fun shareExport(c: Context, store: Store) {
    val json = exportJson(store.profile(), store.logs(), store::goalOn)
    val dir = File(c.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "quenchkwest-${LocalDate.now()}.json").apply { writeText(json.toString(2)) }
    val uri = FileProvider.getUriForFile(c, "${c.packageName}.files", file)
    val prompt = "Here is my hydration log from QuenchKwest (JSON attached). Please look at how much I drink each day, " +
        "spot patterns (time of day, weekdays, drink types), tell me how I'm doing against my goal, and give me a few " +
        "specific, practical tips to drink more consistently."
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, prompt)
        putExtra(Intent.EXTRA_SUBJECT, "QuenchKwest hydration log")
        clipData = ClipData.newRawUri(file.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    c.startActivity(Intent.createChooser(send, "Export hydration data"))
}

fun exportCsv(p: Profile, logs: Map<LocalDate, List<Entry>>, goalOn: (LocalDate) -> Int): String {
    val hhmm = DateTimeFormatter.ofPattern("HH:mm")
    val rows = buildList {
        add("date,weekday,time,drink,ml,hydration_factor,effective_ml,daily_goal_ml")
        for ((d, es) in logs.toSortedMap()) {
            val weekday = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            val goal = goalOn(d)
            for (e in es.sortedBy { it.at }) {
                val factor = "%.2f".format(Locale.US, p.hydrationOf(e.drink))
                add("$d,$weekday,${e.at.format(hhmm)},${e.drink.label},${e.ml},$factor,${p.effectiveMl(e)},$goal")
            }
        }
    }
    return rows.joinToString("\n")
}

fun shareCsvExport(c: Context, store: Store) {
    val csv = exportCsv(store.profile(), store.logs(), store::goalOn)
    val dir = File(c.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "quenchkwest-${LocalDate.now()}.csv").apply { writeText(csv) }
    val uri = FileProvider.getUriForFile(c, "${c.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "QuenchKwest hydration log")
        clipData = ClipData.newRawUri(file.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    c.startActivity(Intent.createChooser(send, "Export hydration data"))
}

fun importJson(text: String, store: Store): Int {
    val root = try {
        JSONObject(text)
    } catch (e: Exception) {
        throw IllegalArgumentException("Invalid JSON", e)
    }
    val days = root.optJSONArray("days") ?: throw IllegalArgumentException("Missing days array")
    var imported = 0
    for (i in 0 until days.length()) {
        val dayObj = days.optJSONObject(i) ?: throw IllegalArgumentException("Invalid day entry at $i")
        val dateStr = dayObj.optString("date", "")
        val date = try {
            LocalDate.parse(dateStr)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid date: $dateStr", e)
        }
        val drinks = dayObj.optJSONArray("drinks") ?: throw IllegalArgumentException("Missing drinks array for $date")
        val existing = store.day(date)
        val unmatched = existing.toMutableList()
        var merged = existing
        var addedForDay = 0
        for (j in 0 until drinks.length()) {
            val item = drinks.optJSONObject(j) ?: continue
            val timeStr = item.optString("time", "")
            val time = runCatching { LocalTime.parse(timeStr) }.getOrNull() ?: continue
            val label = item.optString("drink", "")
            val drink = Drink.entries.firstOrNull {
                it.label.equals(label, ignoreCase = true) || it.name.equals(label, ignoreCase = true)
            } ?: continue
            val ml = item.optInt("ml", 0)
            if (ml <= 0) continue
            val matchIdx = unmatched.indexOfFirst {
                it.at.hour == time.hour && it.at.minute == time.minute && it.drink == drink && it.ml == ml
            }
            if (matchIdx >= 0) {
                unmatched.removeAt(matchIdx)
            } else {
                merged = replaceEntry(merged, null, Entry(time, drink, ml))
                addedForDay++
                imported++
            }
        }
        if (addedForDay > 0) {
            val goal = dayObj.optInt("goal_ml", store.goalOn(date)).coerceIn(1000, 7000)
            store.putDay(date, encode(merged), goal)
        }
    }
    return imported
}

fun importFromUri(c: Context, uri: Uri, store: Store): Int {
    val stream = c.contentResolver.openInputStream(uri) ?: throw IllegalArgumentException("Could not open file")
    val text = stream.use { it.bufferedReader(Charsets.UTF_8).readText() }
    return importJson(text, store)
}
