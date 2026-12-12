package hero.water

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

/** A newer release on GitHub. [apkUrl] is the release's APK: the browser downloads it and the system installer takes over. */
data class Update(val version: String, val apkUrl: String)

private const val LATEST = "https://api.github.com/repos/mohammeddev07/QuenchKwest/releases/latest"

/** Dotted versions compared number by number, so 1.0.10 is newer than 1.0.9. */
fun isNewer(candidate: String, installed: String): Boolean {
    val a = candidate.split('.').map { it.toIntOrNull() ?: 0 }
    val b = installed.split('.').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (d != 0) return d > 0
    }
    return false
}

/** The latest release if it is newer than this install; null when up to date, offline, or the release has no APK. */
suspend fun checkForUpdate(ctx: Context): Update? = withContext(Dispatchers.IO) {
    runCatching {
        val installed = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: return@runCatching null
        val c = URL(LATEST).openConnection().apply { connectTimeout = 10_000; readTimeout = 10_000 }
        val release = JSONObject(c.getInputStream().bufferedReader().use { it.readText() })
        val version = release.getString("tag_name").removePrefix("v")
        val assets = release.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.getString("name").endsWith(".apk") }
        if (apk != null && isNewer(version, installed)) Update(version, apk.getString("browser_download_url")) else null
    }.getOrNull()
}

@Composable
fun UpdateBanner(u: Update, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    OptionCard(true, { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u.apkUrl))) }, modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Update available", style = MaterialTheme.typography.titleMedium)
                Text("Version ${u.version} is ready. Tap to download and install.", style = MaterialTheme.typography.bodyMedium)
            }
            Text("›", style = MaterialTheme.typography.titleLarge.copy(color = Muted))
        }
    }
}
