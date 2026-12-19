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
class CaptureTest : WorkspaceFixture() {
    @Test
    fun captureCompleteUndo() {
        ready()
        runBlocking { session.store.change { Book(prefs = Preferences(zone = time.zone.id)) } }
        ui.runOnIdle { session.fixedTime = time.withHour(9).withMinute(0) }
        ui.onNodeWithText("Your day is open").assertIsDisplayed()
        capture("empty")
        val title = "Pick up the framed print"
        ui.onNodeWithContentDescription("Task title").performTextInput(title)
        click("Add")
        ui.onNodeWithText(title).assertIsDisplayed()
        ui.activityRule.scenario.recreate()
        ready()
        ui.onNodeWithContentDescription("Complete $title").performClick()
        ready()
        ui.onNodeWithText("All done for today").assertIsDisplayed()
        click("Undo")
        ui.onNodeWithText(title).assertIsDisplayed()
        Assert.assertEquals(listOf(title), session.book.open.map { it.title })
        Assert.assertSame(ui.activity.store, session.store)
        val saved = runBlocking { Store(ui.activity.applicationContext).load() }
        Assert.assertEquals(session.book, saved)
    }

    @Test
    fun consecutiveCaptureKeepsBothAndRestoresDraft() {
        ready()
        val title = ui.onNodeWithContentDescription("Task title")
        title.performTextInput("First item")
        click("Add")
        title.performTextInput("Second item")
        click("Add")
        ui.onNodeWithText("First item").assertIsDisplayed()
        ui.onNodeWithText("Second item").assertIsDisplayed()
        title.performTextInput("Third draft")
        click("More")
        click("Today")
        ui.onNodeWithText("Third draft").assertIsDisplayed()
        Assert.assertEquals(
            2,
            runBlocking { Store(ui.activity.applicationContext).load() }.open.size,
        )
    }

    @Test
    fun newProjectCaptureTrashAndRestore() {
        ready()
        click("More")
        click("New project")
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("Courtyard")
        click("Create project")
        ui.onNodeWithContentDescription("Task title").performTextInput("Plant herbs")
        click("Add")
        val t = session.book.open.single()
        Assert.assertEquals("Courtyard", session.book.project(t.project)?.name)
        Assert.assertEquals("", t.plan)
        ui.onNodeWithContentDescription("Actions for Plant herbs").performClick()
        click("Move to Trash")
        ui.onNodeWithContentDescription("Back").performClick()
        click("Trash")
        click("Restore")
        Assert.assertEquals(t.id, session.book.open.single().id)
    }

    @Test
    fun checklistsAreOptInAndDraftCanBeDiscarded() {
        ready()
        ui.onNodeWithText("Morning reset").performScrollTo().performClick()
        ready()
        ui.onNodeWithText("Drink a glass of water").assertIsDisplayed()
        capture("checklist-preview")
        click("Use checklist")
        Assert.assertTrue(session.book.tasks.isEmpty())
        ui.onNodeWithContentDescription("Task title").performTextReplacement("Start the day")
        click("Add")
        val task = session.book.tasks.single()
        Assert.assertEquals("Start the day", task.title)
        Assert.assertEquals(3, task.checks().size)
        click(task.title)
        click("Drink a glass of water")
        ui.onNodeWithText("1 of 3").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithContentDescription("Task title").performTextInput("My next routine")
        ui.onNodeWithContentDescription("Add details").performClick()
        click("Checklists")
        ui.onNode(hasText("Start the day") and hasText("3 steps")).performScrollTo().performClick()
        click("Use checklist")
        Assert.assertEquals("My next routine", session.draftFor("Today")!!.task().title)
        Assert.assertTrue(
            session.draftFor("Today")!!.fields.checks().all { it.groupValues[1] == " " }
        )
        ui.onNodeWithContentDescription("Add details").performClick()
        ui.onNodeWithText("Discard draft").performScrollTo().performClick()
        click("Discard draft")
        ui.onNodeWithText("My next routine").assertDoesNotExist()
        Assert.assertEquals(1, session.book.tasks.size)
    }

    @Test
    fun launcherActionsKeepDraftAndDoNotWriteTasks() {
        fixture()
        val before = session.book
        ui.onNodeWithContentDescription("Task title").performTextInput("Test a shortcut")
        click("More")
        ui.runOnIdle { session.open("dev.gaurav.tasks.CAPTURE", null) }
        ui.onNodeWithContentDescription("Task title").assertIsFocused()
        ui.onNodeWithText("Test a shortcut").assertIsDisplayed()
        ui.runOnIdle { session.open("dev.gaurav.tasks.PLAN", null) }
        ui.onNodeWithText("Planner").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Test a shortcut").assertIsDisplayed()
        Assert.assertEquals(before, session.book)
    }

    @Test
    fun projectFromAPropertySheetRetainsTitleAndUsesChosenIcon() {
        ready()
        val name = "Holiday"
        val title = "Reserve a train"
        ui.onNodeWithContentDescription("Task title").performTextInput(title)
        click("No project")
        click("New project")
        ui.onAllNodes(hasSetTextAction())[0].performTextInput(name)
        ui.onNodeWithContentDescription("Snowflake icon").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Green").performClick()
        capture("new-project")
        ui.onNodeWithText("Create project").performScrollTo().performClick()
        ready()
        ui.onNodeWithText(title).assertIsDisplayed()
        click("Add")
        val book = runBlocking { Store(ui.activity.application).load() }
        val p = book.project(book.tasks.single().project)!!
        Assert.assertEquals(name, p.name)
        Assert.assertEquals(ProjectSymbol.SNOW, ProjectSymbol.forProject(p))
        Assert.assertEquals(1, p.color)
        click("More")
        click(name)
        capture("project")
    }

    @Test
    fun dateSuggestionCanBeIgnoredAppliedOrUndone() {
        fixture()
        val field = ui.onNodeWithContentDescription("Task title")
        val title = "Send the files tomorrow"
        field.performTextInput(title)
        ui.onNodeWithText("Use Tue 15 Dec").assertIsDisplayed().assertHasClickAction()
        Assert.assertEquals("2026-12-14", session.draftFor("Today")!!.task().plan)
        capture("suggestion")
        click("Use Tue 15 Dec")
        ui.onNodeWithText("Send the files").assertIsDisplayed()
        ui.onNodeWithText("Tomorrow").assertIsDisplayed()
        capture("suggestion-applied")
        click("Undo suggestion")
        ui.onNodeWithText(title).assertIsDisplayed()
        click("Add")
        val literal = session.book.tasks.first { it.title == title }
        Assert.assertEquals(session.day.toString(), literal.plan)
        field.performTextInput("Test on Friday")
        click("Use Fri 18 Dec")
        click("Add")
        val planned = session.book.tasks.first { it.title == "Test" }
        Assert.assertEquals("2026-12-18", planned.plan)
        field.performTextInput("Find a sketchbook #Studio")
        click("Use #Studio")
        click("Studio")
        val option =
            SemanticsMatcher.expectValue(
                androidx.compose.ui.semantics.SemanticsProperties.Role,
                androidx.compose.ui.semantics.Role.RadioButton,
            )
        ui.onNode(hasText("Studio") and option).assertIsSelected()
        ui.onNode(hasText("No project") and option).assertIsNotSelected()
        capture("selected-project")
        ui.onNodeWithContentDescription("Close").performClick()
        click("Add")
        val task = session.book.tasks.single { it.title == "Find a sketchbook" }
        Assert.assertEquals("Studio", session.book.project(task.project)?.name)
    }
}
