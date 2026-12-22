package hero.water

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.json.JSONArray
import org.json.JSONObject

const val PHONE_STATE = "/phone/today"
const val WATCH_DRINKS = "/watch/drink/"
const val WATCH_UNDOS = "/watch/undo/"

data class PhoneState(
    val ready: Boolean, val date: LocalDate, val log: String, val goalMl: Int, val wake: LocalTime, val sleep: LocalTime,
    val units: Units, val streak: Int, val drink: Drink, val ml: Int, val handled: Set<String>, val undone: Set<String>,
)

data class WatchDrink(val id: String, val date: LocalDate, val entry: Entry)

data class Inbox(val add: List<WatchDrink>, val remove: List<WatchDrink>, val handled: Set<String>, val undone: Set<String>)

data class WatchDay(
    val ml: Int, val goalMl: Int, val percent: Int, val mood: CatMood, val streak: Int, val waiting: Int,
    val quick: Pair<Drink, Int>, val units: Units,
)

private const val KEPT_IDS = 100

fun encodeState(s: PhoneState): String = JSONObject()
    .put("ready", s.ready).put("date", s.date.toString()).put("log", s.log).put("goal", s.goalMl)
    .put("wake", s.wake.toSecondOfDay()).put("sleep", s.sleep.toSecondOfDay()).put("units", s.units.name)
    .put("streak", s.streak).put("drink", s.drink.name).put("ml", s.ml)
    .put("handled", JSONArray(s.handled.sorted())).put("undone", JSONArray(s.undone.sorted())).toString()

fun decodeState(text: String): PhoneState? = runCatching {
    val o = JSONObject(text)
    fun ids(key: String) = o.getJSONArray(key).let { a -> (0 until a.length()).map(a::getString).toSet() }
    PhoneState(
        ready = o.getBoolean("ready"), date = LocalDate.parse(o.getString("date")), log = o.getString("log"), goalMl = o.getInt("goal"),
        wake = LocalTime.ofSecondOfDay(o.getLong("wake")), sleep = LocalTime.ofSecondOfDay(o.getLong("sleep")),
        units = Units.valueOf(o.getString("units")), streak = o.getInt("streak"), drink = Drink.valueOf(o.getString("drink")),
        ml = o.getInt("ml"), handled = ids("handled"), undone = ids("undone"),
    )
}.getOrNull()

fun encodeDrink(d: WatchDrink) = "${d.date}|${encode(listOf(d.entry))}"

fun decodeDrink(id: String, text: String): WatchDrink? {
    val date = runCatching { LocalDate.parse(text.substringBefore('|')) }.getOrNull() ?: return null
    val entry = decode(text.substringAfter('|', "")).singleOrNull() ?: return null
    return WatchDrink(id, date, entry)
}

fun sortInbox(drinks: List<WatchDrink>, undos: List<WatchDrink>, handled: Set<String>, undone: Set<String>): Inbox {
    fun keep(ids: Set<String>) = ids.sorted().takeLast(KEPT_IDS).toSet()
    val takenBack = undone + undos.map { it.id }
    return Inbox(
        add = drinks.filter { it.id !in handled && it.id !in takenBack },
        remove = undos.filter { it.id in handled && it.id !in undone },
        handled = keep(handled + drinks.map { it.id } + undos.map { it.id }),
        undone = keep(takenBack),
    )
}

fun watchDay(state: PhoneState, drinks: List<WatchDrink>, undos: List<WatchDrink>, now: LocalDateTime): WatchDay {
    val today = now.toLocalDate()
    val undoIds = undos.map { it.id }.toSet()
    val waiting = drinks.filter { it.id !in state.handled && it.id !in undoIds }
    val leaving = undos.filter { it.id in state.handled && it.id !in state.undone }
    fun ml(list: List<WatchDrink>) = list.filter { it.date == today }.sumOf { it.entry.effectiveMl }
    val phoneToday = if (state.date == today) decode(state.log) else emptyList()
    val total = (phoneToday.sumOf { it.effectiveMl } + ml(waiting) - ml(leaving)).coerceAtLeast(0)
    val streak = when {
        state.date < today.minusDays(1) -> 0
        phoneToday.isEmpty() && waiting.any { it.date == today } -> state.streak + 1
        else -> state.streak
    }
    val profile = Profile(goalMl = state.goalMl, wake = state.wake, sleep = state.sleep)
    return WatchDay(
        ml = total, goalMl = state.goalMl, percent = percentOf(total, state.goalMl), mood = moodOf(profile, total, now.toLocalTime()),
        streak = streak, waiting = waiting.size + leaving.size,
        quick = waiting.maxByOrNull { it.id }?.let { it.entry.drink to it.entry.ml } ?: (state.drink to state.ml), units = state.units,
    )
}
