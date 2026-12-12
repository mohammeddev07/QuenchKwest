package hero.water

import android.content.Context
import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** One ordinary mouthful, taken as the same for everyone: rough on purpose, nobody carries a measuring cup. */
const val MOUTHFUL_ML = 25
fun mouthfuls(ml: Int) = (ml / MOUTHFUL_ML.toFloat()).roundToInt()

enum class Vessel { Glass, Round, Mug, Bottle }

/** A buddy is a vessel, the liquid it shows the day's progress in, and its cat. */
enum class Buddy(val title: String, val cat: String, val vessel: Vessel, val liquid: Color, val accent: Color, val tagline: String) {
    Water("Glass of Water", "Splash", Vessel.Glass, Color(0xFF5DB4FF), Color(0xFF2F8CF0), "Clear-headed and always chill"),
    Milk("Glass of Milk", "Mochi", Vessel.Round, Color(0xFFFFFDF6), Color(0xFF5F7FB0), "Soft, sweet, a little sleepy"),
    Coffee("Cup of Coffee", "Bean", Vessel.Mug, Color(0xFF8A5530), Color(0xFFA0612F), "Up early, never misses a sip"),
    Cola("Bottle of Cola", "Fizz", Vessel.Bottle, Color(0xFF4A2016), Color(0xFFD9472B), "Bubbly, loud, full of zoom"),
}

/** Colour-coded drinks. [hydration] is how much of the volume counts toward the goal. */
enum class Drink(val label: String, val color: Color, val hydration: Float) {
    Water("Water", Color(0xFF4EA8F5), 1f),
    Sparkling("Sparkling", Color(0xFF7FD3F7), 1f),
    Tea("Tea", Color(0xFFB98B3E), 0.9f),
    Coffee("Coffee", Color(0xFF8A5530), 0.8f),
    Milk("Milk", Color(0xFFE9E1D0), 0.9f),
    Juice("Juice", Color(0xFFFFA62B), 0.85f),
    Smoothie("Smoothie", Color(0xFFE35D8F), 0.8f),
    Soda("Soda", Color(0xFF6B2E1E), 0.85f),
    Coconut("Coconut", Color(0xFFBFD9A8), 1f),
    Sports("Sports drink", Color(0xFF52D2A0), 1f),
}

enum class Gender(val label: String) { Female("Female"), Male("Male"), Other("Other") }
enum class Activity(val label: String, val note: String, val extraMl: Int) {
    Chill("Mostly sitting", "Desk days, light walks", 0),
    Active("On the move", "30–60 min of exercise", 350),
    Athlete("Very active", "Training most days", 700),
}
enum class Climate(val label: String, val extraMl: Int) { Cold("Cold", 0), Mild("Mild", 150), Hot("Hot", 500) }

private const val ML_PER_FLOZ = 29.5735 // US fluid ounce

/** How volumes are shown and picked. Everything is stored in whole ml whichever is chosen. */
enum class Units(val label: String) {
    Ml("ml"), FlOz("fl oz");

