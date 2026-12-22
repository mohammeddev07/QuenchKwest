package hero.water

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

private const val INSIGHT_DAYS = 30L
private const val MIN_DAYS = 3

enum class DayPart(val label: String, val hours: String) {
    Morning("Morning", "5 AM to noon"), Afternoon("Afternoon", "Noon to 6 PM"), Evening("Evening", "6 to 10 PM"), Night("Night", "10 PM to 5 AM")
}

data class Insights(
    val days: Int, val parts: Map<DayPart, Int>, val weekday: Int?, val weekend: Int?,
    val mix: List<Pair<Drink, Int>>, val lastSeven: Int?, val sevenBefore: Int?,
)

private fun partOf(at: LocalTime) = when (at.hour) {
    in 5..11 -> DayPart.Morning
    in 12..17 -> DayPart.Afternoon
    in 18..21 -> DayPart.Evening
    else -> DayPart.Night
}

private fun average(days: Collection<List<Entry>>) =
    if (days.isEmpty()) null else days.sumOf { drinks -> drinks.sumOf { it.effectiveMl } } / days.size

fun insightsOf(logs: Map<LocalDate, List<Entry>>, today: LocalDate): Insights? {
    fun between(from: Long, to: Long) = logs.filter { (d, drinks) ->
        drinks.isNotEmpty() && d <= today.minusDays(from) && d >= today.minusDays(to)
    }
    val recent = between(1, INSIGHT_DAYS)
    if (recent.size < MIN_DAYS) return null
    val all = recent.values.flatten()
    val (weekend, weekday) = recent.entries.partition { it.key.dayOfWeek >= DayOfWeek.SATURDAY }
    return Insights(
        days = recent.size,
        parts = DayPart.entries.associateWith { part -> all.filter { partOf(it.at) == part }.sumOf { it.effectiveMl } / recent.size },
        weekday = average(weekday.map { it.value }),
        weekend = average(weekend.map { it.value }),
        mix = all.groupBy { it.drink }.map { (drink, poured) -> drink to poured.sumOf { it.ml } }.sortedByDescending { it.second },
        lastSeven = average(between(1, 7).values),
        sevenBefore = average(between(8, 14).values),
    )
}
