package hero.water

import android.content.ComponentName
import android.graphics.Bitmap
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
import androidx.wear.protolayout.TimelineBuilders.TimeInterval
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.protolayout.TimelineBuilders.TimelineEntry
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
import androidx.wear.protolayout.types.LayoutColor
import androidx.wear.protolayout.types.argb
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import hero.water.shared.R
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val ADD = "add:"
private const val UNDO = "undo:"
private const val UNDO_MS = 10_000L
private const val IMAGES = "2"
private const val TILE_CAT_PX = 150
private const val PATIENCE_MS = 4_000L
private const val FRESH_MS = 15 * 60_000L
private const val RETRY_MS = 60_000L
private fun tileColors(buddy: Buddy): ColorScheme {
    val (primary, onPrimary) = when (buddy) {
        Buddy.Water -> 0xFF8CC8FF.toInt() to 0xFF00325A.toInt()
        Buddy.Milk -> 0xFFA6C4F5.toInt() to 0xFF0F2C59.toInt()
        Buddy.Coffee -> 0xFFF0AD77.toInt() to 0xFF4A2200.toInt()
        Buddy.Cola -> 0xFFFF8C73.toInt() to 0xFF541206.toInt()
    }
    return ColorScheme(
        primary = primary.argb, onPrimary = onPrimary.argb,
        surfaceContainerHigh = 0xFF2B3A49.toInt().argb, onSurface = 0xFFF1F5FA.toInt().argb,
    )
}

private data class Fresh(val drink: WatchDrink, val until: Long)

private data class Shown(val day: WatchDay?, val undo: Fresh?)

private var fresh: Fresh? = null

