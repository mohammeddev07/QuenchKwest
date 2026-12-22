package hero.water

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class MoodTest {
    private val p = Profile(goalMl = 2400, wake = LocalTime.of(8, 0), sleep = LocalTime.of(20, 0))
    private val night = p.copy(wake = LocalTime.of(20, 0), sleep = LocalTime.of(8, 0))

    @Test fun paceRunsFromWakeToBedtime() {
        assertEquals(0, paceMl(p, LocalTime.of(6, 0)))
        assertEquals(0, paceMl(p, LocalTime.of(8, 0)))
        assertEquals(1200, paceMl(p, LocalTime.of(14, 0)))
        assertEquals(2400, paceMl(p, LocalTime.of(22, 0)))
    }

    @Test fun paceCountsBothPartsOfANightShift() {
        assertEquals(800, paceMl(night, LocalTime.of(4, 0)))
        assertEquals(1600, paceMl(night, LocalTime.of(12, 0)))
        assertEquals(2000, paceMl(night, LocalTime.of(22, 0)))
    }

    @Test fun asleepOutsideWakingHoursEvenAtTheGoal() {
        assertEquals(CatMood.Asleep, moodOf(p, 0, LocalTime.of(3, 0)))
        assertEquals(CatMood.Asleep, moodOf(p, 2400, LocalTime.of(21, 0)))
        assertEquals(CatMood.Asleep, moodOf(night, 0, LocalTime.of(12, 0)))
    }

    @Test fun thrilledOnceTheGoalIsMet() {
        assertEquals(CatMood.Content, moodOf(p, 2399, LocalTime.of(19, 0)))
        assertEquals(CatMood.Thrilled, moodOf(p, 2400, LocalTime.of(9, 0)))
    }

    @Test fun dozyAQuarterOfTheGoalBehindPace() {
        assertEquals(CatMood.Content, moodOf(p, 601, LocalTime.of(14, 0)))
        assertEquals(CatMood.Dozy, moodOf(p, 600, LocalTime.of(14, 0)))
    }

    @Test fun theDayStartsContent() = assertEquals(CatMood.Content, moodOf(p, 0, LocalTime.of(8, 30)))
}
