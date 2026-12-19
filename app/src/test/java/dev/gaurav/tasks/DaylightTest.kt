package dev.gaurav.tasks

import androidx.compose.ui.test.*
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS-w412dp-h892dp-notnight-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DaylightTest : WorkspaceFixture() {
    @Test
    fun editChecklistAndReturn() {
        fixture()
        val title = "Draft the hero copy for the landing page"
        click(title)
        ui.onNodeWithText("1 of 3").assertIsDisplayed()
        capture("detail")
        click("Write two headline options")
        ui.onNodeWithText("2 of 3").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("2/3").assertIsDisplayed()
        click("More")
        capture("more")
    }

    @Test
    fun finishFromTheListAndUndo() {
        fixture()
        runBlocking {
            session.store.change { it.copy(prefs = it.prefs.copy(theme = DisplayMode.DARK)) }
        }
        ready()
        val before = session.book
        ui.onNodeWithText("3 of 10 done").assertIsDisplayed()
        ui.onNodeWithContentDescription("Complete Pay electricity bill").performClick()
        ready()
        ui.onNodeWithText("4 of 10 done").assertIsDisplayed()
        ui.onNodeWithText("Draft the hero copy for the landing page").assertIsDisplayed()
        capture("completed")
        Assert.assertEquals(6, runBlocking { Store(ui.activity.application).load() }.open.size)
        click("Undo")
        Assert.assertEquals(before, session.book)
        ui.onNodeWithContentDescription("Complete Pay electricity bill").assertIsDisplayed()
    }

    @Test
    fun todayDesign() {
        fixture()
        ui.onNodeWithText("Pay electricity bill").assertIsDisplayed()
        capture("today")
        runBlocking {
            session.store.change { it.copy(prefs = it.prefs.copy(theme = DisplayMode.DARK)) }
        }
        ready()
        capture("night")
    }

    @Test
    fun calendarIsSeparateAndOptIn() {
        fixture()
        click("More")
        click("Settings")
        click("Google Calendar")
        ui.onNodeWithText("Connect Google Tasks").assertIsDisplayed()
        ui.onNodeWithText("7 tasks ready to share").assertIsDisplayed()
        capture("calendar")
        Assert.assertFalse(CalendarSettings(ui.activity).enabled)
        Assert.assertFalse(session.recovery.config.configured)
        ui.onNodeWithContentDescription("Back").performClick()
        click("Google Drive backup")
        Assert.assertEquals(Page.GOOGLE_DRIVE_BACKUP, session.page)
    }

    @Test
    fun calendarChangeQueuesAndDisconnectCancelsWithoutRemovingTasks() {
        fixture()
        val settings = CalendarSettings(ui.activity)
        val jobs = ui.activity.getSystemService(android.app.job.JobScheduler::class.java)
        val existing = session.book
        val example = "planner@example.com"
        try {
            settings.prefs
                .edit()
                .putString("owner", example)
                .putLong("last", time.toInstant().toEpochMilli())
                .commit()
            runBlocking {
                session.store.change { it.put(Task(title = "Test item", plan = "2026-12-16")) }
            }
            ready()
            Assert.assertTrue(
                jobs.allPendingJobs.any {
                    it.service.className == CalendarJob::class.java.name && it.isPersisted
                }
            )
            click("More")
            click("Settings")
            click("Google Calendar")
            ui.onNodeWithText("Sync now").assertIsDisplayed()
            ui.onNodeWithText(example).assertIsDisplayed()
            capture("connected")
            ui.onNodeWithText("Disconnect Google Tasks").performScrollTo().performClick()
            click("Disconnect")
            ui.waitUntil(15_000) { !settings.enabled }
            ready()
            ui.onNodeWithText("Connect Google Tasks").assertIsDisplayed()
            Assert.assertFalse(
                jobs.allPendingJobs.any { it.service.className == CalendarJob::class.java.name }
            )
            Assert.assertEquals(existing.open.size + 1, session.book.open.size)
        } finally {
            runBlocking { settings.disconnect() }
        }
    }

    @Test
    fun backupRestoreSafetyCopyAndUndo() {
        fixture()
        val prior = session.book
        val other = Book(tasks = listOf(Task(title = "Older item")))
        click("More")
        click("Settings")
        click("Google Drive backup")
        capture("drive")
        ui.runOnIdle {
            session.recovery.preview = other
            session.recovery.source = "Test file"
            session.go(Page.REVIEW_RESTORE)
        }
        capture("restore")
        click("Replace and restore")
        Assert.assertEquals(other, session.book)
        val copy = session.store.copies().first()
        Assert.assertEquals(prior, session.store.readCopy(copy))
        click("Undo restore")
        Assert.assertEquals(prior, session.book)
        Assert.assertEquals(
            7,
            runBlocking { Store(ui.activity.applicationContext).load() }.open.size,
        )
    }

    @Test
    fun searchNotesAndCancelEdit() {
        fixture()
        click("Search")
        ui.onNodeWithContentDescription("Search tasks").performTextInput("headline")
        awaitSearch()
        ui.onNodeWithText("1 matching note").assertIsDisplayed()
        click("Draft the hero copy for the landing page")
        ui.onNodeWithContentDescription("Edit notes").performClick()
        ui.onNodeWithContentDescription("Notes and checklist").performTextReplacement("uncommitted")
        ui.onNodeWithContentDescription("Close").performClick()
        ui.onNodeWithContentDescription("Back").performClick()
        awaitSearch()
        ui.onNodeWithText("1 matching note").assertIsDisplayed()
        Assert.assertTrue(session.book.tasks[1].notes.startsWith("Keep the headline"))
    }

    @Test
    fun restoreOlderTaskVersion() {
        fixture()
        click("Pay electricity bill")
        click("Pay electricity bill")
        ui.onNode(hasSetTextAction()).performTextReplacement("Pay the bill online")
        click("Save title")
        ui.onNodeWithContentDescription("Task actions").performClick()
        click("Earlier versions")
        ui.onNodeWithText("Before · title edited").performClick()
        click("Restore this version")
        ui.onNodeWithText("Pay electricity bill").assertIsDisplayed()
    }
}
