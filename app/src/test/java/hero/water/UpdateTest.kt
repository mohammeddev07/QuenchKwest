package hero.water

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {
    @Test fun comparesNumberByNumber() {
        assertTrue(isNewer("1.0.10", "1.0.9"))
        assertTrue(isNewer("1.1", "1.0.99"))
        assertTrue(isNewer("1.0.1", "1.0"))
        assertFalse(isNewer("1.0.9", "1.0.9"))
        assertFalse(isNewer("1.0", "1.0.0"))
        assertFalse(isNewer("1.0.9", "1.0.10"))
    }
}
