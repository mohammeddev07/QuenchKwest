package hero.water

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {
    @Test fun showsDownloadOnlyForNewerTrustedApk() {
        val url = "https://github.com/mohammeddev07/QuenchKwest/releases/download/v1.2/QuenchKwest.apk"
        val release = JSONObject("""{"tag_name":"v1.2","assets":[{"name":"app.apk","browser_download_url":"$url"}]}""")
        assertEquals(UpdateState.Available(Update("1.2", url)), releaseState(release, "1.1"))
        assertEquals(UpdateState.Current, releaseState(release, "1.2"))
        assertEquals(UpdateState.Current, releaseState(release, "1.3"))
        release.getJSONArray("assets").getJSONObject(0).put("browser_download_url", "https://example.com/app.apk")
        assertEquals(UpdateState.Unavailable, releaseState(release, "1.1"))
    }

    @Test fun missingReleaseDataIsNotReportedAsUpToDate() {
        assertEquals(UpdateState.Unavailable, releaseState(JSONObject(), "1.0"))
        assertEquals(UpdateState.Unavailable, releaseState(JSONObject("""{"tag_name":"v1.2"}"""), "1.0"))
    }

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
