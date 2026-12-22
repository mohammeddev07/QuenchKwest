package hero.water

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlin.math.abs

private val cooldown = Duration.ofHours(2)
private val headStart = Duration.ofMinutes(10)
private val longestWait = Duration.ofHours(2)
private const val HABIT_DAYS = 7

// Use elapsed time for cooldowns, local clock time for wake/sleep and calendar-day goals.
fun nextReminder(
    p: Profile, now: ZonedDateTime, today: List<Entry>, yesterday: List<Entry>, lastSent: Instant?,
    usual: List<LocalTime> = emptyList(),
): ZonedDateTime? {
    if (!p.reminders || p.goalMl <= 0) return null
    val date = now.toLocalDate()
    val zone = now.zone
    val lastDrink = today.maxOfOrNull { date.atTime(it.at).atZone(zone).toInstant() }
        ?: yesterday.maxOfOrNull { date.minusDays(1).atTime(it.at).atZone(zone).toInstant() }
    val quietUntil = listOfNotNull(lastDrink, lastSent).maxOrNull()?.let { minOf(it, now.toInstant()).plus(cooldown) }
    val seconds = Math.floorMod(p.sleep.toSecondOfDay() - p.wake.toSecondOfDay(), 86400).takeIf { it > 0 } ?: 86400
    // For overnight schedules the calendar day has two awake segments. The goal resets at midnight.
    val windows = if (p.wake < p.sleep) listOf(p.wake to p.sleep)
        else listOf(LocalTime.MIDNIGHT to p.sleep, p.wake to LocalTime.MIDNIGHT)
    for (offset in 0L..3L) {
        val day = date.plusDays(offset)
        val total = if (offset == 0L) today.sumOf { it.effectiveMl } else 0
        if (total >= p.goalMl) continue
        var untilBehind = total.toLong() * seconds / p.goalMl + 1
        for ((index, window) in windows.withIndex()) {
            val (start, end) = window
            val from = day.atTime(start).atZone(zone)
            val to = if (end == LocalTime.MIDNIGHT && index == windows.lastIndex)
                day.plusDays(1).atStartOfDay(zone) else day.atTime(end).atZone(zone)
            val length = Duration.between(from, to).seconds
            if (length <= 0) continue
            val grace = if (start == p.wake) minOf(3600L, seconds / 2L) else 0L
            val ready = maxOf(from.plusSeconds(maxOf(grace, untilBehind)), quietUntil?.atZone(zone) ?: from)
            val beforeHabit = usual.map { day.atTime(it).atZone(zone).minus(headStart) }
                .filter { it >= ready && it < to && Duration.between(ready, it) < longestWait }.minOrNull()
            val candidate = maxOf(now, beforeHabit ?: ready)
            if (candidate < to) return candidate
            untilBehind = (untilBehind - length).coerceAtLeast(0)
        }
    }
    return null
}

fun usualTimes(days: List<List<Entry>>): List<LocalTime> {
    val logged = days.filter { it.isNotEmpty() }
    if (logged.size < HABIT_DAYS) return emptyList()
    var left = logged.flatMapIndexed { day, drinks -> drinks.map { day to it.at.toSecondOfDay() } }.sortedBy { it.second }
    val found = mutableListOf<Int>()
    while (left.isNotEmpty()) {
        val hour = left.map { (_, start) -> left.filter { it.second in start until start + 3600 } }
            .maxBy { drinks -> drinks.distinctBy { it.first }.size }
        if (hour.distinctBy { it.first }.size * 2 < logged.size) break
        val middle = hour[hour.size / 2].second
        found += middle
        left = left.filter { abs(it.second - middle) >= 3600 }
    }
    return found.sorted().map { LocalTime.ofSecondOfDay(it.toLong()) }
}
