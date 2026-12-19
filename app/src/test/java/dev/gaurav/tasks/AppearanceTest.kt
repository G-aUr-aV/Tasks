package dev.gaurav.tasks

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.*
import java.io.File
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS-w412dp-h892dp-notnight-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceTest : WorkspaceFixture() {
    @Test
    fun changeScenesAndReopen() {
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
        val expected =
            original.prefs.copy(
                theme = DisplayMode.BLACK,
                world = "christmas",
                scenery = false,
                reduced = true,
            )
        Assert.assertEquals(expected, runBlocking { Store(ui.activity.application).load() }.prefs)
        Assert.assertEquals(original.copy(prefs = expected), session.book)
    }

    @Test
    fun preferenceTapsAreAppliedInOrder() {
        fixture()
        val original = session.book
        ui.runOnIdle {
            session.preferences { copy(theme = DisplayMode.DARK) }
            session.preferences { copy(world = "dunes") }
            session.preferences { copy(world = "reef") }
            session.preferences { copy(reduced = !reduced) }
        }
        ready()
        val expected = original.prefs.copy(theme = DisplayMode.DARK, world = "reef", reduced = true)
        Assert.assertEquals(expected, runBlocking { Store(ui.activity.application).load() }.prefs)
        Assert.assertEquals(original.copy(prefs = expected), session.book)
    }

    @Test
    fun illustratedScenesInBothModes() {
        fixture()
        for (world in World.entries) for (mode in listOf(DisplayMode.LIGHT, DisplayMode.DARK)) {
            ui.runOnIdle { session.preferences { copy(theme = mode, world = world.id) } }
            ready()
            ui.onNodeWithContentDescription("Complete Pay electricity bill").assertIsDisplayed()
            capture(world.id + "-" + mode.name.lowercase())
        }
    }

    @Test
    fun renderLauncherMark() {
        ready()
        ui.runOnIdle {
            val icon = requireNotNull(ui.activity.getDrawable(R.mipmap.ic_launcher))
            val image = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
            icon.setBounds(0, 0, 192, 192)
            icon.draw(Canvas(image))
            val file = File("build/reports/daylight/launcher.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            image.recycle()
        }
    }

    @Test
    fun dailyChangeCanBeEnabledReanchoredAndPinnedAfterMidnight() {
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
        Assert.assertEquals("2026-12-15", session.book.prefs.rotationStart)
        ui.runOnIdle { session.fixedTime = time.plusDays(2) }
        ready()
        val active = session.book.prefs.worldOn(time.toLocalDate().plusDays(2))
        tap("Change scene daily")
        ui.onNodeWithText(active.title).assertIsSelected()
        val expected = initial.prefs.copy(world = active.id)
        val saved = runBlocking { Store(ui.activity.application).load() }
        Assert.assertEquals(expected, saved.prefs)
        Assert.assertEquals(initial.tasks.map { it.id }.toSet(), saved.tasks.map { it.id }.toSet())
    }

    @Test
    fun completionMotionSettlesAndHonorsReducedMotion() {
        fixture()
        val export = System.getenv("TASKS_CAPTURE_MOTION") == "1"
        val prefs = session.book.prefs
        val base = prefs.copy(theme = DisplayMode.DARK)
        val samples =
            if (export)
                World.entries.flatMap { world ->
                    listOf(DisplayMode.DARK, DisplayMode.LIGHT).map {
                        prefs.copy(world = world.id, theme = it)
                    }
                }
            else listOf(base)
        for (sample in samples + base.copy(reduced = true)) {
            ui.runOnIdle { session.preferences { sample } }
            ready()
            val folder =
                if (sample.reduced) "reduced"
                else "motion/" + sample.world + "-" + sample.theme.name.lowercase()
            capture("$folder/start")
            val node = ui.onNodeWithContentDescription("Complete Pay electricity bill")
            ui.mainClock.autoAdvance = false
            try {
                node.performClick()
                ui.waitUntil(20_000) { session.book.finished.size == 4 && !session.busy }
                ui.mainClock.advanceTimeByFrame()
                ui.mainClock.advanceTimeByFrame()
                val peak =
                    if (export && !sample.reduced) {
                        val files =
                            List(38) { n ->
                                val frame = capture("$folder/" + n.toString().padStart(2, '0'))
                                ui.mainClock.advanceTimeBy(32)
                                frame
                            }
                        files[12]
                    } else {
                        ui.mainClock.advanceTimeBy(384)
                        capture("$folder/peak")
                    }
                ui.mainClock.advanceTimeBy(1500)
                val end = capture("$folder/end")
                Assert.assertEquals(
                    "Motion setting for $folder",
                    sample.reduced,
                    peak.readBytes().contentEquals(end.readBytes()),
                )
                ui.onNodeWithText("4 of 10 done").assertIsDisplayed()
            } finally {
                ui.mainClock.autoAdvance = true
            }
            click("Undo")
            ui.onNodeWithText("3 of 10 done").assertIsDisplayed()
        }
    }

    @Test
    fun homeScreenPreviewSharesPaletteAndPublishesCountsOnly() {
        fixture()
        ui.runOnIdle { session.preferences { copy(world = "christmas", theme = DisplayMode.DARK) } }
        ready()
        ui.onNodeWithContentDescription("Appearance").performClick()
        ui.onNodeWithText("Today widget").performScrollTo().performClick()
        ready()
        ui.onNodeWithText("Add widget").assertIsDisplayed()
        capture("widget")
        click("Close")
        ui.runOnIdle {
            val app = ui.activity
            val parent = android.widget.FrameLayout(app)
            for (world in World.entries) for (dark in listOf(false, true)) {
                val palette = Palette(world, dark)
                val views = TodayWidget.views(app, palette, true, time.toLocalDate(), 3, 10)
                val layout = views.apply(app, parent)
                val progress = layout.findViewById<android.widget.TextView>(R.id.widget_progress)
                val title = layout.findViewById<android.widget.TextView>(R.id.widget_title)
                val date = layout.findViewById<android.widget.TextView>(R.id.widget_date)
                Assert.assertEquals("Today", title.text.toString())
                Assert.assertEquals("Mon, 14 Dec", date.text.toString())
                Assert.assertEquals("3 of 10 done", progress.text.toString())
                Assert.assertEquals(palette.primary.toArgb(), progress.currentTextColor)
                Assert.assertEquals(palette.ink.toArgb(), title.currentTextColor)
                val path = layout.findViewById<android.widget.ImageView>(R.id.widget_path)
                Assert.assertEquals(android.view.View.VISIBLE, path.visibility)
                Assert.assertNotNull(path.drawable)
                Assert.assertTrue(layout.hasOnClickListeners())
                Assert.assertTrue(
                    layout.findViewById<android.view.View>(R.id.widget_add).hasOnClickListeners()
                )
                val next =
                    TodayWidget.views(app, palette, false, time.toLocalDate().plusDays(1), 0, 0)
                next.reapply(app, layout)
                Assert.assertEquals("Tue, 15 Dec", date.text.toString())
                Assert.assertEquals("No tasks planned", progress.text.toString())
                Assert.assertEquals(android.view.View.GONE, path.visibility)
                Assert.assertEquals(
                    android.view.View.GONE,
                    layout.findViewById<android.view.View>(R.id.widget_scene).visibility,
                )
            }
        }
        ui.runOnIdle { session.open(OPEN_TODAY, null) }
        ready()
        ui.onNodeWithContentDescription("Complete Pay electricity bill").assertIsDisplayed()
    }

    @Test
    fun theSelectedPaletteTravelsThroughSecondaryScreensAndSheets() {
        fixture()
        ui.runOnIdle { session.preferences { copy(theme = DisplayMode.DARK, world = "festival") } }
        ready()
        click("More")
        capture("lanterns-more")
        click("Settings")
        capture("settings")
        click("Planning")
        capture("planning")
        click("Week starts on")
        capture("week-start")
        click("Sunday")
        ui.onNodeWithContentDescription("Back").performClick()
        click("Data and recovery")
        capture("recovery")
        click("Save backup file")
        ui.onNodeWithText("Choose where to save").assertIsNotEnabled()
        capture("password")
        ui.onNodeWithContentDescription("Back").performClick()
        click("Export as JSON")
        capture("export")
        ui.onNodeWithContentDescription("Back").performClick()
        click("Google Drive")
        capture("dark-drive")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithContentDescription("Back").performClick()
        click("Reminders")
        capture("reminders")
        ui.onNodeWithContentDescription("Back").performClick()
        click("Issue links")
        capture("tracker")
        Assert.assertEquals("festival", session.book.prefs.world)
        Assert.assertTrue(session.book.prefs.sunday)
    }
}
