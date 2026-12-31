package io.github.jnbp.watchmixer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.drawable.Icon
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import io.github.jnbp.watchmixer.MainActivity
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.data.LibraryStore
import io.github.jnbp.watchmixer.face.Around
import io.github.jnbp.watchmixer.face.Curved
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.DigitLook
import io.github.jnbp.watchmixer.face.Display
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.InfoStyle
import io.github.jnbp.watchmixer.face.Label
import io.github.jnbp.watchmixer.face.LabelValue
import io.github.jnbp.watchmixer.face.Layer
import io.github.jnbp.watchmixer.face.RimArc
import io.github.jnbp.watchmixer.face.Scene
import io.github.jnbp.watchmixer.face.Shape
import io.github.jnbp.watchmixer.face.Slice
import io.github.jnbp.watchmixer.face.Surface
import io.github.jnbp.watchmixer.face.Turn
import io.github.jnbp.watchmixer.ui.FacePainter
import io.github.jnbp.watchmixer.ui.FaceTime
import io.github.jnbp.watchmixer.ui.phonePalette
import io.github.jnbp.watchmixer.ui.scene
import java.util.Calendar
import kotlin.concurrent.thread

/**
 * The first look as a clock on the home screen. Android moves the hands itself, so the app does not
 * run for it. What else would change with the time is left out.
 */
class LookWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        thread {
            try {
                manager.updateAppWidget(ids, views(context))
            } catch (e: Exception) {
                Log.w("WatchMixer", "Widget not drawn", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val SIZE = 720

        /** After the looks or the colours have changed. */
        fun refresh(context: Context) {
            val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, LookWidget::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(Intent(context, LookWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }

        private fun views(context: Context): RemoteViews {
            val design = (LibraryStore(context).load().looks.firstOrNull()?.design ?: Design()).let { look ->
                // The clock of Android can only stand in the middle, and values would never change here.
                val plain = look.copy(
                    showFields = false, infoStyle = InfoStyle.NONE, around = if (look.around == Around.HOURS_24) look.around else Around.NONE, digitLook = DigitLook.PLAIN,
                    font = if (look.font == FaceFont.SEGMENTS && look.display.ownsDial) FaceFont.OUTFIT else look.font,
                    surface = when (look.surface) {
                        Surface.PHOTOS -> Surface.PHOTO
                        Surface.FULL_MOON -> Surface.PLAIN
                        else -> look.surface
                    },
                )
                if (look.display in setOf(Display.SIDE, Display.QUARTET, Display.LINES, Display.DISCS, Display.REGULATOR, Display.INSTRUMENT)) plain.copy(display = Display.DIGITAL) else plain
            }
            // The fields know their values only on the watch.
            val scene = design.scene(phonePalette(context), Fields(), Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
            val painter = FacePainter(context)
            val analog = design.display == Display.ANALOG || design.display == Display.BOTH
            val views = RemoteViews(context.packageName, R.layout.widget_look)
            fun hand(vararg turns: Turn) = Icon.createWithBitmap(if (analog) picture(painter, scene.hands.filter { it.turn in turns && it.y == 0f }) else createBitmap(1, 1))
            views.setIcon(R.id.clock, "setDial", Icon.createWithBitmap(dial(painter, scene)))
            views.setIcon(R.id.clock, "setHourHand", hand(Turn.HOUR, Turn.HOUR_SMOOTH))
            views.setIcon(R.id.clock, "setMinuteHand", hand(Turn.MINUTE, Turn.MINUTE_SMOOTH))
            views.setIcon(R.id.clock, "setSecondHand", hand(Turn.SECOND, Turn.SECOND_SMOOTH))
            views.setViewVisibility(R.id.digits, if (analog) View.GONE else View.VISIBLE)
            scene.dial.flatMap { it.shapes }.filterIsInstance<Label>().firstOrNull { it.value == LabelValue.Time || it.value == LabelValue.Hours }
                ?.let { views.setTextColor(R.id.digits, it.color.toColorInt()) }
            views.setOnClickPendingIntent(R.id.widget, PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            return views
        }

        /** Whether a shape looks the same at any time. */
        private fun lasting(shape: Shape) = when (shape) {
            is Label -> shape.value is LabelValue.Fixed
            is Curved -> shape.value is LabelValue.Fixed
            // The colours of a wide ring, but no line that shows a value.
            is RimArc -> shape.end == Turn.FULL && !shape.round
            is Slice -> shape.endTurn == Turn.NONE
            else -> true
        }

        private fun dial(painter: FacePainter, scene: Scene): Bitmap {
            val layers = scene.dial.filter { it.turn == Turn.NONE && it.shown == null }.map { layer -> layer.copy(shapes = layer.shapes.filter(::lasting)) }
            return picture(painter, layers, scene.background.toColorInt())
        }

        /** Everything as it is at twelve o'clock. The clock on the home screen turns it from there. */
        private fun picture(painter: FacePainter, layers: List<Layer>, background: Int? = null): Bitmap {
            val bitmap = createBitmap(SIZE, SIZE)
            val canvas = Canvas(bitmap)
            canvas.clipPath(Path().apply { addCircle(SIZE / 2f, SIZE / 2f, SIZE / 2f, Path.Direction.CW) })
            background?.let(canvas::drawColor)
            canvas.translate(SIZE / 2f, SIZE / 2f)
            canvas.scale(SIZE / 2f / Scene.RADIUS, SIZE / 2f / Scene.RADIUS)
            layers.forEach { painter.layer(canvas, it, FaceTime(hour = 0, minute = 0, second = 0f)) }
            return bitmap
        }
    }
}
