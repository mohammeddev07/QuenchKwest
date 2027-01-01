package hero.water

import org.junit.Assert.assertEquals
import org.junit.Test

class MotionPaceTest {
    @Test fun runsAtFullSpeedThenEasesToRest() {
        assertEquals(1f, motionPace(0f), 0f)
        assertEquals(1f, motionPace(10f), 0f)
        assertEquals(.5f, motionPace(11f), 0f)
        assertEquals(0f, motionPace(12f), 0f)
        assertEquals(0f, motionPace(60f), 0f)
    }
}
