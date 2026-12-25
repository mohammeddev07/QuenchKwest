package hero.water

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.ConcurrentHashMap

private val dayKey = Regex("""(log|goal|marks|at)_\d{4}-\d{2}-\d{2}""")

private fun SharedPreferences.Editor.putDays(from: SharedPreferences) = apply {
    for ((key, value) in from.all) if (dayKey.matches(key)) when (value) {
        is String -> putString(key, value)
        is Int -> putInt(key, value)
        is Long -> putLong(key, value)
    }
}

fun swapAccount(p: SharedPreferences, shelf: (String) -> SharedPreferences, uid: String): Boolean {
    val owner = p.getString("owner_uid", null) ?: p.getString("synced_uid", null)
    if (owner == null || owner == uid) {
        p.edit().putString("owner_uid", uid).apply()
        return false
    }
    check(shelf(owner).edit().clear().putDays(p).commit()) { "Couldn't set aside the previous account's days" }
    val next = p.edit()
    p.all.keys.filter(dayKey::matches).forEach(next::remove)
    check(next.remove("synced_uid").putString("owner_uid", uid).putDays(shelf(uid)).commit()) { "Couldn't switch accounts" }
    return true
}

class Store(context: Context) {
    private val app = context.applicationContext
    private val p = context.getSharedPreferences("hero", Context.MODE_PRIVATE)

    val onboarded get() = p.getBoolean("onboarded", false)

    fun profile(): Profile {
        val units = Units.entries.firstOrNull { it.name == p.getString("units", null) } ?: Units.Ml
        return Profile(
            buddy = Buddy.valueOf(p.getString("buddy", Buddy.Water.name)!!),
            gender = Gender.valueOf(p.getString("gender", Gender.Female.name)!!),
            weightKg = p.getInt("weight", 65),
            activity = Activity.valueOf(p.getString("activity", Activity.Active.name)!!),
            climate = Climate.valueOf(p.getString("climate", Climate.Mild.name)!!),
            wake = LocalTime.ofSecondOfDay(p.getInt("wake", 7 * 3600).toLong()),
            sleep = LocalTime.ofSecondOfDay(p.getInt("sleep", 23 * 3600).toLong()),
            goalMl = p.getInt("goal", 2200),
            reminders = p.getBoolean("reminders", false),
            units = units,
            lb = p.getBoolean("lb", units == Units.FlOz),
            dark = p.getBoolean("dark", false),
            presets = decodePresets(p.getString("presets", "") ?: ""),
            hiddenDrinks = decodeHiddenDrinks(p.getString("hidden_drinks", "") ?: ""),
            hydrationOverrides = decodeHydrationOverrides(p.getString("hydration_overrides", "") ?: ""),
        )
    }

    fun save(pr: Profile, at: Long = System.currentTimeMillis(), push: Boolean = true) {
        val prior = profile()
        if (pr.units != prior.units && p.contains("last_ml")) p.edit().putInt("last_ml", pr.units.adopt(p.getInt("last_ml", 250))).apply()
        p.edit()
        .putBoolean("onboarded", true).putLong("profile_at", at)
        .putString("buddy", pr.buddy.name).putString("gender", pr.gender.name).putInt("weight", pr.weightKg)
        .putString("activity", pr.activity.name).putString("climate", pr.climate.name)
        .putInt("wake", pr.wake.toSecondOfDay()).putInt("sleep", pr.sleep.toSecondOfDay())
        .putInt("goal", pr.goalMl).putBoolean("reminders", pr.reminders).putString("units", pr.units.name).putBoolean("lb", pr.lb).putBoolean("dark", pr.dark)
        .putString("presets", encodePresets(pr.presets))
        .putString("hidden_drinks", encodeHiddenDrinks(pr.hiddenDrinks))
        .putString("hydration_overrides", encodeHydrationOverrides(pr.hydrationOverrides))
        .apply()
        showEverywhere()
        if (prior.reminders != pr.reminders || prior.wake != pr.wake || prior.sleep != pr.sleep ||
            prior.goalMl != pr.goalMl || prior.units != pr.units) Reminder.refresh(app)
        if (push) changed?.invoke(null, emptyMap())
    }

    var last: Pair<Drink, Int>
        get() = (Drink.entries.firstOrNull { it.name == p.getString("last_drink", null) } ?: Drink.Water) to p.getInt("last_ml", profile().units.usual)
        set(v) { p.edit().putString("last_drink", v.first.name).putInt("last_ml", v.second).apply(); showEverywhere() }

    var health: Boolean
        get() = p.getBoolean("health", false)
        set(v) { p.edit().putBoolean("health", v).apply() }

    var healthBehind: Boolean
        get() = p.getBoolean("health_behind", false)
        set(v) { p.edit().putBoolean("health_behind", v).apply(); Health.behind.value = v }

    var sawCatHint: Boolean
        get() = p.getBoolean("saw_cat_hint", false)
        set(v) { p.edit().putBoolean("saw_cat_hint", v).apply() }

