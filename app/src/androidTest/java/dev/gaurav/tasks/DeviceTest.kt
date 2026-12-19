package dev.gaurav.tasks

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceTest {
    private val ctx: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val title = "Daylight CI fixture"

    @Test
    fun seed() = runBlocking {
        check(
            Build.FINGERPRINT.contains("generic") ||
                Build.MODEL.contains("sdk", true) ||
                Build.HARDWARE.startsWith("ranchu")
        )
        val start = ctx.store.load()
        check(start == Book())
        val saved = ctx.store.change(start) { it.put(Task(title = title)) }
        val password = java.util.UUID.randomUUID().toString().toCharArray()
        val encrypted = Archive.seal(saved, password)
        assertEquals(saved, Archive.open(encrypted, password))
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        assertTrue(runCatching { Archive.open(encrypted, password) }.isFailure)
    }

    @Test
    fun afterReinstall() = runBlocking {
        val saved = ctx.store.load()
        val item = saved.open.single()
        assertEquals(title, item.title)
        assertFalse(DriveSettings(ctx).configured)
        assertFalse(CalendarSettings(ctx).enabled)
        val scheduled = item.copy(reminder = System.currentTimeMillis() + 15_000)
        ctx.store.change(saved) { it.put(scheduled) }
        assertTrue(notificationsAllowed(ctx))
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        android.os.ParcelFileDescriptor.AutoCloseInputStream(
                automation.executeShellCommand("input keyevent KEYCODE_SLEEP")
            )
            .use { it.readBytes() }
        val manager = ctx.getSystemService(NotificationManager::class.java)
        kotlinx.coroutines.withTimeout(180_000) {
            while (manager.activeNotifications.none { it.tag == item.id }) kotlinx.coroutines.delay(
                500
            )
        }
        assertFalse(ctx.getSystemService(PowerManager::class.java).isInteractive)
        val alert = manager.activeNotifications.single { it.tag == item.id }.notification
        assertEquals(
            title,
            alert.extras.getCharSequence(android.app.Notification.EXTRA_TITLE).toString(),
        )
        alert.actions.single { it.title.toString() == "Done" }.actionIntent.send()
        kotlinx.coroutines.withTimeout(15_000) {
            while (ctx.store.load().finished.none { it.id == item.id }) kotlinx.coroutines.delay(
                100
            )
        }
        assertEquals(item.id, ctx.store.load().finished.single().id)
    }
}
