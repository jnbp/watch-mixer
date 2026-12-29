package io.github.jnbp.watchmixer.wear

import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.degrees
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders.ARC_ANCHOR_END
import androidx.wear.protolayout.LayoutElementBuilders.ARC_ANCHOR_START
import androidx.wear.protolayout.LayoutElementBuilders.Arc
import androidx.wear.protolayout.LayoutElementBuilders.ArcLine
import androidx.wear.protolayout.LayoutElementBuilders.Box
import androidx.wear.protolayout.LayoutElementBuilders.Column
import androidx.wear.protolayout.LayoutElementBuilders.FONT_WEIGHT_BOLD
import androidx.wear.protolayout.LayoutElementBuilders.FONT_WEIGHT_NORMAL
import androidx.wear.protolayout.LayoutElementBuilders.FontStyle
import androidx.wear.protolayout.LayoutElementBuilders.Image
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.LayoutElementBuilders.Row
import androidx.wear.protolayout.LayoutElementBuilders.Spacer
import androidx.wear.protolayout.LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE
import androidx.wear.protolayout.LayoutElementBuilders.Text
import androidx.wear.protolayout.ModifiersBuilders.Background
import androidx.wear.protolayout.ModifiersBuilders.Clickable
import androidx.wear.protolayout.ModifiersBuilders.Corner
import androidx.wear.protolayout.ModifiersBuilders.Modifiers
import androidx.wear.protolayout.ModifiersBuilders.Semantics
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.protolayout.TypeBuilders.StringProp
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val WHITE = 0xffffffff.toInt()
private const val SOFT = 0xffaab4c0.toInt()
private const val TRACK = 0xff2a3440.toInt()
private const val ACCENT = 0xffffbe2e.toInt()
private const val BUTTON = 0xff26303c.toInt()

/** A page beside the watch face. The system asks for it when it is due, and nothing runs in between. */
abstract class MixerTile : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** After so many milliseconds the system may ask again. 0 is never. */
    open val fresh: Long = 0

    /** [tapped] is the id of the button that led to this request, or empty. */
    abstract suspend fun layout(tapped: String): LayoutElement

    override fun onTileRequest(request: RequestBuilders.TileRequest): ListenableFuture<Tile> = CallbackToFutureAdapter.getFuture { answer ->
        scope.launch {
            try {
                val layout = layout(request.currentState.lastClickableId)
                answer.set(Tile.Builder().setResourcesVersion("1").setFreshnessIntervalMillis(fresh).setTileTimeline(Timeline.fromLayoutElement(layout)).build())
            } catch (e: Exception) {
                answer.setException(e)
            }
        }
        "tile"
    }

    override fun onTileResourcesRequest(request: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> = CallbackToFutureAdapter.getFuture { answer ->
        val resources = ResourceBuilders.Resources.Builder().setVersion("1")
        for ((name, id) in listOf("watch" to R.drawable.ic_watch, "phone" to R.drawable.ic_phone, "countdown" to R.drawable.ic_countdown, "counter" to R.drawable.ic_counter)) {
            resources.addIdToImageMapping(
                name, ResourceBuilders.ImageResource.Builder().setAndroidResourceByResId(ResourceBuilders.AndroidImageResourceByResId.Builder().setResourceId(id).build()).build(),
            )
        }
        answer.set(resources.build())
        "resources"
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    // ---- parts of a layout ----

    protected fun text(text: String, size: Float, color: Int = WHITE, bold: Boolean = false, lines: Int = 1): LayoutElement = Text.Builder()
        .setText(text).setMaxLines(lines).setOverflow(TEXT_OVERFLOW_ELLIPSIZE)
        .setFontStyle(FontStyle.Builder().setSize(sp(size)).setColor(argb(color)).setWeight(if (bold) FONT_WEIGHT_BOLD else FONT_WEIGHT_NORMAL).build()).build()

    protected fun image(name: String, size: Float): LayoutElement = Image.Builder().setResourceId(name).setWidth(dp(size)).setHeight(dp(size)).build()

    protected fun space(size: Float): LayoutElement = Spacer.Builder().setWidth(dp(size)).setHeight(dp(size)).build()

    protected fun column(vararg parts: LayoutElement): LayoutElement = Column.Builder().apply { parts.forEach { addContent(it) } }.build()

    protected fun screen(vararg parts: LayoutElement, tap: Clickable? = null, description: String? = null): LayoutElement {
        val modifiers = Modifiers.Builder()
        tap?.let { modifiers.setClickable(it) }
        description?.let { modifiers.setSemantics(Semantics.Builder().setContentDescription(StringProp.Builder(it).build()).build()) }
        return Box.Builder().setWidth(expand()).setHeight(expand()).setModifiers(modifiers.build()).apply { parts.forEach { addContent(it) } }.build()
    }

    /** A line along the rim from the bottom to the top, on the left or on the right. */
    protected fun half(left: Boolean, part: Float, color: Int): LayoutElement = Arc.Builder()
        .setAnchorAngle(degrees(if (left) 190f else 170f)).setAnchorType(if (left) ARC_ANCHOR_START else ARC_ANCHOR_END)
        .addContent(ArcLine.Builder().setLength(degrees(160 * part.coerceIn(0.005f, 1f))).setThickness(dp(9f)).setColor(argb(color)).build()).build()

    /** A line along the whole rim, from twelve on. */
    protected fun ring(part: Float, color: Int): LayoutElement = Arc.Builder().setAnchorAngle(degrees(0f)).setAnchorType(ARC_ANCHOR_START)
        .addContent(ArcLine.Builder().setLength(degrees(360 * part.coerceIn(0.005f, 1f))).setThickness(dp(9f)).setColor(argb(color)).build()).build()

    /** Opens the watch app, with the id of a [look] to switch to. */
    protected fun open(look: String? = null): Clickable {
        val activity = ActionBuilders.AndroidActivity.Builder().setPackageName(packageName).setClassName(MainActivity::class.java.name)
        look?.let { activity.addKeyToExtraMapping(MainActivity.LOOK, ActionBuilders.stringExtra(it)) }
        return Clickable.Builder().setId("open$look").setOnClick(ActionBuilders.LaunchAction.Builder().setAndroidActivity(activity.build()).build()).build()
    }
}

/** The battery of the watch on the left and the one of the phone on the right. */
class BatteryTile : MixerTile() {
    override val fresh = 15 * 60_000L

    override suspend fun layout(tapped: String): LayoutElement {
        val watch = Batteries.watch(this)
        val phone = Batteries.phone(this)
        fun side(icon: String, percent: Int?) = column(image(icon, 26f), space(4f), text(percent?.toString() ?: "–", 40f, bold = true), text("%", 14f, SOFT))
        return screen(
            half(true, 1f, TRACK), half(false, 1f, TRACK), half(true, watch / 100f, ACCENT), half(false, (phone ?: 0) / 100f, WHITE),
            Row.Builder().addContent(side("watch", watch)).addContent(space(26f)).addContent(side("phone", phone)).build(),
            description = getString(R.string.battery_description, phone?.toString() ?: "–", watch),
        )
    }
}

/** The days up to the date from the phone. */
class CountdownTile : MixerTile() {
    /** The number changes at midnight. */
    override val fresh: Long get() = Duration.between(LocalDateTime.now(), LocalDate.now().plusDays(1).atStartOfDay()).toMillis() + 1_000

    override suspend fun layout(tapped: String): LayoutElement {
        val day = FieldValues(this).countdown ?: return screen(column(image("countdown", 28f), space(8f), text(getString(R.string.countdown_empty), 15f, SOFT, lines = 3)), tap = open())
        val left = ChronoUnit.DAYS.between(LocalDate.now(), day).coerceAtLeast(0).toInt()
        return screen(
            column(
                image("countdown", 26f), text("$left", 64f, ACCENT, bold = true), text(resources.getQuantityString(R.plurals.days, left), 16f),
                space(4f), text(day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)), 14f, SOFT),
            ),
        )
    }
}

