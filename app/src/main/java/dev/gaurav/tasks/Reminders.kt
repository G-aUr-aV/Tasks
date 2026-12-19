package dev.gaurav.tasks

import android.app.*
import android.content.*
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.*

private fun android.content.res.Configuration.isNight() =
    uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES

private const val CHANNEL = "task-alerts"

fun notificationsAllowed(ctx: Context): Boolean {
    val manager = ctx.getSystemService(NotificationManager::class.java)
    return manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
}

private fun channel(ctx: Context) {
    ctx.getSystemService(NotificationManager::class.java)
        .createNotificationChannel(
            NotificationChannel(CHANNEL, "Task reminders", NotificationManager.IMPORTANCE_HIGH)
        )
}

fun openNotificationSettings(ctx: Context) {
    channel(ctx)
    val intent =
        if (NotificationManagerCompat.from(ctx).areNotificationsEnabled())
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL)
        else Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    ctx.startActivity(intent.putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
}

private const val MASK = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

private fun pending(ctx: Context, action: String, t: Task): PendingIntent {
    val intent =
        Intent(ctx, AlertReceiver::class.java)
            .setAction(action)
            .setData(
                Uri.Builder().scheme("daylight").authority("reminder").appendPath(t.id).build()
            )
            .putExtra("time", t.reminder)
    return PendingIntent.getBroadcast(ctx, 0, intent, MASK)
}

object Alerts {
    fun update(ctx: Context, before: Book?, after: Book) {
        val alarms = ctx.getSystemService(AlarmManager::class.java)
        val manager = ctx.getSystemService(NotificationManager::class.java)
        val old = before?.tasks?.associateBy { it.id }.orEmpty()
        val new = after.tasks.associateBy { it.id }
        val enabled = after.prefs.notifications
        val changed = before?.prefs?.notifications != enabled
        old.values
            .filter { it.reminder > 0 }
            .forEach { t ->
                val next = new[t.id]
                if (changed || next?.open != true || next.reminder != t.reminder) {
                    alarms.cancel(pending(ctx, "alert", t))
                    manager.cancel(t.id, 1)
                }
            }
        if (enabled)
            new.values
                .filter { it.open && it.reminder > System.currentTimeMillis() }
                .forEach { t ->
                    val previous = old[t.id]
                    if (changed || previous?.open != true || previous.reminder != t.reminder)
                        alarms.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            t.reminder,
                            pending(ctx, "alert", t),
                        )
                }
    }

    fun show(ctx: Context, t: Task, b: Book) {
        channel(ctx)
        if (!notificationsAllowed(ctx) || !b.prefs.notifications) return
        val open =
            PendingIntent.getActivity(
                ctx,
                0,
                Intent(ctx, MainActivity::class.java)
                    .setData(
                        Uri.Builder().scheme("daylight").authority("task").appendPath(t.id).build()
                    )
                    .putExtra("task", t.id),
                MASK,
            )
        val text =
            listOfNotNull(b.project(t.project)?.name, t.reminder.stamp(b.prefs.zoneId()))
                .joinToString("  ·  ")
        val notification =
            NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_circle_check)
                .setColor(b.prefs.palette(ctx.resources.configuration.isNight()).primary.toArgb())
                .setContentTitle(t.title)
                .setContentText(text)
                .setAutoCancel(true)
                .setContentIntent(open)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .addAction(0, "Done", pending(ctx, "done", t))
                .addAction(0, "Snooze ${b.prefs.snooze} min", pending(ctx, "snooze", t))
                .addAction(0, "Dismiss", pending(ctx, "dismiss", t))
                .build()
        try {
            ctx.getSystemService(NotificationManager::class.java).notify(t.id, 1, notification)
        } catch (_: SecurityException) {
            /* Notification permission was revoked while posting. */
        }
    }
}

class AlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val rebuild =
            action == Intent.ACTION_BOOT_COMPLETED ||
                action == Intent.ACTION_MY_PACKAGE_REPLACED ||
                action == Intent.ACTION_TIME_CHANGED
        if (!rebuild) {
            if (action != "alert" && action != "done" && action != "snooze" && action != "dismiss")
                return
            val uri = intent.data ?: return
            if (
                uri.scheme != "daylight" ||
                    uri.authority != "reminder" ||
                    uri.pathSegments.size != 1
            )
                return
        }
        val pending = goAsync()
        val ctx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = ctx.store
                val b = store.load()
                if (rebuild) {
                    Alerts.update(ctx, null, b)
                } else {
                    val id = intent.data?.lastPathSegment ?: return@launch
                    val expected = intent.getLongExtra("time", 0)
                    val t =
                        b.task(id)?.takeIf { it.open && it.reminder == expected && expected > 0 }
                            ?: return@launch
                    if (action == "alert") Alerts.show(ctx, t, b)
                    else {
                        if (action != "dismiss")
                            store.change { current ->
                                val fresh = current.task(id)
                                when {
                                    fresh == null || !fresh.open || fresh.reminder != expected ->
                                        current
                                    action == "done" -> current.toggle(fresh)
                                    action == "snooze" ->
                                        current.put(
                                            fresh.copy(
                                                reminder =
                                                    System.currentTimeMillis() +
                                                        60_000L * current.prefs.snooze
                                            ),
                                            "Snoozed",
                                        )
                                    else -> current
                                }
                            }
                        ctx.getSystemService(NotificationManager::class.java).cancel(id, 1)
                    }
                }
            } catch (_: Exception) {
                android.util.Log.w("Tasks", "Could not process reminder")
            } finally {
                pending.finish()
            }
        }
    }
}
