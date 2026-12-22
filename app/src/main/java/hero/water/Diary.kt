package hero.water

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

fun catDiary(logs: Map<LocalDate, List<Entry>>, goalOn: (LocalDate) -> Int, frozen: Set<LocalDate>, today: LocalDate): String {
    val monday = today.with(DayOfWeek.MONDAY).minusDays(7)
    val week = (0L..6L).map(monday::plusDays)
    val totals = week.mapNotNull { d -> logs[d]?.takeIf { it.isNotEmpty() }?.let { drinks -> d to drinks.sumOf { it.effectiveMl } } }
    fun pick(vararg lines: String) = lines[Math.floorMod(monday.toEpochDay() / 7, lines.size.toLong()).toInt()]
    val best = totals.maxByOrNull { it.second }?.first?.dayOfWeek?.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        ?: return pick(
            "Last week was quiet. Nothing in the log, so I took a very long nap.",
            "No sips to report from last week. I used the time to nap in three different spots.",
            "Last week’s log was empty, so I guarded it. By napping on it.",
        )
    val goals = totals.count { (d, ml) -> ml >= goalOn(d) }
    val opening = if (totals.size == 7) pick(
        "You logged a drink every day last week. I noticed. I notice everything.",
        "Sips every day last week. I have decided to be impressed.",
        "A drink every day last week. I was there for all of it, mostly awake.",
    ) else pick(
        "You logged ${totals.size} of 7 days last week. I kept count from the windowsill.",
        "${totals.size} of 7 days made it into the log last week. I checked it with one paw.",
        "I have ${totals.size} of 7 days on record for last week. The rest I spent stretching.",
    )
    val star = pick(
        "$best was your best day. I supervised.",
        "$best was the big one. I watched the glass the whole time.",
        "You drank the most on $best. I took the credit.",
    )
    val goalLine = when (goals) {
        0 -> null
        1 -> "You reached your goal once, and I did a small jump."
        else -> "You reached your goal $goals times. I jumped for each one."
    }
    val freezeLine = if (week.any { it in frozen }) "A streak freeze covered a day off. Very sensible. I take many." else null
    return listOfNotNull(opening, star, goalLine, freezeLine).joinToString(" ")
}
