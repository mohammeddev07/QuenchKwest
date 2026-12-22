package hero.water

import java.time.LocalDate

private const val FREEZE_EVERY = 7
private const val MAX_FREEZES = 2

data class Streak(val current: Int, val best: Int, val freezes: Int, val frozen: Set<LocalDate>)

fun streakOf(logged: Set<LocalDate>, today: LocalDate): Streak {
    var day = logged.minOrNull() ?: return Streak(0, 0, 0, emptySet())
    var current = 0
    var best = 0
    var freezes = 0
    val frozen = mutableSetOf<LocalDate>()
    while (day <= today) {
        when {
            day in logged -> {
                current++
                best = maxOf(best, current)
                if (current % FREEZE_EVERY == 0) freezes = minOf(freezes + 1, MAX_FREEZES)
            }
            day == today -> Unit
            current > 0 && freezes > 0 -> {
                freezes--
                frozen += day
            }
            else -> {
                current = 0
                freezes = 0
            }
        }
        day = day.plusDays(1)
    }
    return Streak(current, best, freezes, frozen)
}

fun currentStreak(logged: Set<LocalDate>, today: LocalDate = LocalDate.now()) = streakOf(logged, today).current
