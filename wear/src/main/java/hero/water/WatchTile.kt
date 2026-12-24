package hero.water

import android.content.ComponentName
import android.util.Log
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders.Background
import androidx.wear.protolayout.ModifiersBuilders.Corner
import androidx.wear.protolayout.ModifiersBuilders.Modifiers
import androidx.wear.protolayout.ModifiersBuilders.Semantics
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.protolayout.material3.ColorScheme
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.ProgressIndicatorColors
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.circularProgressIndicator
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.protolayout.modifiers.loadAction
import androidx.wear.protolayout.types.argb
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import hero.water.shared.R
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val ADD = "add:"
private const val IMAGES = "1"
private const val PATIENCE_MS = 4_000L
private const val FRESH_MS = 15 * 60_000L
private const val RETRY_MS = 60_000L
private val colors = ColorScheme(primary = 0xFF8CC8FF.toInt().argb, onPrimary = 0xFF00325A.toInt().argb)

class WatchTile : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onTileRequest(request: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        CallbackToFutureAdapter.getFuture { reply ->
            scope.launch {
                try {
                    val loaded = runCatching { withTimeout(PATIENCE_MS) { load(request.currentState.lastClickableId) } }
                        .onFailure { Log.w("QuenchKwest", "Tile couldn't read today", it) }
                    val day = loaded.getOrNull()
                    val layout = materialScope(this@WatchTile, request.deviceConfiguration, allowDynamicTheme = false, defaultColorScheme = colors) {
                        if (loaded.isFailure) unreachable() else if (day == null) setUp() else today(day)
                    }
                    reply.set(TileBuilders.Tile.Builder().setResourcesVersion(IMAGES).setFreshnessIntervalMillis(if (loaded.isFailure) RETRY_MS else FRESH_MS)
                        .setTileTimeline(Timeline.fromLayoutElement(layout)).build())
                } catch (e: Exception) {
                    reply.setException(e)
                }
            }
            "tile"
        }

    override fun onTileResourcesRequest(request: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        CallbackToFutureAdapter.getFuture { reply ->
            reply.set(ResourceBuilders.Resources.Builder().setVersion(IMAGES).apply {
                CatMood.entries.forEach { mood ->
                    addIdToImageMapping(mood.name, ResourceBuilders.ImageResource.Builder().setAndroidResourceByResId(
                        ResourceBuilders.AndroidImageResourceByResId.Builder().setResourceId(tileFrame(mood)).build()).build())
                }
            }.build())
            "images"
        }

    private suspend fun load(clicked: String): WatchDay? {
        val link = WatchLink(this)
        val held = link.held()
        val day = held.day(LocalDateTime.now()) ?: return null
        val tapped = clicked.takeIf { it.startsWith(ADD) }?.removePrefix(ADD)
        if (tapped == null || held.knows(tapped)) return day
        link.add(day.quick.first, day.quick.second, tapped)
        return link.held().day(LocalDateTime.now()) ?: day
    }

    private fun open() = clickable(ActionBuilders.launchAction(ComponentName(this, WatchActivity::class.java)), "open")

    private fun MaterialScope.setUp() = primaryLayout(
        mainSlot = { text("Open QuenchKwest on your phone".layoutString, maxLines = 3, typography = Typography.BODY_LARGE) },
        onClick = open(),
    )

    private fun MaterialScope.unreachable() = LayoutElementBuilders.Box.Builder().setWidth(expand()).setHeight(expand())
        .setModifiers(Modifiers.Builder().setClickable(clickable(loadAction(), "refresh")).build())
        .addContent(LayoutElementBuilders.Column.Builder()
            .addContent(cat(CatMood.Content))
            .addContent(gap(8f))
            .addContent(text("Tap to refresh".layoutString, color = colorScheme.onSurface, typography = Typography.TITLE_MEDIUM))
            .build())
        .build()

    private fun cat(mood: CatMood) = LayoutElementBuilders.Image.Builder().setResourceId(mood.name).setWidth(dp(45f)).setHeight(dp(50f)).build()

    private fun MaterialScope.today(day: WatchDay) = LayoutElementBuilders.Box.Builder().setWidth(expand()).setHeight(expand())
        .setModifiers(Modifiers.Builder().setClickable(open()).build())
        .addContent(LayoutElementBuilders.Column.Builder()
            .addContent(text("${day.percent}% today".layoutString, color = colorScheme.onSurface, typography = Typography.TITLE_MEDIUM))
            .addContent(gap(4f))
            .addContent(LayoutElementBuilders.Box.Builder()
                .addContent(circularProgressIndicator(staticProgress = (day.ml / day.goalMl.toFloat()).coerceIn(0f, 1f), size = dp(82f),
                    colors = ProgressIndicatorColors(colorScheme.primary, colorScheme.surfaceContainerHigh)))
                .addContent(cat(day.mood))
                .build())
            .addContent(gap(6f))
            .addContent(addButton(day))
            .build())
        .build()

    private fun gap(height: Float) = LayoutElementBuilders.Spacer.Builder().setHeight(dp(height)).build()

    private fun MaterialScope.addButton(day: WatchDay): LayoutElementBuilders.LayoutElement {
        val (drink, ml) = day.quick
        val amount = day.units.format(ml)
        return LayoutElementBuilders.Box.Builder().setWidth(dp(106f)).setHeight(dp(36f))
            .setModifiers(Modifiers.Builder()
                .setBackground(Background.Builder().setColor(colorScheme.primary.prop).setCorner(Corner.Builder().setRadius(dp(18f)).build()).build())
                .setClickable(clickable(loadAction(), ADD + newDrinkId()))
                .setSemantics(Semantics.Builder().setContentDescription("Add $amount ${drink.label.lowercase()}").build())
                .build())
            .addContent(text("+ $amount".layoutString, color = colorScheme.onPrimary, typography = Typography.LABEL_MEDIUM))
            .build()
    }
}

fun tileFrame(mood: CatMood) = when (mood) {
    CatMood.Asleep -> R.drawable.cat_z0
    CatMood.Dozy -> R.drawable.cat_z10
    CatMood.Content -> R.drawable.cat_i0
    CatMood.Thrilled -> R.drawable.cat_j2
}
