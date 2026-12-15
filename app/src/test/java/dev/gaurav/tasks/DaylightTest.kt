package dev.gaurav.tasks

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import java.io.File
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-notnight-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DaylightTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val session get()=ui.activity.session
    @After fun isolate(){ ready();runBlocking { session.store.change { Book() } } }
    private val time = ZonedDateTime.of(2026,12,14,19,30,0,0,ZoneId.of("Asia/Kolkata"))
    private fun ready() { ui.waitUntil(60_000) { session.store.book.value!=null && !session.busy };ui.waitForIdle() }
    private fun click(s:String) { ui.onNodeWithText(s).performClick(); ready() }
    private fun capture(name:String) {
        ui.waitForIdle()
        ui.runOnIdle {
            val v=WindowInspector.getGlobalWindowViews().last { it.isShown }
            val bitmap=Bitmap.createBitmap(v.width,v.height,Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bitmap))
            val file=File("build/reports/daylight/$name.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
            bitmap.recycle()
        }
    }
    @Test fun captureCompleteUndo() {
        ready()
        runBlocking { session.store.change { Book(prefs=Preferences(zone=time.zone.id)) } }
        ui.runOnIdle { session.fixedTime=time.withHour(9).withMinute(0) }
        ui.onNodeWithText("Your day is open").assertIsDisplayed()
        capture("empty")
        val title="Pick up the framed print"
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
        Assert.assertEquals(listOf(title),session.book.open.map { it.title })
        Assert.assertSame(ui.activity.store,session.store)
        val saved=runBlocking { Store(ui.activity.applicationContext).load() }
        Assert.assertEquals(session.book,saved)
    }
    private fun fixture() {
        ready()
        val projects=listOf("Home","Website relaunch","Health","Reading","Studio","Travel").mapIndexed { i,n -> Project(name=n,color=i) }
        val titles=listOf("Pay electricity bill","Draft the hero copy for the landing page",
            "Review pull request for the pricing table","Book dentist appointment","Water the plants",
            "Finish chapter 4 of Designing Data-Intensive Applications","Send colour proofs to the printer",
            "Return library books","Send the print invoice","Buy plant food")
        val now=time.toInstant().toEpochMilli()
        val rows=titles.mapIndexed { i,n -> Task(title=n,plan="2026-12-14",project=projects[listOf(0,1,1,2,0,3,4,3,4,0)[i]].id,
            deadline=when(i){0->"2026-12-14";1->"2026-12-16";else->""},
            created=now-i,done=if(i>=7)now else 0, reminder=if(i==4)now+1800000 else 0,
            labels=if(i==1)listOf("Launch")else emptyList(),
            notes=if(i==1)"Keep the headline short enough to fit on two lines on a phone.\n\n- [x] Collect three reference sites\n- [ ] Write two headline options\n- [ ] Pick one with Sam" else "") }
        ui.runOnIdle {session.fixedTime=time}
        runBlocking { session.store.change { Book(tasks=rows,projects=projects,prefs=Preferences(zone=time.zone.id)) } }
        ready()
    }
    @Test fun editChecklistAndReturn() {
        fixture()
        val title="Draft the hero copy for the landing page"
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
    @Test fun todayDesign() {
        fixture()
        ui.onNodeWithText("Pay electricity bill").assertIsDisplayed()
        capture("today")
        runBlocking { session.store.change { it.copy(prefs=it.prefs.copy(theme="Dark")) } }
        ready()
        capture("night")
    }
    @Test fun moveTwoCheckDeadlineUndo() {
        fixture()
        val a=Task(title="Call the landlord about the tap",plan="2026-12-15",deadline="2026-12-16",project=session.book.projects[0].id)
        val b=Task(title="Order a standing desk mat",plan=a.plan,project=session.book.projects[4].id)
        runBlocking {session.store.change { it.put(b).put(a) }}
        click("Upcoming")
        capture("upcoming")
        click("Select tasks")
        click(a.title); click(b.title)
        click("Move 2 tasks")
        ui.onNodeWithContentDescription("17 December 2026").performClick()
        ui.onNodeWithText("This plan misses a deadline").performScrollTo().assertIsDisplayed()
        capture("deadline")
        ui.onNodeWithText("Move anyway").performScrollTo().performClick()
        ready()
        Assert.assertEquals(a.deadline,session.book.task(a.id)?.deadline)
        Assert.assertEquals("2026-12-17",session.book.task(b.id)?.plan)
        click("Undo")
        Assert.assertEquals(a.plan,session.book.task(a.id)?.plan)
    }
    @Test fun calendarIsSeparateAndOptIn() {
        fixture()
        click("More");click("Settings");click("Google Calendar")
        ui.onNodeWithText("Connect Google Tasks").assertIsDisplayed()
        ui.onNodeWithText("7 tasks ready to share").assertIsDisplayed()
        capture("calendar")
        Assert.assertFalse(CalendarSettings(ui.activity).enabled)
        Assert.assertFalse(session.recovery.config.configured)
        ui.onNodeWithContentDescription("Back").performClick()
        click("Google Drive backup")
        Assert.assertEquals("Google Drive backup",session.page)
    }
    @Test fun calendarChangeQueuesAndDisconnectCancelsWithoutRemovingTasks() {
        fixture()
        val settings=CalendarSettings(ui.activity)
        val jobs=ui.activity.getSystemService(android.app.job.JobScheduler::class.java)
        val existing=session.book
        val example="planner@example.com"
        try {
            settings.prefs.edit().putString("owner",example).putLong("last",time.toInstant().toEpochMilli()).commit()
            runBlocking { session.store.change { it.put(Task(title="Test item",plan="2026-12-16")) } }
            ready()
            Assert.assertTrue(jobs.allPendingJobs.any {it.service.className==CalendarJob::class.java.name && it.isPersisted})
            click("More");click("Settings");click("Google Calendar")
            ui.onNodeWithText("Sync now").assertIsDisplayed()
            ui.onNodeWithText(example).assertIsDisplayed()
            capture("connected")
            ui.onNodeWithText("Disconnect Google Tasks").performScrollTo().performClick()
            click("Disconnect")
            ui.waitUntil(15_000) { !settings.enabled }
            ready()
            ui.onNodeWithText("Connect Google Tasks").assertIsDisplayed()
            Assert.assertFalse(jobs.allPendingJobs.any {it.service.className==CalendarJob::class.java.name})
            Assert.assertEquals(existing.open.size+1,session.book.open.size)
        } finally { runBlocking { settings.disconnect() } }
    }
    @Test fun backupRestoreSafetyCopyAndUndo() {
        fixture()
        val prior=session.book
        val other=Book(tasks=listOf(Task(title="Older item")))
        click("More");click("Settings");click("Google Drive backup")
        capture("drive")
        ui.runOnIdle {
            session.recovery.preview=other
            session.recovery.source="Test file"
            session.go("Review restore")
        }
        capture("restore")
        click("Replace and restore")
        Assert.assertEquals(other, session.book)
        val copy=session.store.copies().first()
        Assert.assertEquals(prior,session.store.readCopy(copy))
        click("Undo restore")
        Assert.assertEquals(prior,session.book)
        Assert.assertEquals(7,runBlocking {Store(ui.activity.applicationContext).load()}.open.size)
    }
    @Test fun searchNotesAndCancelEdit() {
        fixture()
        click("Search")
        ui.onNodeWithContentDescription("Search tasks").performTextInput("headline")
        ui.onNodeWithText("1 matching note").assertIsDisplayed()
        click("Draft the hero copy for the landing page")
        ui.onNodeWithContentDescription("Edit notes").performClick()
        ui.onNodeWithContentDescription("Notes and checklist").performTextReplacement("uncommitted")
        ui.onNodeWithContentDescription("Close").performClick()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("1 matching note").assertIsDisplayed()
        Assert.assertTrue(session.book.tasks[1].notes.startsWith("Keep the headline"))
    }
    @Test @Config(qualifiers="en-rUS-w320dp-h640dp-notnight-mdpi")
    fun compactLargeText() {
        fixture()
        runBlocking {session.store.change {it.copy(prefs=it.prefs.copy(scale=1.45f,reduced=true))}}
        ready()
        ui.onNodeWithText("3 of 10 done").assertIsDisplayed()
        ui.onNodeWithContentDescription("Complete Pay electricity bill").assertIsDisplayed()
        capture("compact")
    }
    @Test fun consecutiveCaptureKeepsBothAndRestoresDraft(){
        ready()
        val title=ui.onNodeWithContentDescription("Task title")
        title.performTextInput("First item");click("Add")
        title.performTextInput("Second item");click("Add")
        ui.onNodeWithText("First item").assertIsDisplayed()
        ui.onNodeWithText("Second item").assertIsDisplayed()
        title.performTextInput("Third draft")
        click("More");click("Today")
        ui.onNodeWithText("Third draft").assertIsDisplayed()
        Assert.assertEquals(2,runBlocking{Store(ui.activity.applicationContext).load()}.open.size)
    }
    @Test fun newProjectCaptureTrashAndRestore() {
        ready()
        click("More");click("New project")
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("Courtyard")
        click("Create project")
        ui.onNodeWithContentDescription("Task title").performTextInput("Plant herbs")
        click("Add")
        val t=session.book.open.single()
        Assert.assertEquals("Courtyard",session.book.project(t.project)?.name)
        Assert.assertEquals("",t.plan)
        ui.onNodeWithContentDescription("Actions for Plant herbs").performClick()
        click("Move to Trash")
        ui.onNodeWithContentDescription("Back").performClick()
        click("Trash");click("Restore")
        Assert.assertEquals(t.id,session.book.open.single().id)
    }
    @Test fun restoreOlderTaskVersion(){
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