    fun amount(ml: Int) = "%,d".format(if (this == Ml) ml else (ml / ML_PER_FLOZ).roundToInt())
    fun format(ml: Int) = "${amount(ml)} $label"
    fun toMl(floz: Int) = (floz * ML_PER_FLOZ).roundToInt()
    /** Quick-add sizes, in ml. */
    /** Round amounts, so a remembered one stays round when the unit changes. */
    val presets get() = if (this == Ml) listOf(25, 150, 250, 330, 500) else listOf(1, 5, 8, 12, 16).map(::toMl)
    /** The amount offered before anything has been logged: a glass. */
    val usual get() = presets[2]
    /** [MOUTHFUL_ML] in words, and the amounts the setup guide counts out in mouthfuls. */
    val mouthful get() = if (this == Ml) "About" to "$MOUTHFUL_ML ml" else "Just under" to "1 fl oz"
    val guide get() = listOf(presets[1], presets[2], presets[4])
    /** An amount picked in the other unit: the same quick-add slot if it was one, else the nearest stop. */
    fun adopt(ml: Int): Int {
        val slot = entries.first { it != this }.presets.indexOf(ml)
        return if (slot >= 0) presets[slot] else if (ml in presets) ml else snap(ml.toFloat())
    }
    fun weight(kg: Int) = if (this == Ml) "$kg kg" else "${(kg * 2.20462).roundToInt()} lb"
    /**
     * Weight ruler ticks between two points: where each sits (in kg, which the ruler moves in) and the number it
     * stands for in the shown unit. Every kg, or every 2 lb.
     */
    fun rulerMarks(fromKg: Float, toKg: Float, range: IntRange): List<Pair<Float, Int>> {
        val perKg = if (this == Ml) 1f else 2.20462f
        val step = if (this == Ml) 1 else 2
        val first = ceil(maxOf(fromKg, range.first.toFloat()) * perKg / step).toInt()
        val last = floor(minOf(toKg, range.last.toFloat()) * perKg / step).toInt()
        return (first..last).map { it * step / perKg to it * step }
    }
    /** The pour gesture's stops: 25 ml or 1 fl oz. */
    fun snap(ml: Float) = if (this == Ml) ((ml / 25).roundToInt() * 25).coerceIn(25, 1000)
        else toMl((ml / ML_PER_FLOZ).roundToInt().coerceIn(1, 34))
    /** One tap of the goal's − or +: 50 ml or 2 fl oz. */
    fun stepGoal(goalMl: Int, dir: Int) =
        (if (this == Ml) goalMl + 50 * dir else toMl((goalMl / ML_PER_FLOZ).roundToInt() + 2 * dir)).coerceIn(1000, 6000)
}

data class Profile(
    val buddy: Buddy = Buddy.Water,
    val gender: Gender = Gender.Female,
    val weightKg: Int = 65,
    val activity: Activity = Activity.Active,
    val climate: Climate = Climate.Mild,
    val wake: LocalTime = LocalTime.of(7, 0),
    val sleep: LocalTime = LocalTime.of(23, 0),
    val goalMl: Int = suggestedGoal(Gender.Female, 65, Activity.Active, Climate.Mild),
    val reminders: Boolean = false,
    val units: Units = Units.Ml,
    val lb: Boolean = false,
)

val Profile.weightUnit get() = if (lb) Units.FlOz else Units.Ml

/** ~33 ml per kg, nudged for sex, activity and heat; rounded to 50 ml, clamped to a sane range. */
fun suggestedGoal(gender: Gender, weightKg: Int, activity: Activity, climate: Climate): Int {
    val base = weightKg * 33 * (if (gender == Gender.Male) 1.05 else if (gender == Gender.Female) 0.95 else 1.0)
    val ml = base + activity.extraMl + climate.extraMl
    return ((ml / 50).roundToInt() * 50).coerceIn(1200, 5000)
}

/** A clock time as people say it: "12:00 AM" gets read as either end of the day. */
fun timeLabel(t: LocalTime, midSentence: Boolean = false): String = when (t) {
    LocalTime.MIDNIGHT -> if (midSentence) "midnight" else "Midnight"
    LocalTime.NOON -> if (midSentence) "noon" else "Noon"
    else -> t.format(timeFmt)
}

/** Which night a bedtime that doesn't come after the wake time belongs to; null when it's obvious. */
fun bedtimeNote(p: Profile): String? = when {
    p.sleep >= p.wake -> null
    p.sleep == LocalTime.MIDNIGHT -> "End of the day"
    else -> "Next morning"
}

/** Inside the wake..sleep window; handles a bedtime past midnight. */
fun awake(p: Profile, now: LocalTime = LocalTime.now()) =
    if (p.wake < p.sleep) now >= p.wake && now < p.sleep else now >= p.wake || now < p.sleep

