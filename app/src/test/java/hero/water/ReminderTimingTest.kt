package hero.water

import java.time.LocalTime
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderTimingTest {
    private val day = ZonedDateTime.parse("2026-12-11T00:00:00-06:00[America/Chicago]")
    private val profile = Profile(reminders = true, goalMl = 2000)
    private fun at(hour: Int, minute: Int = 0) = day.withHour(hour).withMinute(minute)
    private fun drink(hour: Int, ml: Int = 250, minute: Int = 0) = Entry(LocalTime.of(hour, minute), Drink.Water, ml)

    @Test fun offMeansNoAlarm() {
        assertNull(nextReminder(profile.copy(reminders = false), at(10), emptyList(), emptyList(), null))
    }

    @Test fun firstCheckWaitsForWakeAndOverdueCheckIsDueNow() {
        assertEquals(at(8), nextReminder(profile, at(5), emptyList(), emptyList(), null))
        assertEquals(at(13), nextReminder(profile, at(13), emptyList(), emptyList(), null))
        assertEquals(at(8).plusDays(1), nextReminder(profile, at(23), emptyList(), emptyList(), null))
    }

    @Test fun newDrinkMovesEvenAnAlreadyDueAlarmAndUndoRestoresIt() {
        val before = listOf(drink(8))
        val after = before + Entry(LocalTime.of(14, 29), Drink.Coffee, 150)
        assertEquals(at(16, 29), nextReminder(profile, at(14, 30), after.reversed(), emptyList(), null))
        assertEquals(at(14, 30), nextReminder(profile, at(14, 30), before, emptyList(), null))
    }

    @Test fun onPaceWaitsUntilBehindAndCompletedGoalWaitsForTomorrow() {
        assertEquals(at(15).plusSeconds(1), nextReminder(profile, at(12), listOf(drink(9, 1000)), emptyList(), null))
        assertEquals(at(8).plusDays(1), nextReminder(profile, at(15), listOf(drink(9, 2000)), emptyList(), null))
    }

    @Test fun duplicateBroadcastAndBedtimeStayQuiet() {
        assertEquals(at(15), nextReminder(profile, at(13), emptyList(), emptyList(), at(13).toInstant()))
        assertEquals(at(8).plusDays(1), nextReminder(profile, at(22), listOf(drink(21, minute = 45)), emptyList(), null))
    }

    @Test fun recentDrinkSurvivesMidnightForNightWorkers() {
        val night = profile.copy(wake = LocalTime.of(17, 0), sleep = LocalTime.of(8, 0))
        assertEquals(at(1, 50), nextReminder(night, at(0, 10), emptyList(), listOf(drink(23, minute = 50)), null))
        assertEquals(at(18), nextReminder(night, at(11), emptyList(), emptyList(), null))
    }

    @Test fun dstJumpStillGivesTwoElapsedHours() {
        val night = profile.copy(wake = LocalTime.of(17, 0), sleep = LocalTime.of(8, 0))
        val now = ZonedDateTime.parse("2026-03-08T01:30:00-06:00[America/Chicago]")
        assertEquals(now.plusHours(2), nextReminder(night, now, listOf(drink(1, minute = 30)), emptyList(), null))
    }
}
