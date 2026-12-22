package hero.water

import android.content.ActivityNotFoundException
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import java.io.IOException
import org.json.JSONException
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

data class Update(val version: String, val apkUrl: String)

private const val LATEST = "https://api.github.com/repos/mohammeddev07/QuenchKwest/releases/latest"
private const val DOWNLOADS = "https://github.com/mohammeddev07/QuenchKwest/releases/download/"

fun isOurRelease(url: String) = url.startsWith(DOWNLOADS) && ".." !in url

fun isNewer(candidate: String, installed: String): Boolean {
    val a = candidate.split('.').map { it.toIntOrNull() ?: 0 }
    val b = installed.split('.').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (d != 0) return d > 0
    }
    return false
}

sealed interface UpdateState {
    data object Checking : UpdateState
    data object Current : UpdateState
    data object Unavailable : UpdateState
    data class Available(val release: Update) : UpdateState
}

fun releaseState(release: JSONObject, installed: String): UpdateState {
    val version = release.optString("tag_name").removePrefix("v")
    if (!version.matches(Regex("""[0-9]+(\.[0-9]+)*"""))) return UpdateState.Unavailable
    if (!isNewer(version, installed)) return UpdateState.Current
    val assets = release.optJSONArray("assets") ?: return UpdateState.Unavailable
    for (index in 0 until assets.length()) {
        val asset = assets.optJSONObject(index) ?: continue
        val url = asset.optString("browser_download_url")
        if (asset.optString("name").endsWith(".apk") && isOurRelease(url))
            return UpdateState.Available(Update(version, url))
    }
    return UpdateState.Unavailable
}

private suspend fun checkForUpdate() = withContext(Dispatchers.IO) {
    try {
        val connection = URL(LATEST).openConnection().apply { connectTimeout = 10_000; readTimeout = 10_000 }
        val release = JSONObject(connection.getInputStream().bufferedReader().use { it.readText() })
        releaseState(release, BuildConfig.VERSION_NAME)
    } catch (_: IOException) {
        UpdateState.Unavailable
    } catch (_: JSONException) {
        UpdateState.Unavailable
    }
}

@Composable
fun AppUpdates() {
    val ctx = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Checking) }
    var launchFailed by remember { mutableStateOf(false) }
    LaunchedEffect(attempt) { state = checkForUpdate() }
    val result = state
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
        Text("QuenchKwest ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
        SkeletonHandoff(
            ready = result != UpdateState.Checking,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            skeleton = {
                Column {
                    SkeletonBar(Modifier.fillMaxWidth(0.68f).height(16.dp))
                    Spacer(Modifier.height(6.dp))
                    SkeletonBar(Modifier.width(96.dp).height(14.dp))
                }
            },
        ) {
            Column {
                val status = when (result) {
                    UpdateState.Checking -> "Checking for updates…"
                    UpdateState.Current -> "You’re up to date."
                    UpdateState.Unavailable -> "Couldn’t check for updates. Try again later."
                    is UpdateState.Available -> "Version ${result.release.version} is available."
                }
                Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
                if (result is UpdateState.Available) {
                    TextButton({
                        try {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, result.release.apkUrl.toUri()))
                            launchFailed = false
                        } catch (_: ActivityNotFoundException) { launchFailed = true }
                    }, contentPadding = PaddingValues(0.dp)) { Text("Download update", style = MaterialTheme.typography.labelLarge) }
                    if (launchFailed) Text("A browser is needed to open the download.", color = MaterialTheme.colorScheme.error)
                } else if (result != UpdateState.Checking) {
                    TextButton({ state = UpdateState.Checking; attempt++ }, contentPadding = PaddingValues(0.dp)) {
                        Text(if (result == UpdateState.Current) "Check again" else "Retry", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