/** Length of the wake..sleep window in whole hours, across midnight if needed. */
fun awakeHours(p: Profile) = Math.floorMod(p.sleep.toSecondOfDay() - p.wake.toSecondOfDay(), 86400) / 3600

data class Entry(val at: LocalTime, val drink: Drink, val ml: Int, val id: Long = System.nanoTime()) {
    val effectiveMl get() = (ml * drink.hydration).roundToInt()
}

/**
 * One change to a day's drinks: add ([old] null), delete ([new] null) or edit, back in time order.
 * A drink is identified by time, type and amount, so a twin of an existing one is nudged by a second.
 */
fun replaceEntry(entries: List<Entry>, old: Entry?, new: Entry?): List<Entry> {
    fun same(a: Entry, b: Entry) = a.at == b.at && a.drink == b.drink && a.ml == b.ml
    val rest = if (old == null) entries else entries.filterNot { same(it, old) }
    var e: Entry = new ?: return rest
    var step = 1L
    while (rest.any { same(it, e) }) {
        if (e.at.toSecondOfDay() == 86399) step = -1
        e = e.copy(at = e.at.plusSeconds(step))
    }
    return (rest + e).sortedBy { it.at }
}

/**
 * Sync state of one day: per drink ("seconds,Drink,ml") the time it was added (+) or removed (-).
 * The newer mark wins, so two devices merge without either overwriting drinks it never saw.
 */
typealias Marks = Map<String, Long>

/** A plain log (old format) as marks that anything newer beats. */
fun marksOf(log: String): Marks = encode(decode(log)).split(";").filter { it.isNotEmpty() }.associateWith { 1L }

/** What changed from [before] to [after], stamped [at], or just past the mark in [old] if that device's clock ran ahead. */
fun diffMarks(before: String, after: String, at: Long, old: Marks = emptyMap()): Marks {
    val a = marksOf(before).keys
    val b = marksOf(after).keys
    fun stamp(k: String) = maxOf(at, abs(old[k] ?: 0) + 1)
    return (b - a).associateWith { stamp(it) } + (a - b).associateWith { -stamp(it) }
}

fun mergeMarks(a: Marks, b: Marks): Marks = a.toMutableMap().apply {
    for ((k, v) in b) {
        val have = get(k)
        if (have == null || abs(v) > abs(have) || (abs(v) == abs(have) && v < have)) put(k, v)
    }
}

/** The marks in [a] that would change [b] if merged into it: ones it lacks, or where [a]'s wins. */
fun newer(a: Marks, b: Marks): Marks = mergeMarks(b, a).filter { (k, v) -> v != b[k] }

/** The day's log: every drink whose newest mark is an add, in time order. Unreadable keys are skipped. */
fun logOf(m: Marks) = encode(decode(m.filterValues { it > 0 }.keys.sorted().joinToString(";")).sortedBy { it.at })

fun encodeMarks(m: Marks) = m.entries.joinToString("|") { "${it.key}=${it.value}" }
fun decodeMarks(s: String): Marks = s.split("|").mapNotNull { part ->
    val key = part.substringBeforeLast('=', "")
    val at = part.substringAfterLast('=').toLongOrNull()
    if (key.isEmpty() || at == null) null else key to at
}.toMap()

fun encode(entries: List<Entry>) = entries.joinToString(";") { "${it.at.toSecondOfDay()},${it.drink.name},${it.ml}" }
private fun parse(s: String): List<Entry> = s.split(";").mapNotNull { part ->
    val p = part.split(",")
    if (p.size != 3) return@mapNotNull null
    val drink = Drink.entries.firstOrNull { it.name == p[1] } ?: return@mapNotNull null
    val at = p[0].toLongOrNull()?.takeIf { it in 0..86399 } ?: return@mapNotNull null
    val ml = p[2].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
    Entry(LocalTime.ofSecondOfDay(at), drink, ml)
}

