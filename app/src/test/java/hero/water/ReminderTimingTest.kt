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

    private val habit = List(7) { listOf(drink(10), drink(15, minute = it)) }

    @Test fun usualTimesNeedAWeekOfDrinks() {
        assertEquals(emptyList<LocalTime>(), usualTimes(habit.take(6)))
        assertEquals(listOf(LocalTime.of(10, 0), LocalTime.of(15, 3)), usualTimes(habit))
    }

    @Test fun usualTimesNeedHalfTheDaysWithinTheSameHour() {
        val rest = List(5) { listOf(drink(8 + it * 2)) }
        assertEquals(listOf(LocalTime.of(19, 0)), usualTimes(List(5) { listOf(drink(19)) } + rest))
        assertEquals(emptyList<LocalTime>(), usualTimes(List(4) { listOf(drink(19)) } + rest + listOf(listOf(drink(21)))))
    }

    @Test fun severalDrinksOnOneDayCountOnce() {
        val busy = listOf(List(6) { drink(12, minute = it) })
        assertEquals(emptyList<LocalTime>(), usualTimes(busy + List(6) { listOf(drink(6 + it * 2)) }))
    }

    @Test fun nudgeWaitsForTenMinutesBeforeAUsualTime() {
        val usual = listOf(LocalTime.of(15, 0))
        assertEquals(at(14, 50), nextReminder(profile, at(13), listOf(drink(11)), emptyList(), null, usual))
        assertEquals(at(14, 50), nextReminder(profile, at(14), listOf(drink(11)), emptyList(), null, usual))
    }

    @Test fun usualTimeTwoHoursAwayIsNotWaitedFor() {
        assertEquals(at(13), nextReminder(profile, at(12), listOf(drink(11)), emptyList(), null, listOf(LocalTime.of(15, 10))))
    }

    @Test fun lateAlarmStillDeliversInsteadOfWaitingForTheNextUsualTime() {
        val usual = listOf(LocalTime.of(15, 0), LocalTime.of(16, 30))
        assertEquals(at(14, 52), nextReminder(profile, at(14, 52), listOf(drink(11)), emptyList(), null, usual))
        assertEquals(at(15, 20), nextReminder(profile, at(15, 20), listOf(drink(11)), emptyList(), null, usual))
    }

    @Test fun usualTimeNeverPushesANudgePastBedtime() {
        val early = profile.copy(sleep = LocalTime.of(14, 0))
        assertEquals(at(13), nextReminder(early, at(12), listOf(drink(11)), emptyList(), null, listOf(LocalTime.of(14, 30))))
    }

    @Test fun snoozeDelaysReminderUntilSnoozeEnds() {
        val snoozed = at(14).toInstant()
        assertEquals(at(14), nextReminder(profile, at(13), emptyList(), emptyList(), null, snoozeUntil = snoozed))
    }
}
