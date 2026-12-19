package dev.gaurav.tasks

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal const val OPEN_TODAY = "dev.gaurav.tasks.TODAY"
internal const val OPEN_CAPTURE = "dev.gaurav.tasks.CAPTURE"
internal const val OPEN_WEEK = "dev.gaurav.tasks.PLAN"

/** The launcher gets counts and bundled resource IDs only, never titles, notes or task IDs. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.store.load()
                refresh(app)
            } catch (_: Exception) {
                android.util.Log.w("Tasks", "Could not update Today widget")
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun provider(context: Context) = ComponentName(context, TodayWidget::class.java)

        // Read the latest committed snapshot *after* serializing competing refresh requests.
        @Synchronized
        internal fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(provider(context))
            if (ids.isEmpty()) return
            val book = context.store.book.value ?: return
            val date = LocalDate.now(book.prefs.zoneId())
            val night =
                context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                    Configuration.UI_MODE_NIGHT_YES
            val agenda = book.agenda(date, date)
            manager.updateAppWidget(
                ids,
                views(
                    context,
                    book.prefs.palette(night, date),
                    book.prefs.scenery,
                    date,
                    agenda.done.size,
                    agenda.total,
                ),
            )
        }

        // The painting stays a resource. Only the 84 KiB progress path crosses the
        // launcher boundary as pixels, drawn by the same function as the in-app chart.
        private fun progressPath(palette: Palette, done: Int, total: Int): android.graphics.Bitmap {
            val strip = ImageBitmap(336, 64)
            CanvasDrawScope().draw(
                Density(2f),
                LayoutDirection.Ltr,
                Canvas(strip),
                Size(336f, 64f),
            ) {
                translate(left = 12f) { drawConstellation(palette, done.toFloat() / total, total) }
            }
            return strip.asAndroidBitmap()
        }

        internal fun views(
            context: Context,
            palette: Palette,
            artwork: Boolean,
            day: LocalDate,
            done: Int,
            total: Int,
            interactive: Boolean = true,
        ): RemoteViews {
            fun launch(action: String): PendingIntent {
                val intent =
                    Intent(context, MainActivity::class.java)
                        .setAction(action)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            }
            val progress = if (total == 0) "No tasks planned" else "$done of $total done"
            return RemoteViews(context.packageName, R.layout.today_widget).apply {
                setInt(R.id.widget_canvas, "setBackgroundColor", palette.base.toArgb())
                setViewVisibility(R.id.widget_scene, if (artwork) View.VISIBLE else View.GONE)
                if (artwork) setImageViewResource(R.id.widget_scene, palette.art)
                setInt(R.id.widget_shade, "setColorFilter", palette.base.toArgb())
                setInt(R.id.widget_circle, "setColorFilter", palette.primary.toArgb())
                setInt(R.id.widget_plus, "setColorFilter", palette.onPrimary.toArgb())
                setTextColor(R.id.widget_title, palette.ink.toArgb())
                setTextColor(R.id.widget_date, palette.ink.toArgb())
                setTextColor(R.id.widget_progress, palette.primary.toArgb())
                setTextViewText(R.id.widget_date, day.label("EEE, d MMM"))
                setTextViewText(R.id.widget_progress, progress)
                setViewVisibility(R.id.widget_path, if (total > 0) View.VISIBLE else View.GONE)
                if (total > 0)
                    setImageViewBitmap(R.id.widget_path, progressPath(palette, done, total))
                if (interactive) {
                    setOnClickPendingIntent(R.id.widget_body, launch(OPEN_TODAY))
                    setOnClickPendingIntent(R.id.widget_add, launch(OPEN_CAPTURE))
                }
            }
        }
    }
}
