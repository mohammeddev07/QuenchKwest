package hero.water

import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")

const val MOUTHFUL_ML = 25
fun mouthfuls(ml: Int) = (ml / MOUTHFUL_ML.toFloat()).roundToInt()

enum class Vessel { Glass, Round, Mug, Bottle }

enum class Buddy(val title: String, val cat: String, val vessel: Vessel, val liquid: Color, val accent: Color, val tagline: String) {
    Water("Glass of Water", "Splash", Vessel.Glass, Color(0xFF5DB4FF), Color(0xFF2F8CF0), "Clear-headed and always chill"),
    Milk("Glass of Milk", "Mochi", Vessel.Round, Color(0xFFFFFDF6), Color(0xFF5F7FB0), "Soft, sweet, a little sleepy"),
    Coffee("Cup of Coffee", "Bean", Vessel.Mug, Color(0xFF8A5530), Color(0xFFA0612F), "Up early, never misses a sip"),
    Cola("Bottle of Cola", "Fizz", Vessel.Bottle, Color(0xFF4A2016), Color(0xFFD9472B), "Bubbly, loud, full of zoom"),
}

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

private const val ML_PER_FLOZ = 29.5735

enum class Units(val label: String) {
    Ml("ml"), FlOz("fl oz");

    fun amount(ml: Int) = "%,d".format(if (this == Ml) ml else (ml / ML_PER_FLOZ).roundToInt())
    fun format(ml: Int) = "${amount(ml)} $label"
    fun toMl(floz: Int) = (floz * ML_PER_FLOZ).roundToInt()
    val presets get() = if (this == Ml) listOf(25, 150, 250, 330, 500) else listOf(1, 5, 8, 12, 16).map(::toMl)
    val usual get() = presets[2]
    val mouthful get() = if (this == Ml) "About" to "$MOUTHFUL_ML ml" else "Just under" to "1 fl oz"
    val guide get() = listOf(presets[1], presets[2], presets[4])
    fun adopt(ml: Int): Int {
        val slot = entries.first { it != this }.presets.indexOf(ml)
        return if (slot >= 0) presets[slot] else if (ml in presets) ml else snap(ml.toFloat())
    }
    fun weight(kg: Int) = if (this == Ml) "$kg kg" else "${(kg * 2.20462).roundToInt()} lb"
    fun rulerMarks(fromKg: Float, toKg: Float, range: IntRange): List<Pair<Float, Int>> {
        val perKg = if (this == Ml) 1f else 2.20462f
        val step = if (this == Ml) 1 else 2
        val first = ceil(maxOf(fromKg, range.first.toFloat()) * perKg / step).toInt()
        val last = floor(minOf(toKg, range.last.toFloat()) * perKg / step).toInt()
        return (first..last).map { it * step / perKg to it * step }
    }
    fun snap(ml: Float) = if (this == Ml) ((ml / 25).roundToInt() * 25).coerceIn(25, 1000)
        else toMl((ml / ML_PER_FLOZ).roundToInt().coerceIn(1, 34))
    fun stepDrink(ml: Int, direction: Int): Int {
        val increment = if (this == Ml) 25f else ML_PER_FLOZ.toFloat()
        return snap(ml + direction * increment)
    }
    fun stepGoal(goalMl: Int, dir: Int) =
        (if (this == Ml) goalMl + 50 * dir else toMl((goalMl / ML_PER_FLOZ).roundToInt() + 2 * dir)).coerceIn(1000, 6000)
}

data class Preset(val drink: Drink, val ml: Int, val name: String = "") : java.io.Serializable

fun encodePresets(presets: List<Preset>) = presets.take(4).joinToString(";") {
    "${it.drink.name},${it.ml},${it.name.replace(";", "").replace(",", "").trim()}"
}

fun decodePresets(s: String): List<Preset> = s.split(";").mapNotNull { part ->
    val p = part.split(",", limit = 3)
    if (p.size < 2) return@mapNotNull null
    val drink = Drink.entries.firstOrNull { it.name == p[0] } ?: return@mapNotNull null
    val ml = p[1].toIntOrNull()?.takeIf { it in 25..2000 } ?: return@mapNotNull null
    Preset(drink, ml, p.getOrElse(2) { "" }.trim())
}.take(4)

