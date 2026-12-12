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

    @Test fun onlyOurReleaseDownloadsAreOffered() {
        assertTrue(isOurRelease("https://github.com/mohammeddev07/QuenchKwest/releases/download/v1.0.5/QuenchKwest-v1.0.5.apk"))
        assertFalse(isOurRelease("https://evil.example/releases/download/v1.0.5/a.apk"))
        assertFalse(isOurRelease("http://github.com/mohammeddev07/QuenchKwest/releases/download/v1/a.apk"))
        assertFalse(isOurRelease("https://github.com/mohammeddev07/QuenchKwest/releases/download/../../x"))
    }
}
