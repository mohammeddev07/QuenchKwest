package hero.water

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

fun catDiary(
    logs: Map<LocalDate, List<Entry>>,
    goalOn: (LocalDate) -> Int,
    frozen: Set<LocalDate>,
    today: LocalDate,
    buddy: Buddy = Buddy.Water,
    weeksAgo: Int = 0,
): String {
    val back = weeksAgo.coerceAtLeast(0)
    val monday = today.with(DayOfWeek.MONDAY).minusDays(7L * (back + 1))
    val week = (0L..6L).map(monday::plusDays)
    val totals = week.mapNotNull { d -> logs[d]?.takeIf { it.isNotEmpty() }?.let { drinks -> d to drinks.sumOf { it.effectiveMl } } }
    fun pick(vararg lines: String) = lines[Math.floorMod(monday.toEpochDay() / 7, lines.size.toLong()).toInt()]
    val signOff = when (buddy) {
        Buddy.Water -> pick("— Splash, keeping it cool.", "— Splash, drifting along.", "— Splash, calm as a puddle.")
        Buddy.Milk -> pick("— Mochi, curled up warm.", "— Mochi, half-asleep already.", "— Mochi, cozy by the mug.")
        Buddy.Coffee -> pick("— Bean, up before sunrise.", "— Bean, eyes wide open.", "— Bean, already tracking tomorrow.")
        Buddy.Cola -> pick("— Fizz, ready for zoomies!", "— Fizz, bouncing off the counter!", "— Fizz, full of bubbles and chaos!")
    }
    val span = if (back == 0) "last week" else "that week"
    val spanCap = if (back == 0) "Last week" else "That week"
    val best = totals.maxByOrNull { it.second }?.first?.dayOfWeek?.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        ?: return listOf(
            pick(
                "$spanCap was quiet. Nothing in the log, so I took a very long nap.",
                "No sips to report from $span. I used the time to nap in three different spots.",
                "${spanCap}’s log was empty, so I guarded it. By napping on it.",
            ),
            signOff,
        ).joinToString(" ")
    val goals = totals.count { (d, ml) -> ml >= goalOn(d) }
    val opening = if (totals.size == 7) pick(
        "You logged a drink every day $span. I noticed. I notice everything.",
        "Sips every day $span. I have decided to be impressed.",
        "A drink every day $span. I was there for all of it, mostly awake.",
    ) else pick(
        "You logged ${totals.size} of 7 days $span. I kept count from the windowsill.",
        "${totals.size} of 7 days made it into the log $span. I checked it with one paw.",
        "I have ${totals.size} of 7 days on record for $span. The rest I spent stretching.",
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
    val entries = week.flatMap { logs[it].orEmpty() }
    val poured = entries.sumOf { it.ml }
    val caffeinated = entries.filter { it.drink == Drink.Coffee || it.drink == Drink.Tea || it.drink == Drink.Soda }.sumOf { it.ml }
    val water = entries.filter { it.drink == Drink.Water }.sumOf { it.ml }
    val mixLine = when {
        poured > 0 && caffeinated * 100 > poured * 35 -> pick(
            "Plenty of coffee, tea, and soda in the mix.",
            "Lots of buzz in the glass $span.",
            "A bold week for coffee, tea, and soda.",
        )
        poured > 0 && water * 100 >= poured * 90 -> pick(
            "Almost pure water all week. Clean work.",
            "Mostly plain water, crisp and steady.",
            "Nearly all water $span. Classic.",
        )
        else -> null
    }
    val freezeLine = if (week.any { it in frozen }) "A streak freeze covered a day off. Very sensible. I take many." else null
    return listOfNotNull(opening, star, goalLine, mixLine, freezeLine, signOff).joinToString(" ")
}