fun encodeHiddenDrinks(hidden: Set<Drink>) =
    hidden.filter { it != Drink.Water }.sortedBy { it.ordinal }.joinToString(",") { it.name }

fun decodeHiddenDrinks(s: String): Set<Drink> =
    s.split(",").mapNotNull { name -> Drink.entries.firstOrNull { it.name == name && it != Drink.Water } }.toSet()

fun encodeHydrationOverrides(overrides: Map<Drink, Float>) =
    overrides.entries.sortedBy { it.key.ordinal }.joinToString(",") { "${it.key.name}:${(it.value * 100f).roundToInt()}" }

fun decodeHydrationOverrides(s: String): Map<Drink, Float> =
    s.split(",").mapNotNull { part ->
        val p = part.split(":")
        if (p.size != 2) return@mapNotNull null
        val drink = Drink.entries.firstOrNull { it.name == p[0] } ?: return@mapNotNull null
        val pct = p[1].toIntOrNull()?.coerceIn(50, 100) ?: return@mapNotNull null
        drink to (pct / 100f)
    }.toMap()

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
    val dark: Boolean = false,
    val presets: List<Preset> = emptyList(),
    val hiddenDrinks: Set<Drink> = emptySet(),
    val hydrationOverrides: Map<Drink, Float> = emptyMap(),
) : java.io.Serializable

fun Profile.hydrationOf(drink: Drink): Float = hydrationOverrides[drink] ?: drink.hydration
fun Profile.effectiveMl(entry: Entry): Int = (entry.ml * hydrationOf(entry.drink)).roundToInt()
fun Profile.visibleDrinks(): List<Drink> = Drink.entries.filter { it == Drink.Water || it !in hiddenDrinks }

val Profile.weightUnit get() = if (lb) Units.FlOz else Units.Ml

fun suggestedGoal(gender: Gender, weightKg: Int, activity: Activity, climate: Climate): Int {
    val base = weightKg * 33 * (if (gender == Gender.Male) 1.05 else if (gender == Gender.Female) 0.95 else 1.0)
    val ml = base + activity.extraMl + climate.extraMl
    return ((ml / 50).roundToInt() * 50).coerceIn(1200, 5000)
}

fun timeLabel(t: LocalTime, midSentence: Boolean = false): String = when (t) {
    LocalTime.MIDNIGHT -> if (midSentence) "midnight" else "Midnight"
    LocalTime.NOON -> if (midSentence) "noon" else "Noon"
    else -> t.format(timeFmt)
}

fun bedtimeNote(p: Profile): String? = when {
    p.sleep >= p.wake -> null
    p.sleep == LocalTime.MIDNIGHT -> "End of the day"
    else -> "Next morning"
}

fun awake(p: Profile, now: LocalTime = LocalTime.now()) =
    if (p.wake < p.sleep) now >= p.wake && now < p.sleep else now >= p.wake || now < p.sleep

fun awakeHours(p: Profile) = Math.floorMod(p.sleep.toSecondOfDay() - p.wake.toSecondOfDay(), 86400) / 3600

data class Entry(val at: LocalTime, val drink: Drink, val ml: Int, val id: Long = System.nanoTime()) : java.io.Serializable {
    val effectiveMl get() = (ml * drink.hydration).roundToInt()
}

fun dateInMonth(selected: LocalDate, month: java.time.YearMonth, today: LocalDate): LocalDate =
    minOf(month.atDay(minOf(selected.dayOfMonth, month.lengthOfMonth())), today)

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

typealias Marks = Map<String, Long>

fun marksOf(log: String): Marks = encode(decode(log)).split(";").filter { it.isNotEmpty() }.associateWith { 1L }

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

fun newer(a: Marks, b: Marks): Marks = mergeMarks(b, a).filter { (k, v) -> v != b[k] }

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

fun decode(s: String): List<Entry> {
    val all = parse(s)
    return if (all.distinctBy { Triple(it.at, it.drink, it.ml) }.size == all.size) all
        else all.fold(emptyList()) { seen, e -> replaceEntry(seen, null, e) }
}

fun percentOf(ml: Int, goal: Int) = (ml * 100f / goal).roundToInt().let { if (ml < goal) it.coerceAtMost(99) else it }