/** The daily goal. A tap anywhere counts one more. */
class CounterTile : MixerTile() {
    override val fresh = 60 * 60_000L

    override suspend fun layout(tapped: String): LayoutElement {
        val values = FieldValues(this)
        if (tapped == PLUS) values.countOne()
        val count = values.count
        return screen(
            ring(1f, TRACK), ring(count.toFloat() / values.goal, ACCENT),
            column(image("counter", 26f), text("$count", 60f, bold = true), text(getString(R.string.counter_of, values.goal), 15f, SOFT)),
            tap = Clickable.Builder().setId(PLUS).setOnClick(ActionBuilders.LoadAction.Builder().build()).build(),
            description = getString(R.string.counter_state, count, values.goal),
        )
    }

    private companion object {
        const val PLUS = "plus"
    }
}

/** The looks by name. The phone builds the chosen one into the watch face, so it has to be in reach. */
class LooksTile : MixerTile() {
    override suspend fun layout(tapped: String): LayoutElement {
        val looks = FieldValues(this).looks.take(6)
        if (looks.isEmpty()) return screen(text(getString(R.string.none_installed), 15f, SOFT, lines = 3), tap = open())
        fun button(look: Pair<String, String>): LayoutElement = Box.Builder().setWidth(dp(80f)).setHeight(dp(48f)).setModifiers(
            Modifiers.Builder().setClickable(open(look.first)).setBackground(Background.Builder().setColor(argb(BUTTON)).setCorner(Corner.Builder().setRadius(dp(24f)).build()).build()).build(),
        ).addContent(text(look.second, 13f)).build()
        val rows = looks.chunked(2).map { pair ->
            Row.Builder().addContent(button(pair[0])).apply { if (pair.size > 1) addContent(space(6f)).addContent(button(pair[1])) }.build()
        }
        val column = Column.Builder()
        rows.forEachIndexed { index, row ->
            if (index > 0) column.addContent(space(6f))
            column.addContent(row)
        }
        return screen(column.build())
    }
}
