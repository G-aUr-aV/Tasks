package dev.gaurav.tasks

import android.appwidget.AppWidgetManager
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.isEmpty
import dev.gaurav.tasks.R.drawable as I
import java.time.LocalDate

@Composable
internal fun HomeScreenPreview(scene: Boolean, day: LocalDate, agenda: Agenda) {
    val context = LocalContext.current
    val palette = c
    var showPreview by remember { mutableStateOf(false) }
    var instructions by remember { mutableStateOf(false) }
    Section("Home screen")
    Panel {
        MenuRow(
            "Today widget",
            I.ic_monitor_smartphone,
            "See your progress and add tasks from the launcher.",
        ) {
            instructions = false
            showPreview = true
        }
    }
    if (!showPreview) return
    val preview =
        remember(palette, scene, day, agenda.done.size, agenda.total) {
            TodayWidget.views(
                context,
                palette,
                scene,
                day,
                agenda.done.size,
                agenda.total,
                interactive = false,
            )
        }
    AlertDialog(
        onDismissRequest = { showPreview = false },
        title = { Txt("Today widget", 22, 700) },
        text = {
            androidx.compose.foundation.layout.Column(
                Modifier.verticalScroll(rememberScrollState())
            ) {
                AndroidView(
                    modifier =
                        Modifier.fillMaxWidth().height(144.dp).clip(RoundedCornerShape(24.dp)),
                    factory = { FrameLayout(it) },
                    update = { host ->
                        if (host.isEmpty()) host.addView(preview.apply(context, host))
                        else preview.reapply(context, host.getChildAt(0))
                    },
                )
                Gap(12)
                Txt(
                    if (instructions)
                        "Touch and hold an empty spot on your home screen. Choose Widgets, then look for Tasks and drag Today into place."
                    else
                        "Tap the date to open Today or the plus to add a task. Your titles and notes stay in the app.",
                    16,
                    400,
                )
            }
        },
        confirmButton = {
            if (instructions) {
                Link("Got it") { showPreview = false }
            } else
                Link("Add widget") {
                    val requested =
                        runCatching {
                                val manager = AppWidgetManager.getInstance(context)
                                manager != null &&
                                    manager.isRequestPinAppWidgetSupported &&
                                    manager.requestPinAppWidget(
                                        TodayWidget.provider(context),
                                        null,
                                        null,
                                    )
                            }
                            .getOrDefault(false)
                    if (requested) showPreview = false else instructions = true
                }
        },
        dismissButton = { if (!instructions) Link("Close") { showPreview = false } },
    )
}
