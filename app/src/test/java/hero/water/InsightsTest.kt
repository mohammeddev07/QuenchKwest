package hero.water

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsTest {
    private val monday = LocalDate.of(2026, 12, 21)
    private fun drink(hour: Int, ml: Int, kind: Drink = Drink.Water) = Entry(LocalTime.of(hour, 0), kind, ml)
    private fun ago(days: Int) = monday.minusDays(days.toLong())
    private val goal: (LocalDate) -> Int = { 2000 }

    @Test fun insightsNeedThreeLoggedDays() {
        val two = mapOf(ago(1) to listOf(drink(9, 500)), ago(2) to listOf(drink(9, 500)))
        assertNull(insightsOf(two, monday))
        assertNull(insightsOf(two + (monday to listOf(drink(9, 500))), monday))
        assertEquals(3, insightsOf(two + (ago(30) to listOf(drink(9, 500))), monday)?.days)
        assertNull(insightsOf(two + (ago(31) to listOf(drink(9, 500))), monday))
    }

    @Test fun partsOfTheDayAreAveragedOverLoggedDays() {
        val logs = mapOf(
            ago(1) to listOf(drink(5, 300), drink(12, 600)),
            ago(2) to listOf(drink(11, 300), drink(18, 900)),
            ago(3) to listOf(drink(4, 90), drink(23, 60)),
        )
        assertEquals(mapOf(DayPart.Morning to 200, DayPart.Afternoon to 200, DayPart.Evening to 300, DayPart.Night to 50),
            insightsOf(logs, monday)?.parts)
    }

    @Test fun weekdaysAndWeekendsAreAveragedSeparately() {
        val logs = mapOf(ago(1) to listOf(drink(9, 1000)), ago(2) to listOf(drink(9, 2000)), ago(3) to listOf(drink(9, 600)))
        val seen = insightsOf(logs, monday)
        assertEquals(600, seen?.weekday)
        assertEquals(1500, seen?.weekend)
        assertNull(insightsOf(mapOf(ago(3) to listOf(drink(9, 1)), ago(4) to listOf(drink(9, 1)), ago(5) to listOf(drink(9, 1))), monday)?.weekend)
    }

    @Test fun drinkMixUsesWhatWasPouredMostFirst() {
        val logs = mapOf(ago(1) to listOf(drink(9, 100, Drink.Tea)), ago(2) to listOf(drink(9, 700)), ago(3) to listOf(drink(9, 200, Drink.Coffee)))
        assertEquals(listOf(Drink.Water to 700, Drink.Coffee to 200, Drink.Tea to 100), insightsOf(logs, monday)?.mix)
    }

    @Test fun lastSevenDaysAgainstTheSevenBefore() {
        val logs = mapOf(ago(1) to listOf(drink(9, 1000)), ago(7) to listOf(drink(9, 2000)), ago(8) to listOf(drink(9, 500)), monday to listOf(drink(9, 9000)))
        val seen = insightsOf(logs, monday)
        assertEquals(1500, seen?.lastSeven)
        assertEquals(500, seen?.sevenBefore)
    }

    @Test fun diaryNamesTheBestDayOfLastWeek() {
        val logs = mapOf(ago(6) to listOf(drink(9, 2400)), ago(3) to listOf(drink(9, 900)), ago(8) to listOf(drink(9, 5000)), monday to listOf(drink(9, 5000)))
        val note = catDiary(logs, goal, emptySet(), monday)
        assertTrue(note, "Tuesday" in note)
        assertTrue(note, "2 of 7 days" in note)
    }

    @Test fun diaryStaysTheSameAllWeekAndChangesTheNext() {
        val logs = (1..20).associate { ago(it) to listOf(drink(9, 1000 + it)) }
        val note = catDiary(logs, goal, emptySet(), monday)
        for (day in 1L..6L) assertEquals(note, catDiary(logs, goal, emptySet(), monday.plusDays(day)))
        assertNotEquals(note, catDiary(logs, goal, emptySet(), monday.minusDays(7)))
    }

    @Test fun diaryMentionsAPerfectWeekAndAFreeze() {
        val full = (1..7).associate { ago(it) to listOf(drink(9, 2000)) }
        assertTrue("every day" in catDiary(full, goal, emptySet(), monday))
        assertTrue("freeze" in catDiary(full - ago(4), goal, setOf(ago(4)), monday))
        assertFalse("freeze" in catDiary(full - ago(4), goal, setOf(ago(9)), monday))
    }

    @Test fun quietWeekIsKind() {
        val note = catDiary(emptyMap(), goal, emptySet(), monday)
        assertTrue(note, "nap" in note)
    }

    @Test fun diaryDiffersByBuddyAndWeeksAgo() {
        val logs = (1..14).associate { ago(it) to listOf(drink(9, 2000)) }
        assertNotEquals(
            catDiary(logs, goal, emptySet(), monday, buddy = Buddy.Water),
            catDiary(logs, goal, emptySet(), monday, buddy = Buddy.Cola),
        )
        assertNotEquals(
            catDiary(logs, goal, emptySet(), monday, weeksAgo = 0),
            catDiary(logs, goal, emptySet(), monday, weeksAgo = 1),
        )
    }

    @Test fun trendAndMilestonesComputeDailyTotalsAndUnlocks() {
        val logs = (0..6).associate { ago(it) to listOf(drink(9, 2000)) }
        val trend = trendOf(logs, goal, monday, days = 14)
        assertEquals(14, trend.size)
        assertEquals(monday, trend.last().date)
        assertEquals(2000, trend.last().ml)
        assertEquals(0, trend.first().ml)

        val streak = streakOf(logs.keys, monday)
        val milestones = milestonesOf(logs, goal, streak)
        assertTrue(milestones.any { it.title == "7-day streak" && it.unlocked })
        assertTrue(milestones.any { it.title == "30-day streak" && !it.unlocked })
    }
}
