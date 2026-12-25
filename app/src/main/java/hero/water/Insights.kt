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

data class TrendPoint(val date: LocalDate, val ml: Int, val goal: Int)

fun trendOf(logs: Map<LocalDate, List<Entry>>, goalOn: (LocalDate) -> Int, today: LocalDate, days: Int = 14): List<TrendPoint> {
    val count = days.coerceAtLeast(1)
    return (count - 1 downTo 0).map { offset ->
        val date = today.minusDays(offset.toLong())
        TrendPoint(date, logs[date].orEmpty().sumOf { it.effectiveMl }, goalOn(date))
    }
}

data class Milestone(val title: String, val detail: String, val unlocked: Boolean)

fun milestonesOf(logs: Map<LocalDate, List<Entry>>, goalOn: (LocalDate) -> Int, streak: Streak): List<Milestone> {
    val totals = logs.mapValues { (_, entries) -> entries.sumOf { it.effectiveMl } }
    val goalDays = totals.filter { (d, ml) -> ml >= goalOn(d) }.keys
    val totalMl = totals.values.sumOf { it.toLong() }
    val bestStreak = maxOf(streak.current, streak.best)
    val weekOfGoals = goalDays.any { d -> (0L..6L).all { d.plusDays(it) in goalDays } }
    return listOf(
        Milestone("First sip", "Log your first drink", logs.values.any { it.isNotEmpty() }),
        Milestone("First goal hit", "Reach your daily goal once", goalDays.isNotEmpty()),
        Milestone("7-day streak", "Log drinks 7 days in a row", bestStreak >= 7),
        Milestone("30-day streak", "Log drinks 30 days in a row", bestStreak >= 30),
        Milestone("100-day streak", "Log drinks 100 days in a row", bestStreak >= 100),
        Milestone("50 L logged", "Reach 50 liters total", totalMl >= 50_000L),
        Milestone("200 L logged", "Reach 200 liters total", totalMl >= 200_000L),
        Milestone("7 goals in a week", "Hit your goal 7 days straight", weekOfGoals),
    )
}
