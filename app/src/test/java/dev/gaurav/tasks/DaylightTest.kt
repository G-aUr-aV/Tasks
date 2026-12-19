package dev.gaurav.tasks

import androidx.compose.ui.graphics.toArgb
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
        ui.waitUntil(10_000) {
            ui.onAllNodesWithTag("loading-scene", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
        }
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
    @Test fun finishFromTheListAndUndo() {
        fixture()
        runBlocking { session.store.change { it.copy(prefs=it.prefs.copy(theme="Dark")) } }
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
        Assert.assertEquals(Page.GOOGLE_DRIVE_BACKUP,session.page)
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
            session.go(Page.REVIEW_RESTORE)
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

    @Test fun changeScenesAndReopen() {
        fixture()
        val original = session.book
        ui.onNodeWithContentDescription("Appearance").performClick()
        click("Dark")
        capture("gallery")
        for (world in World.entries) {
            ui.onNodeWithText(world.title).performScrollTo().performClick()
            ready()
            Assert.assertEquals(world.id, session.book.prefs.world)
            ui.onNodeWithText(world.title).assertIsSelected()
        }
        click("Christmas")
        click("Pure black")
        ui.onNodeWithText("Show artwork").performScrollTo().performClick()
        ready()
        ui.onNodeWithText("Reduce motion").performScrollTo().performClick()
        ready()
        ui.onNodeWithText("View Today").performScrollTo().performClick()
        ready()
        capture("minimal")
        val expected = original.prefs.copy(theme="Pure black",world="christmas",scenery=false,reduced=true)
        Assert.assertEquals(expected,runBlocking { Store(ui.activity.application).load() }.prefs)
        Assert.assertEquals(original.copy(prefs=expected),session.book)
    }

    @Test fun preferenceTapsAreAppliedInOrder() {
        fixture()
        val original = session.book
        ui.runOnIdle {
            session.preferences { copy(theme="Dark") }
            session.preferences { copy(world="dunes") }
            session.preferences { copy(world="reef") }
            session.preferences { copy(reduced=!reduced) }
        }
        ready()
        val expected = original.prefs.copy(theme="Dark",world="reef",reduced=true)
        Assert.assertEquals(expected,runBlocking { Store(ui.activity.application).load() }.prefs)
        Assert.assertEquals(original.copy(prefs=expected),session.book)
    }
    @Test fun illustratedScenesInBothModes() {
        fixture()
        for (world in World.entries) for (mode in listOf("Light","Dark")) {
            ui.runOnIdle { session.preferences { copy(theme=mode,world=world.id) } }
            ready()
            ui.onNodeWithContentDescription("Complete Pay electricity bill").assertIsDisplayed()
            capture(world.id + "-" + mode.lowercase())
        }
    }

    @Test fun checklistsAreOptInAndDraftCanBeDiscarded() {
        ready()
        ui.onNodeWithText("Morning reset").performScrollTo().performClick()
        ready()
        ui.onNodeWithText("Drink a glass of water").assertIsDisplayed()
        capture("checklist-preview")
        click("Use checklist")
        Assert.assertTrue(session.book.tasks.isEmpty())
        ui.onNodeWithContentDescription("Task title").performTextReplacement("Start the day")
        click("Add")
        val task=session.book.tasks.single()
        Assert.assertEquals("Start the day",task.title)
        Assert.assertEquals(3,task.checks().size)
        click(task.title)
        click("Drink a glass of water")
        ui.onNodeWithText("1 of 3").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithContentDescription("Task title").performTextInput("My next routine")
        ui.onNodeWithContentDescription("Add details").performClick()
        click("Checklists")
        ui.onNode(hasText("Start the day") and hasText("3 steps")).performScrollTo().performClick()
        click("Use checklist")
        Assert.assertEquals("My next routine",session.draftFor("Today")!!.task().title)
        Assert.assertTrue(session.draftFor("Today")!!.fields.checks().all { it.groupValues[1]==" " })
        ui.onNodeWithContentDescription("Add details").performClick()
        ui.onNodeWithText("Discard draft").performScrollTo().performClick()
        click("Discard draft")
        ui.onNodeWithText("My next routine").assertDoesNotExist()
        Assert.assertEquals(1,session.book.tasks.size)
    }

    @Test fun launcherActionsKeepDraftAndDoNotWriteTasks() {
        fixture()
        val before = session.book
        ui.onNodeWithContentDescription("Task title").performTextInput("Test a shortcut")
        click("More")
        ui.runOnIdle { session.open("dev.gaurav.tasks.CAPTURE",null) }
        ui.onNodeWithContentDescription("Task title").assertIsFocused()
        ui.onNodeWithText("Test a shortcut").assertIsDisplayed()
        ui.runOnIdle { session.open("dev.gaurav.tasks.PLAN",null) }
        ui.onNodeWithText("Planner").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Test a shortcut").assertIsDisplayed()
        Assert.assertEquals(before,session.book)
    }

    @Test fun renderLauncherMark() {
        ready()
        ui.runOnIdle {
            val icon = requireNotNull(ui.activity.getDrawable(R.mipmap.ic_launcher))
            val image = Bitmap.createBitmap(192,192,Bitmap.Config.ARGB_8888)
            icon.setBounds(0,0,192,192)
            icon.draw(Canvas(image))
            val file=File("build/reports/daylight/launcher.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
            image.recycle()
        }
    }

    @Test fun planDateAndPerDayDraftSurviveDetailsAndBack() {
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
        Assert.assertEquals("2026-12-15",session.book.tasks.first { it.title=="Pick up mail" }.plan)
        click("Today")
        ui.onNodeWithText("Pay electricity bill").assertIsDisplayed()
    }

    @Test fun focusCanSkipMakeProgressAndUndo() {
        fixture()
        ui.runOnIdle { session.preferences { copy(theme="Dark",world="christmas") } }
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

    @Test fun projectFromAPropertySheetRetainsTitleAndUsesChosenIcon() {
        ready()
        val name="Holiday"
        val title="Reserve a train"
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
        val book=runBlocking { Store(ui.activity.application).load() }
        val p=book.project(book.tasks.single().project)!!
        Assert.assertEquals(name,p.name)
        Assert.assertEquals(ProjectSymbol.SNOW,ProjectSymbol.forProject(p))
        Assert.assertEquals(1,p.color)
        click("More")
        click(name)
        capture("project")
    }

    @Test fun searchFiltersSurviveReturningFromANote() {
        fixture()
        click("Search")
        click("Notes")
        ui.onNodeWithContentDescription("Search tasks").performTextInput("headline")
        capture("search")
        click("Draft the hero copy for the landing page")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Notes").assertIsSelected()
        ui.onNodeWithText("1 matching note").assertIsDisplayed()
        click("Done")
        ui.onNodeWithText("No matches").assertIsDisplayed()
    }

    @Test fun reminderPresetsAndAddStepAreSaved() {
        fixture()
        ui.runOnIdle { session.preferences { copy(theme="Dark",world="reef",notifications=false) } }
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
        val item=runBlocking { Store(ui.activity.application).load() }.tasks.first { it.title=="Pay electricity bill" }
        Assert.assertEquals(time.plusMinutes(15).toInstant().toEpochMilli(),item.reminder)
        Assert.assertEquals("- [ ] Find last month’s statement",item.notes)
        Assert.assertFalse(session.book.prefs.notifications)
    }

    @Test fun dateSuggestionCanBeIgnoredAppliedOrUndone() {
        fixture()
        val field=ui.onNodeWithContentDescription("Task title")
        val title="Send the files tomorrow"
        field.performTextInput(title)
        capture("suggestion")
        click("Plan for Tue 15 Dec")
        ui.onNodeWithText("Send the files").assertIsDisplayed()
        click("Undo suggestion")
        ui.onNodeWithText(title).assertIsDisplayed()
        click("Add")
        val literal=session.book.tasks.first { it.title==title }
        Assert.assertEquals(session.day.toString(),literal.plan)
        field.performTextInput("Test on Friday")
        click("Plan for Fri 18 Dec")
        click("Add")
        val planned=session.book.tasks.first { it.title=="Test" }
        Assert.assertEquals("2026-12-18",planned.plan)
        field.performTextInput("Find a sketchbook #Studio")
        click("Use #Studio")
        click("Add")
        val task=session.book.tasks.single { it.title=="Find a sketchbook" }
        Assert.assertEquals("Studio",session.book.project(task.project)?.name)
    }
    @Test fun fastCheckboxChangesMergeAndStaleEditorsDoNotOverwriteNewNotes() {
        fixture()
        val task=session.book.tasks[1]
        ui.runOnIdle {
            session.toggleStep(task,1)
            session.toggleStep(task,2)
        }
        ready()
        val changed=session.book.task(task.id)!!
        Assert.assertTrue(changed.checks().all { it.groupValues[1]=="x" })
        ui.runOnIdle { session.props(changed,Sheet.EDIT_NOTES) }
        ready()
        ui.onNodeWithContentDescription("Notes and checklist").performTextReplacement("A local draft")
        runBlocking { session.store.change { it.put(changed.copy(notes="Updated in another window")) } }
        ready()
        click("Save notes")
        Assert.assertEquals("Updated in another window",session.book.task(task.id)!!.notes)
        Assert.assertTrue(session.error.isNotBlank())
        click("Close")
        ui.onNodeWithText("A local draft").assertExists()
    }

    @Test fun dailyChangeCanBeEnabledReanchoredAndPinnedAfterMidnight() {
        fixture()
        val initial = session.book
        ui.onNodeWithContentDescription("Appearance").performClick()
        fun tap(title: String) {
            ui.onNodeWithText(title).performScrollTo().performClick()
            ready()
        }
        tap("Change scene daily")
        val tomorrow = session.book.prefs.worldOn(time.toLocalDate().plusDays(1))
        ui.onNodeWithText("Tomorrow · " + tomorrow.title).assertExists()
        ui.onNodeWithText("Skyway").assertIsSelected()
        ui.runOnIdle { session.fixedTime = time.plusDays(1) }
        ready()
        ui.onNodeWithText(tomorrow.title).assertIsSelected()
        tap("Reef")
        ui.onNodeWithText("Reef").assertIsSelected()
        Assert.assertEquals("2026-12-15",session.book.prefs.rotationStart)
        ui.runOnIdle { session.fixedTime = time.plusDays(2) }
        ready()
        val active = session.book.prefs.worldOn(time.toLocalDate().plusDays(2))
        tap("Change scene daily")
        ui.onNodeWithText(active.title).assertIsSelected()
        val expected=initial.prefs.copy(world=active.id)
        val saved=runBlocking { Store(ui.activity.application).load() }
        Assert.assertEquals(expected,saved.prefs)
        Assert.assertEquals(initial.tasks.map { it.id }.toSet(),saved.tasks.map { it.id }.toSet())
    }

    @Test @Config(qualifiers="en-rUS-w800dp-h1080dp-notnight-mdpi")
    fun tabletHasASideRailAndOneEditor() {
        fixture()
        ui.runOnIdle { session.preferences { copy(world="reef",theme="Dark") } }
        ready()
        ui.onNodeWithContentDescription("Task title").assertIsDisplayed()
        ui.onNodeWithText("Upcoming").assertIsDisplayed()
        capture("tablet")
        click("Upcoming")
        capture("tablet-upcoming")
        ui.onNodeWithContentDescription("Open planner").performClick()
        ready()
        ui.onNodeWithContentDescription("Show month").performClick()
        ready()
        capture("tablet-month")
    }

    @Test @Config(qualifiers="en-rUS-w780dp-h360dp-land-notnight-mdpi")
    fun shortScreenStillCapturesAndCompletes() {
        fixture()
        val title = ui.onNodeWithContentDescription("Task title")
        title.assertIsDisplayed().performTextInput("Pick up flowers")
        click("Add")
        Assert.assertTrue(session.book.open.any { it.title=="Pick up flowers" })
        capture("landscape")
        ui.onNodeWithContentDescription("Complete Pick up flowers").performScrollTo().performClick()
        ready()
        Assert.assertTrue(session.book.finished.any { it.title=="Pick up flowers" })
    }

    @Test @Config(qualifiers="en-rUS-w320dp-h640dp-notnight-mdpi")
    fun doubleSizeTextAndLongTitles() {
        fixture()
        val old = org.robolectric.RuntimeEnvironment.getFontScale()
        try {
            ui.runOnIdle { org.robolectric.RuntimeEnvironment.setFontScale(2f) }
            ui.activityRule.scenario.recreate()
            ready()
            capture("double")
            ui.onNodeWithContentDescription("Complete Pay electricity bill").assertIsDisplayed()
            ui.onNodeWithContentDescription("Choose plan date").performClick()
            ready()
            capture("double-month")
            ui.onNodeWithContentDescription("Close").performClick()
            ready()
            val field=ui.onNodeWithContentDescription("Task title")
            field.performTextInput("Review the family holiday booking and arrange a shuttle from the station")
            capture("double-capture")
            click("Add")
            val item=session.book.open.single { it.title.startsWith("Review the family") }
            ui.onNodeWithText(item.title).performScrollTo().performClick()
            ready()
            capture("double-detail")
            ui.onNodeWithText("Complete").assertIsDisplayed()
        } finally {
            ui.runOnIdle { org.robolectric.RuntimeEnvironment.setFontScale(old) }
        }
    }

    @Test fun completionMotionSettlesAndHonorsReducedMotion() {
        fixture()
        val frames = System.getenv("TASKS_CAPTURE_MOTION") == "1"
        for (reduced in listOf(false, true)) {
            ui.runOnIdle { session.preferences { copy(theme="Dark",reduced=reduced) } }
            ready()
            val folder=if(reduced)"reduced" else "motion"
            capture("$folder/start")
            val node=ui.onNodeWithContentDescription("Complete Pay electricity bill")
            ui.mainClock.autoAdvance=false
            try {
                node.performClick()
                ui.waitUntil(20_000) { session.book.finished.size == 4 && !session.busy }
                ui.mainClock.advanceTimeByFrame()
                ui.mainClock.advanceTimeByFrame()
                if (frames && !reduced) {
                    repeat(38) { n ->
                        capture("$folder/" + n.toString().padStart(2,'0'))
                        ui.mainClock.advanceTimeBy(32)
                    }
                } else {
                    ui.mainClock.advanceTimeBy(304)
                    capture("$folder/peak")
                }
                ui.mainClock.advanceTimeBy(1500)
                capture("$folder/end")
                ui.onNodeWithText("4 of 10 done").assertIsDisplayed()
            } finally { ui.mainClock.autoAdvance=true }
            click("Undo")
            ui.onNodeWithText("3 of 10 done").assertIsDisplayed()
        }
    }

    @Test fun homeScreenPreviewSharesPaletteAndPublishesCountsOnly() {
        fixture()
        ui.runOnIdle { session.preferences { copy(world="christmas",theme="Dark") } }
        ready()
        ui.onNodeWithContentDescription("Appearance").performClick()
        ui.onNodeWithText("Today widget").performScrollTo().performClick()
        ready()
        ui.onNodeWithText("Add widget").assertIsDisplayed()
        capture("widget")
        click("Close")
        ui.runOnIdle {
            val app=ui.activity
            val parent=android.widget.FrameLayout(app)
            for (world in World.entries) for (dark in listOf(false,true)) {
                val palette=Palette(world,dark)
                val views=TodayWidget.views(app,palette,true,time.toLocalDate(),3,10)
                val layout=views.apply(app,parent)
                val progress=layout.findViewById<android.widget.TextView>(R.id.widget_progress)
                val title=layout.findViewById<android.widget.TextView>(R.id.widget_title)
                val date=layout.findViewById<android.widget.TextView>(R.id.widget_date)
                Assert.assertEquals("Today",title.text.toString())
                Assert.assertEquals("Mon, 14 Dec",date.text.toString())
                Assert.assertEquals("3 of 10 done",progress.text.toString())
                Assert.assertEquals(palette.btn.toArgb(),progress.currentTextColor)
                Assert.assertEquals(palette.ink.toArgb(),title.currentTextColor)
                Assert.assertTrue(layout.hasOnClickListeners())
                Assert.assertTrue(layout.findViewById<android.view.View>(R.id.widget_add).hasOnClickListeners())
                val next=TodayWidget.views(app,palette,false,time.toLocalDate().plusDays(1),0,0)
                next.reapply(app,layout)
                Assert.assertEquals("Tue, 15 Dec",date.text.toString())
                Assert.assertEquals("No tasks planned",progress.text.toString())
                Assert.assertEquals(android.view.View.GONE,layout.findViewById<android.view.View>(R.id.widget_scene).visibility)
            }
        }
        ui.runOnIdle { session.open(OPEN_TODAY,null) }
        ready()
        ui.onNodeWithContentDescription("Complete Pay electricity bill").assertIsDisplayed()
    }
}
