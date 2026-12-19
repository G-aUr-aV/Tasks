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
class PlanningFlowTest : WorkspaceFixture() {
    @Test
    fun moveTwoCheckDeadlineUndo() {
        fixture()
        val a =
            Task(
                title = "Call the landlord about the tap",
                plan = "2026-12-15",
                deadline = "2026-12-16",
                project = session.book.projects[0].id,
            )
        val b =
            Task(
                title = "Order a standing desk mat",
                plan = a.plan,
                project = session.book.projects[4].id,
            )
        runBlocking { session.store.change { it.put(b).put(a) } }
        click("Upcoming")
        capture("upcoming")
        click("Select tasks")
        click(a.title)
        click(b.title)
        click("Move 2 tasks")
        ui.onNodeWithContentDescription("17 December 2026").performClick()
        ui.onNodeWithText("This plan misses a deadline").performScrollTo().assertIsDisplayed()
        capture("deadline")
        ui.onNodeWithText("Move anyway").performScrollTo().performClick()
        ready()
        Assert.assertEquals(a.deadline, session.book.task(a.id)?.deadline)
        Assert.assertEquals("2026-12-17", session.book.task(b.id)?.plan)
        click("Undo")
        Assert.assertEquals(a.plan, session.book.task(a.id)?.plan)
    }

    @Test
    fun planDateAndPerDayDraftSurviveDetailsAndBack() {
        fixture()
        ui.onNodeWithText("Mon, 14 Dec").performClick()
        ready()
        ui.onNodeWithText("Planner").assertIsDisplayed()
        capture("planner")
        ui.onNodeWithContentDescription("Tuesday 15 December 2026").performClick()
        ui.onNodeWithContentDescription("Task title").performTextInput("Pick up mail")
        ui.onNodeWithContentDescription("Wednesday 16 December 2026").performClick()
        ui.onNodeWithText("Pick up mail").assertDoesNotExist()
        click("Draft the hero copy for the landing page")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithContentDescription("Wednesday 16 December 2026").assertIsSelected()
        ui.onNodeWithContentDescription("Tuesday 15 December 2026").performClick()
        ui.onNodeWithText("Pick up mail").assertIsDisplayed()
        click("Add")
        Assert.assertEquals(
            "2026-12-15",
            session.book.tasks.first { it.title == "Pick up mail" }.plan,
        )
        click("Today")
        ui.onNodeWithText("Pay electricity bill").assertIsDisplayed()
    }

    @Test
    fun focusCanSkipMakeProgressAndUndo() {
        fixture()
        ui.runOnIdle { session.preferences { copy(theme = DisplayMode.DARK, world = "christmas") } }
        ready()
        click("Focus")
        click("Skip")
        ui.onNodeWithText("Draft the hero copy for the landing page").assertIsDisplayed()
        click("Write two headline options")
        ui.onNodeWithText("2 of 3").assertIsDisplayed()
        capture("focus")
        click("Complete")
        ui.onNodeWithText("Review pull request for the pricing table").assertIsDisplayed()
        click("Undo")
        ui.onNodeWithText("2 of 3").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("2/3").assertIsDisplayed()
    }

    @Test
    fun searchFiltersSurviveReturningFromANote() {
        fixture()
        click("Search")
        click("Notes")
        ui.onNodeWithContentDescription("Search tasks").performTextInput("headline")
        awaitSearch()
        capture("search")
        click("Draft the hero copy for the landing page")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Notes").assertIsSelected()
        awaitSearch()
        ui.onNodeWithText("1 matching note").assertIsDisplayed()
        click("Done")
        awaitSearch()
        ui.onNodeWithText("No matches").assertIsDisplayed()
    }

    @Test
    fun reminderPresetsAndAddStepAreSaved() {
        fixture()
        ui.runOnIdle {
            session.preferences {
                copy(theme = DisplayMode.DARK, world = "reef", notifications = false)
            }
        }
        ready()
        click("Pay electricity bill")
        ui.onNodeWithText("Add step").performScrollTo().performClick()
        ui.onNode(hasSetTextAction()).performTextInput("Find last month’s statement")
        click("Save step")
        ui.onNodeWithText("0 of 1").assertIsDisplayed()
        ui.onNodeWithContentDescription("Task actions").performClick()
        click("Set reminder")
        click("In 15 min")
        capture("time")
        ui.onNode(hasText("Set reminder") and hasClickAction()).performScrollTo().performClick()
        ready()
        val item =
            runBlocking { Store(ui.activity.application).load() }
                .tasks
                .first { it.title == "Pay electricity bill" }
        Assert.assertEquals(time.plusMinutes(15).toInstant().toEpochMilli(), item.reminder)
        Assert.assertEquals("- [ ] Find last month’s statement", item.notes)
        Assert.assertFalse(session.book.prefs.notifications)
    }