/** Reads a log. Old logs can hold twins (two taps in one second); they're nudged apart so both keep counting. */
fun decode(s: String): List<Entry> {
    val all = parse(s)
    return if (all.distinctBy { Triple(it.at, it.drink, it.ml) }.size == all.size) all
        else all.fold(emptyList()) { seen, e -> replaceEntry(seen, null, e) }
}

/** SharedPreferences: one profile, today's entries (dropped when the date changes). */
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
        )
    }

    /** [push] false when the change came from the cloud, so it isn't echoed back. */
    fun save(pr: Profile, at: Long = System.currentTimeMillis(), push: Boolean = true) {
        if (pr.units != profile().units && p.contains("last_ml")) p.edit().putInt("last_ml", pr.units.adopt(p.getInt("last_ml", 250))).apply()
        p.edit()
        .putBoolean("onboarded", true).putLong("profile_at", at)
        .putString("buddy", pr.buddy.name).putString("gender", pr.gender.name).putInt("weight", pr.weightKg)
        .putString("activity", pr.activity.name).putString("climate", pr.climate.name)
        .putInt("wake", pr.wake.toSecondOfDay()).putInt("sleep", pr.sleep.toSecondOfDay())
        .putInt("goal", pr.goalMl).putBoolean("reminders", pr.reminders).putString("units", pr.units.name).putBoolean("lb", pr.lb)
        .apply()
        Widget.refresh(app)
        if (push) changed?.invoke(null, emptyMap())
    }

    /** The drink and amount logged last, so the quick-add button (and the widget) offer it again. */
    var last: Pair<Drink, Int>
        get() = (Drink.entries.firstOrNull { it.name == p.getString("last_drink", null) } ?: Drink.Water) to p.getInt("last_ml", profile().units.usual)
        set(v) { p.edit().putString("last_drink", v.first.name).putInt("last_ml", v.second).apply(); Widget.refresh(app) }

    /** Share drinks with Health Connect. Per device (the permission is), so not part of the synced profile. */
    var health: Boolean
        get() = p.getBoolean("health", false)
        set(v) { p.edit().putBoolean("health", v).apply() }

    /** Health Connect missed a change (permission off, or a write failed): resend everything next time. */
    var healthBehind: Boolean
        get() = p.getBoolean("health_behind", false)
        set(v) { p.edit().putBoolean("health_behind", v).apply() }

    // Each day's log lives under "log_<date>", with the goal that applied that day under "goal_<date>".
    fun day(d: LocalDate): List<Entry> { migrate(); return decode(p.getString("log_$d", "")!!) }
    fun today() = day(LocalDate.now())

    /**
     * Add, edit or delete one drink (see [replaceEntry]). Starts from the stored day, never from a screen's list:
     * that can lag behind the notification, widget or sync, and saving it would delete their drinks.
     */
    fun change(d: LocalDate, old: Entry?, new: Entry?, goal: Int = goalOn(d)) =
        replaceEntry(day(d), old, new).also { putDay(d, encode(it), goal) }

    /** Logs a drink from outside the app (notification, widget). */
    fun addNow(drink: Drink, ml: Int, goal: Int) = change(LocalDate.now(), null, Entry(LocalTime.now().withNano(0), drink, ml), goal)

    /**
     * A change made on this device: writes one day's log and records what was added or removed.
     * "at_<date>" stamps every change; [push] false keeps it off the cloud for now.
     */
    fun putDay(d: LocalDate, log: String, goal: Int, at: Long = System.currentTimeMillis(), push: Boolean = true) {
        val old = marks(d)
        val delta = diffMarks(p.getString("log_$d", "")!!, log, at, old)
        write(d, log, goal, mergeMarks(old, delta), at)
        if (push) changed?.invoke(d, delta)
    }

    /** A day merged with the cloud: the marks decide what the log holds, and nothing is echoed back. */
    fun applyDay(d: LocalDate, marks: Marks, goal: Int, at: Long) = write(d, logOf(marks), goal, marks, at)

    private fun write(d: LocalDate, log: String, goal: Int, marks: Marks, at: Long) {
        val drinksChanged = log != p.getString("log_$d", "")
        p.edit().apply {
            if (log.isEmpty()) remove("log_$d").remove("goal_$d") else putString("log_$d", log).putInt("goal_$d", goal)
            putString("marks_$d", encodeMarks(marks))
            putLong("at_$d", at)
        }.apply()
        if (d == LocalDate.now()) Widget.refresh(app)
        // A goal change leaves the drinks alone. Without the permission, remember there's something to catch up.
        if (health && drinksChanged) if (Health.granted(app)) Health.mirror(app, d) else healthBehind = true
    }

    fun marks(d: LocalDate): Marks = mergeMarks(marksOf(p.getString("log_$d", "")!!), decodeMarks(p.getString("marks_$d", "")!!))

    // ---- sync bookkeeping ----
    fun rawDay(d: LocalDate) = p.getString("log_$d", "")!! to goalOn(d)
    fun dayStamp(d: LocalDate) = p.getLong("at_$d", 0)
    fun profileStamp() = p.getLong("profile_at", 0)
    /** Days with a log or a stamp (an emptied day still counts: its deletion has to sync). */
    fun knownDays(): Set<LocalDate> { migrate(); return p.all.keys.filter { it.startsWith("log_") || it.startsWith("at_") }
        .mapNotNull { runCatching { LocalDate.parse(it.substringAfter('_')) }.getOrNull() }.toSet() }
    /** The account this device last finished a full merge with; a different one means merge, don't overwrite. */
    var syncedUid: String?
        get() = p.getString("synced_uid", null)
        set(v) { p.edit().putString("synced_uid", v).apply() }

    companion object {
        /** Set by [Sync] while signed in: called after every local change (null date = the profile). */
        var changed: ((LocalDate?, Marks) -> Unit)? = null
    }

    /** Every day with at least one drink, with its entries. */
    fun logs(): Map<LocalDate, List<Entry>> {
        migrate()
        return p.all.keys.filter { it.startsWith("log_") }.mapNotNull { k ->
            val d = runCatching { LocalDate.parse(k.removePrefix("log_")) }.getOrNull() ?: return@mapNotNull null
            d to decode(p.getString(k, "")!!)
        }.filter { it.second.isNotEmpty() }.toMap()
    }

    fun goalOn(d: LocalDate) = p.getInt("goal_$d", p.getInt("goal", 2200))

    fun history(): Map<LocalDate, DayStat> = logs().mapValues { (d, es) -> DayStat(es.sumOf { it.effectiveMl }, goalOn(d)) }

    /** v1 kept only one day under "day"/"log". */
    private fun migrate() {
        val d = p.getString("day", null) ?: return
        p.edit().putString("log_$d", p.getString("log", "")).remove("day").remove("log").apply()
    }
}

data class DayStat(val ml: Int, val goal: Int) {
    val fraction get() = ml / goal.toFloat()
    val hit get() = ml >= goal
}

/** Consecutive logged days ending today, or ending yesterday while today has no log yet (still alive). */
fun currentStreak(logged: Set<LocalDate>, today: LocalDate = LocalDate.now()): Int {
    var d = if (today in logged) today else today.minusDays(1)
    var n = 0
    while (d in logged) { n++; d = d.minusDays(1) }
    return n
}

fun bestStreak(logged: Set<LocalDate>): Int {
    var best = 0; var run = 0; var prev: LocalDate? = null
    for (d in logged.sorted()) {
        run = if (prev != null && d == prev.plusDays(1)) run + 1 else 1
        best = maxOf(best, run); prev = d
    }
    return best
}
