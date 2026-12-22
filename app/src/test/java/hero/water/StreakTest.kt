package hero.water

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakTest {
    private val today = LocalDate.of(2026, 12, 21)
    private fun ago(vararg days: Int) = days.map { today.minusDays(it.toLong()) }.toSet()
    private fun span(from: Int, to: Int) = (to..from).map { today.minusDays(it.toLong()) }.toSet()

    @Test fun nothingLoggedMeansNoStreak() = assertEquals(Streak(0, 0, 0, emptySet()), streakOf(emptySet(), today))

    @Test fun todayIsNotMissedYet() = assertEquals(Streak(3, 3, 0, emptySet()), streakOf(span(3, 1), today))

    @Test fun sevenLoggedDaysEarnAFreeze() {
        assertEquals(0, streakOf(span(5, 0), today).freezes)
        assertEquals(1, streakOf(span(6, 0), today).freezes)
    }

    @Test fun noMoreThanTwoFreezesAreHeld() = assertEquals(2, streakOf(span(29, 0), today).freezes)

    @Test fun aFreezeCoversAMissedDayWithoutCountingIt() =
        assertEquals(Streak(9, 9, 0, ago(2)), streakOf(span(10, 0) - ago(2) - ago(10), today))

    @Test fun aGapLongerThanTheFreezesEndsTheStreak() {
        val streak = streakOf(span(12, 5) + ago(1, 0), today)
        assertEquals(2, streak.current)
        assertEquals(8, streak.best)
        assertEquals(ago(4), streak.frozen)
    }

    @Test fun withoutAFreezeAMissedDayEndsTheStreak() = assertEquals(1, streakOf(ago(3, 2, 0), today).current)

    @Test fun daysAfterTodayAreIgnored() = assertEquals(Streak(1, 1, 0, emptySet()), streakOf(ago(0, -1, -3), today))
}
