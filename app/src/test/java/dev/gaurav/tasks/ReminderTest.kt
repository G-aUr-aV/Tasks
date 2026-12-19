package dev.gaurav.tasks

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderTest {
    private val context
        get() = RuntimeEnvironment.getApplication()

    private val alarms
        get() = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms

    private val notifications
        get() = context.getSystemService(NotificationManager::class.java)

    private val item =
        Task(title = "Pick up the print", reminder = System.currentTimeMillis() + 300_000)
    private val book = Book(tasks = listOf(item))

    @Test
    fun unexpectedBroadcastsAreRejectedBeforeOpeningTheStore() {
        val guarded =
            object : ContextWrapper(context) {
                override fun getApplicationContext(): Context =
                    error("Unexpected access to task data")
            }
        val receiver = AlertReceiver()
        receiver.onReceive(guarded, Intent())
        receiver.onReceive(guarded, Intent("unknown", Uri.parse("daylight://reminder/id")))
        receiver.onReceive(guarded, Intent("done", Uri.parse("daylight://task/id")))
        receiver.onReceive(guarded, Intent("dismiss", Uri.parse("daylight://reminder/id/extra")))
        receiver.onReceive(guarded, Intent("snooze"))
    }

    @Test
    fun reschedulingAndCompletingOneOfTwoAlarmsPreservesTheOther() {
        val other = item.copy(id = uid(), title = "Call the framer")
        val both = book.put(other)
        Alerts.update(context, null, both)
        assertEquals(2, alarms.size)
        val later = item.copy(reminder = item.reminder + 120_000)
        val revised = both.put(later)
        Alerts.update(context, both, revised)
        assertEquals(setOf(item.reminder, later.reminder), alarms.map { it.triggerAtMs }.toSet())
        assertTrue(alarms.all { it.getType() == AlarmManager.RTC_WAKEUP && it.isAllowWhileIdle })
        Alerts.update(context, revised, revised.toggle(later))
        val remaining = alarms.single()
        assertEquals(other.reminder, remaining.triggerAtMs)
        shadowOf(context.getSystemService(AlarmManager::class.java)).fireAlarm(remaining)
        val intent = shadowOf(context).broadcastIntents.last { it.action == "alert" }
        assertEquals("alert", intent.action)
        assertEquals(other.id, intent.data?.lastPathSegment)
        assertEquals(other.reminder, intent.getLongExtra("time", 0))
    }

    @Test
    fun notificationTargetsTheTaskAndIncludesItsReminderVersion() {
        val options = book.copy(prefs = Preferences(snooze = 15))
        Alerts.show(context, item, options)
        val posted = notifications.activeNotifications.single()
        assertEquals(item.id, posted.tag)
        val n = posted.notification
        assertEquals(Notification.VISIBILITY_PRIVATE, n.visibility)
        assertEquals(item.title, n.extras.getCharSequence(Notification.EXTRA_TITLE))
        assertEquals(item.id, shadowOf(n.contentIntent).savedIntent.getStringExtra("task"))
        assertEquals(listOf("Done", "Snooze 15 min", "Dismiss"), n.actions.map { it.title })
        val intents = n.actions.map { shadowOf(it.actionIntent).savedIntent }
        assertEquals(listOf("done", "snooze", "dismiss"), intents.map { it.action })
        assertTrue(
            intents.all {
                it.data?.lastPathSegment == item.id && it.getLongExtra("time", 0) == item.reminder
            }
        )
        Alerts.update(context, options, options.toggle(item))
        assertTrue(notifications.activeNotifications.isEmpty())
    }

    @Test
    fun notificationOptOutAndRestartOnlyScheduleFutureOpenTasks() {
        val mixed =
            book
                .put(item.copy(id = uid(), reminder = 1))
                .put(item.copy(id = uid(), done = 1))
                .put(item.copy(id = uid(), trash = 1))
        val off = mixed.copy(prefs = Preferences(notifications = false))
        Alerts.update(context, null, mixed)
        assertEquals(1, alarms.size)
        Alerts.update(context, mixed, off)
        Alerts.show(context, item, off)
        assertTrue(notifications.activeNotifications.isEmpty())
        assertTrue(alarms.isEmpty())
        Alerts.update(context, off, mixed)
        Alerts.update(context, null, mixed)
        assertEquals(1, alarms.size)
    }
}