class WatchTile : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onTileRequest(request: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        CallbackToFutureAdapter.getFuture { reply ->
            scope.launch {
                try {
                    val loaded = runCatching { withTimeout(PATIENCE_MS) { load(request.currentState.lastClickableId) } }
                        .onFailure { Log.w("QuenchKwest", "Tile couldn't read today", it) }
                    val day = loaded.getOrNull()?.day
                    fun layout(undo: WatchDrink?) = LayoutElementBuilders.Layout.fromLayoutElement(
                        materialScope(this@WatchTile, request.deviceConfiguration, allowDynamicTheme = false, defaultColorScheme = tileColors(day?.buddy ?: Buddy.Water)) {
                            if (loaded.isFailure) unreachable() else if (day == null) setUp() else today(day, undo)
                        })
                    val timeline = Timeline.Builder()
                    loaded.getOrNull()?.undo?.let { undo ->
                        timeline.addTimelineEntry(TimelineEntry.Builder().setLayout(layout(undo.drink))
                            .setValidity(TimeInterval.Builder().setStartMillis(undo.until - UNDO_MS).setEndMillis(undo.until).build()).build())
                    }
                    timeline.addTimelineEntry(TimelineEntry.Builder().setLayout(layout(null)).build())
                    reply.set(TileBuilders.Tile.Builder().setResourcesVersion(imagesVersion()).setFreshnessIntervalMillis(if (loaded.isFailure) RETRY_MS else FRESH_MS)
                        .setTileTimeline(timeline.build()).build())
                } catch (e: Exception) {
                    reply.setException(e)
                }
            }
            "tile"
        }

    override fun onTileResourcesRequest(request: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        CallbackToFutureAdapter.getFuture { reply ->
            reply.set(ResourceBuilders.Resources.Builder().setVersion(request.version).apply {
                val outfit = catOutfit(LocalDate.now())
                CatMood.entries.forEach { mood ->
                    addIdToImageMapping(mood.name, ResourceBuilders.ImageResource.Builder().apply {
                        if (outfit.plain) setAndroidResourceByResId(
                            ResourceBuilders.AndroidImageResourceByResId.Builder().setResourceId(tileFrame(mood)).build())
                        else setInlineResource(dressed(mood, outfit))
                    }.build())
                }
            }.build())
            "images"
        }

    private fun imagesVersion() = catOutfit(LocalDate.now()).let { "$IMAGES-${it.hat}-${it.lantern}" }

    private fun dressed(mood: CatMood, outfit: CatOutfit): ResourceBuilders.InlineImageResource {
        val still = catStill(resources, tileFrame(mood), outfit, TILE_CAT_PX)
        val png = ByteArrayOutputStream().also { still.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        return ResourceBuilders.InlineImageResource.Builder().setData(png).setWidthPx(still.width).setHeightPx(still.height)
            .setFormat(ResourceBuilders.IMAGE_FORMAT_UNDEFINED).build()
    }

    private suspend fun load(clicked: String): Shown {
        val link = WatchLink(this)
        val held = link.held()
        val day = held.day(LocalDateTime.now()) ?: return Shown(null, null)
        val changed = when {
            clicked.startsWith(ADD) -> add(link, held, clicked.removePrefix(ADD))
            clicked.startsWith(UNDO) -> undo(link, held, clicked.removePrefix(UNDO))
            else -> false
        }
        return Shown(if (changed) link.held().day(LocalDateTime.now()) ?: day else day, fresh?.takeIf { it.until > System.currentTimeMillis() })
    }

    private suspend fun add(link: WatchLink, held: Held, click: String): Boolean {
        val id = click.substringAfter(':')
        val ml = click.substringBefore(':').toIntOrNull()
        if (ml == null || held.knows(id)) return false
        fresh = Fresh(link.add(Drink.Water, ml, id), System.currentTimeMillis() + UNDO_MS)
        return true
    }

    private suspend fun undo(link: WatchLink, held: Held, click: String): Boolean {
        val drink = decodeDrink(click.substringBefore(':'), click.substringAfter(':'))
        if (drink == null || held.undid(drink.id)) return false
        if (fresh?.drink?.id == drink.id) fresh = null
        link.undo(drink)
        return true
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

    private fun cat(mood: CatMood, height: Float = 50f): LayoutElementBuilders.Image {
        val outfit = catOutfit(LocalDate.now())
        return LayoutElementBuilders.Image.Builder().setResourceId(mood.name)
            .setWidth(dp(height * .9f * outfit.stillWidth)).setHeight(dp(height * outfit.stillHeight)).build()
    }

    private fun MaterialScope.today(day: WatchDay, undo: WatchDrink?) = LayoutElementBuilders.Box.Builder().setWidth(expand()).setHeight(expand())
        .setModifiers(Modifiers.Builder().setClickable(open()).build())
        .addContent(LayoutElementBuilders.Column.Builder()
            .addContent(LayoutElementBuilders.Box.Builder()
                .addContent(circularProgressIndicator(staticProgress = (day.ml / day.goalMl.toFloat()).coerceIn(0f, 1f), size = dp(64f),
                    colors = ProgressIndicatorColors(colorScheme.primary, colorScheme.surfaceContainerHigh)))
                .addContent(cat(day.mood, 38f))
                .build())
            .addContent(gap(6f))
            .addContent(sizes(day))
            .addContent(gap(4f))
            .addContent(LayoutElementBuilders.Box.Builder().setHeight(dp(40f)).setWidth(dp(96f))
                .addContent(if (undo != null) undoButton(day.units, undo)
                    else text("${day.percent}% today".layoutString, color = colorScheme.onSurface, typography = Typography.TITLE_MEDIUM))
                .build())
            .build())
        .build()

    private fun gap(height: Float) = LayoutElementBuilders.Spacer.Builder().setHeight(dp(height)).build()

    private fun MaterialScope.sizes(day: WatchDay) = LayoutElementBuilders.Row.Builder().apply {
        day.sizes.forEachIndexed { i, ml ->
            if (i > 0) addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(4f)).build())
            val usual = ml == day.water
            val ink = if (usual) colorScheme.onPrimary else colorScheme.onSurface
            addContent(pill(52f, 52f, if (usual) colorScheme.primary else colorScheme.surfaceContainerHigh,
                "$ADD$ml:${newDrinkId()}", "Add ${day.units.format(ml)} water",
                LayoutElementBuilders.Column.Builder()
                    .addContent(text(day.units.amount(ml).layoutString, color = ink, typography = Typography.LABEL_MEDIUM))
                    .addContent(text(day.units.label.layoutString, color = ink, typography = Typography.BODY_EXTRA_SMALL))
                    .build()))
        }
    }.build()

    private fun MaterialScope.undoButton(units: Units, drink: WatchDrink) = pill(88f, 40f, colorScheme.surfaceContainerHigh,
        "$UNDO${drink.id}:${encodeDrink(drink)}", "Undo ${units.format(drink.entry.ml)} water",
        text("Undo".layoutString, color = colorScheme.onSurface, typography = Typography.LABEL_MEDIUM))

    private fun pill(width: Float, height: Float, color: LayoutColor, id: String, description: String, content: LayoutElementBuilders.LayoutElement) =
        LayoutElementBuilders.Box.Builder().setWidth(dp(width)).setHeight(dp(height))
            .setModifiers(Modifiers.Builder()
                .setBackground(Background.Builder().setColor(color.prop).setCorner(Corner.Builder().setRadius(dp(height / 2)).build()).build())
                .setClickable(clickable(loadAction(), id))
                .setSemantics(Semantics.Builder().setContentDescription(description).build())
                .build())
            .addContent(content)
            .build()
}

fun tileFrame(mood: CatMood) = when (mood) {
    CatMood.Asleep -> R.drawable.cat_z0
    CatMood.Dozy -> R.drawable.cat_z10
    CatMood.Content -> R.drawable.cat_i0
    CatMood.Thrilled -> R.drawable.cat_j2
}
