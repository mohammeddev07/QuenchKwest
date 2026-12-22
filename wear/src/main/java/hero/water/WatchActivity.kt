package hero.water

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.google.android.gms.wearable.DataClient
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class WatchActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val link = WatchLink(this)
        setContent { WatchTheme { Connected(link) } }
    }
}

@Composable
private fun Connected(link: WatchLink) {
    val scope = rememberCoroutineScope()
    var held by remember { mutableStateOf<Held?>(null) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var added by remember { mutableStateOf<WatchDrink?>(null) }
    var failed by remember { mutableStateOf(false) }

    suspend fun attempt(block: suspend () -> Unit) {
        try {
            block()
            held = link.held()
            now = LocalDateTime.now()
            failed = false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("QuenchKwest", "Watch data unavailable", e)
            failed = true
        }
    }
    LifecycleResumeEffect(link) {
        val listener = DataClient.OnDataChangedListener { scope.launch { attempt {} } }
        link.client.addListener(listener)
        scope.launch { attempt {} }
        onPauseOrDispose { link.client.removeListener(listener) }
    }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = LocalDateTime.now() } }

    WatchApp(
        day = held?.day(now), loading = held == null && !failed, failed = failed, added = added?.entry,
        onAdd = { drink, ml -> scope.launch { attempt { added = link.add(drink, ml) } } },
        onUndo = { added?.let { drink -> added = null; scope.launch { attempt { link.undo(drink) } } } },
        onAddedShown = { added = null },
    )
}