    @Test
    fun fastCheckboxChangesMergeAndStaleEditorsDoNotOverwriteNewNotes() {
        fixture()
        val task = session.book.tasks[1]
        ui.runOnIdle {
            session.toggleStep(task, 1)
            session.toggleStep(task, 2)
        }
        ready()
        val changed = session.book.task(task.id)!!
        Assert.assertTrue(changed.checks().all { it.groupValues[1] == "x" })
        ui.runOnIdle { session.props(changed, Sheet.EDIT_NOTES) }
        ready()
        ui.onNodeWithContentDescription("Notes and checklist")
            .performTextReplacement("A local draft")
        runBlocking {
            session.store.change { it.put(changed.copy(notes = "Updated in another window")) }
        }
        ready()
        click("Save notes")
        Assert.assertEquals("Updated in another window", session.book.task(task.id)!!.notes)
        Assert.assertTrue(session.error.isNotBlank())
        click("Close")
        ui.onNodeWithText("A local draft").assertExists()
    }

    @Test
    fun recurringDatesShareTheSamePreviewAndSavedOccurrence() {
        fixture()
        click("Pay electricity bill")
        ui.onNodeWithContentDescription("Add a property").performClick()
        click("Repeat")
        click("Weekly")
        ui.onNodeWithText("Completing this task creates the next one for Monday 21 December 2026.")
            .assertIsDisplayed()
        click("Save repeat")
        click("Complete")
        ui.onNodeWithText("4 of 10 done").assertIsDisplayed()
        val next = session.book.open.single { it.title == "Pay electricity bill" }
        Assert.assertEquals("2026-12-21", next.plan)
        Assert.assertEquals("2026-12-21", next.deadline)
        click("Undo")
        Assert.assertEquals("2026-12-14", session.book.open.single { it.title == next.title }.plan)
        Assert.assertNull(session.book.task(next.id))
    }

    @Test
    fun removingTheItemBehindAnEditorDoesNotCrashOrBringItBack() {
        fixture()
        click("Pay electricity bill")
        click("Pay electricity bill")
        ui.onNodeWithText("Save title").assertIsDisplayed()
        runBlocking { session.store.change { old -> old.copy(tasks = old.tasks.drop(1)) } }
        ready()
        click("Back to list")
        ui.onNodeWithText("Pay electricity bill").assertDoesNotExist()
        ui.onNodeWithContentDescription("Task title").assertIsDisplayed()
    }

    @Test
    fun returningFromLargeHistoryAndSearchKeepsTheSelectedRowInView() {
        fixture()
        val tasks =
            List(1000) { i ->
                Task(title = "Revision " + i, updated = 1_000_000L - i, notes = "Draft number " + i)
            }
        runBlocking {
            session.store.change {
                Book(
                    tasks = tasks,
                    versions = tasks.map { Version(it.copy(notes = "Original"), "Edited note") },
                )
            }
        }
        click("More")
        click("Settings")
        click("Data and recovery")
        click("Earlier versions")
        val feed = ui.onNode(hasScrollToIndexAction())
        feed.performScrollToIndex(700)
        ui.onNodeWithText("Revision 700").assertIsDisplayed()
        click("Revision 700")
        ui.onNodeWithText("Before · edited note").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick()
        ready()
        ui.onNodeWithText("Revision 700").assertIsDisplayed()
        ui.onNodeWithText("Revision 0").assertDoesNotExist()
        ui.runOnIdle { session.home(Page.SEARCH) }
        val field = ui.onNodeWithContentDescription("Search tasks")
        field.performTextInput("Draft number")
        field.performTextReplacement("Revision")
        awaitSearch()
        feed.performScrollToIndex(701)
        click("Revision 700")
        ui.onNodeWithContentDescription("Back").performClick()
        awaitSearch()
        ui.onNodeWithText("Revision 700").assertIsDisplayed()
        ui.onNodeWithText("Revision 0").assertDoesNotExist()
    }
}