    fun setDayGoal(d: LocalDate, goal: Int, at: Long = System.currentTimeMillis(), push: Boolean = true) {
        val raw = p.getString("log_$d", "") ?: ""
        putDay(d, raw, goal.coerceIn(1000, 7000), at, push)
    }

    fun useAccount(uid: String): Boolean {
        migrate()
        return swapAccount(p, { app.getSharedPreferences("hero_$it", Context.MODE_PRIVATE) }, uid).also {
            if (it) { showEverywhere(); Reminder.refresh(app) }
        }
    }

    private fun showEverywhere() { Widget.refresh(app); Watch.push(app); QuickTile.refresh(app) }

    private fun parsed(raw: String): List<Entry> =
        if (raw.isEmpty()) emptyList() else parseCache.computeIfAbsent(raw, ::decode)

    fun day(d: LocalDate): List<Entry> { migrate(); return parsed(p.getString("log_$d", "")!!) }
    fun today() = day(LocalDate.now())
    fun recentDays(today: LocalDate) = (1L..28L).map { day(today.minusDays(it)) }

    fun change(d: LocalDate, old: Entry?, new: Entry?, goal: Int = goalOn(d)) =
        replaceEntry(day(d), old, new).also { putDay(d, encode(it), goal) }

    fun addNow(drink: Drink, ml: Int, goal: Int = goalOn(LocalDate.now())) = change(LocalDate.now(), null, Entry(LocalTime.now().withNano(0), drink, ml), goal)

    fun putDay(d: LocalDate, log: String, goal: Int, at: Long = System.currentTimeMillis(), push: Boolean = true) {
        val old = marks(d)
        val delta = diffMarks(p.getString("log_$d", "")!!, log, at, old)
        write(d, log, goal, mergeMarks(old, delta), at)
        if (push) changed?.invoke(d, delta)
    }

    fun applyDay(d: LocalDate, marks: Marks, goal: Int, at: Long) = write(d, logOf(marks), goal, marks, at)

    private fun write(d: LocalDate, log: String, goal: Int, marks: Marks, at: Long) {
        val drinksChanged = log != p.getString("log_$d", "")
        val baseGoal = p.getInt("goal", 2200)
        p.edit().apply {
            if (log.isEmpty()) {
                remove("log_$d")
                if (goal != baseGoal) putInt("goal_$d", goal) else remove("goal_$d")
            } else putString("log_$d", log).putInt("goal_$d", goal)
            putString("marks_$d", encodeMarks(marks))
            putLong("at_$d", at)
        }.apply()
        if (d == LocalDate.now()) showEverywhere()
        if (drinksChanged && d >= LocalDate.now().minusDays(1)) Reminder.refresh(app)
        if (Health.supported && health && drinksChanged) if (Health.granted(app)) Health.mirror(app, d) else healthBehind = true
    }

    fun marks(d: LocalDate): Marks = mergeMarks(marksOf(p.getString("log_$d", "")!!), decodeMarks(p.getString("marks_$d", "")!!))

    fun rawDay(d: LocalDate) = p.getString("log_$d", "")!! to goalOn(d)
    fun dayStamp(d: LocalDate) = p.getLong("at_$d", 0)
    fun profileStamp() = p.getLong("profile_at", 0)
    fun knownDays(): Set<LocalDate> { migrate(); return p.all.keys.filter { it.startsWith("log_") || it.startsWith("at_") }
        .mapNotNull { runCatching { LocalDate.parse(it.substringAfter('_')) }.getOrNull() }.toSet() }
    var syncedUid: String?
        get() = p.getString("synced_uid", null)
        set(v) { p.edit().putString("synced_uid", v).apply() }

    companion object {
        var changed: ((LocalDate?, Marks) -> Unit)? = null
        private val parseCache = ConcurrentHashMap<String, List<Entry>>()
    }

    fun logs(): Map<LocalDate, List<Entry>> {
        migrate()
        return p.all.keys.filter { it.startsWith("log_") }.mapNotNull { k ->
            val d = runCatching { LocalDate.parse(k.removePrefix("log_")) }.getOrNull() ?: return@mapNotNull null
            d to parsed(p.getString(k, "")!!)
        }.filter { it.second.isNotEmpty() }.toMap()
    }

    fun goalOn(d: LocalDate) = p.getInt("goal_$d", p.getInt("goal", 2200))

    fun history(): Map<LocalDate, DayStat> {
        val pr = profile()
        return logs().mapValues { (d, es) -> DayStat(es.sumOf { pr.effectiveMl(it) }, goalOn(d)) }
    }

    private fun migrate() {
        val d = p.getString("day", null) ?: return
        p.edit().putString("log_$d", p.getString("log", "")).remove("day").remove("log").apply()
    }
}

data class DayStat(val ml: Int, val goal: Int) {
    val fraction get() = ml / goal.toFloat()
    val hit get() = ml >= goal
}
