package dev.gaurav.tasks

import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS-w412dp-h892dp-notnight-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AdaptiveLayoutTest : WorkspaceFixture() {
    @Test
    @Config(qualifiers = "en-rUS-w320dp-h640dp-notnight-mdpi")
    fun compactLargeText() {
        fixture()
        runBlocking {
            session.store.change { it.copy(prefs = it.prefs.copy(scale = 1.45f, reduced = true)) }
        }
        ready()
        ui.onNodeWithText("3 of 10 done").assertIsDisplayed()
        ui.onNodeWithContentDescription("Complete Pay electricity bill").assertIsDisplayed()
        capture("compact")
    }

    @Test
    @Config(qualifiers = "en-rUS-w800dp-h1080dp-notnight-mdpi")
    fun tabletHasASideRailAndOneEditor() {
        fixture()
        ui.runOnIdle { session.preferences { copy(world = "reef", theme = DisplayMode.DARK) } }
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

    @Test
    @Config(qualifiers = "en-rUS-w780dp-h360dp-land-notnight-mdpi")
    fun shortScreenStillCapturesAndCompletes() {
        fixture()
        val title = ui.onNodeWithContentDescription("Task title")
        title.assertIsDisplayed().performTextInput("Pick up flowers")
        click("Add")
        Assert.assertTrue(session.book.open.any { it.title == "Pick up flowers" })
        capture("landscape")
        ui.onNodeWithContentDescription("Complete Pick up flowers").performScrollTo().performClick()
        ready()
        Assert.assertTrue(session.book.finished.any { it.title == "Pick up flowers" })
    }

    @Test
    @Config(qualifiers = "en-rUS-w320dp-h640dp-notnight-mdpi")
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
            val today = ui.onNodeWithContentDescription("14 December 2026")
            val sunday = ui.onNodeWithContentDescription("20 December 2026")
            today.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            capture("double-month")
            sunday.performScrollTo().performClick()
            ready()
            sunday.assertIsSelected().assertIsDisplayed().assertWidthIsAtLeast(48.dp)
            capture("double-month-sunday")
            ui.onNodeWithContentDescription("Close").performClick()
            ready()
            val field = ui.onNodeWithContentDescription("Task title")
            field.performTextInput(
                "Review the family holiday booking and arrange a shuttle from the station"
            )
            capture("double-capture")
            click("Add")
            val item = session.book.open.single { it.title.startsWith("Review the family") }
            ui.onNodeWithText(item.title).performScrollTo().performClick()
            ready()
            capture("double-detail")
            ui.onNodeWithText("Complete").assertIsDisplayed()
        } finally {
            ui.runOnIdle { org.robolectric.RuntimeEnvironment.setFontScale(old) }
        }
    }

    @Test
    @Config(sdk = [26, 33])
    fun earliestAndroidCanOpenSaveAndRecreateTheWorkspace() {
        ready()
        ui.onNodeWithContentDescription("Task title").performTextInput("Open on Android")
        click("Add")
        ui.activityRule.scenario.recreate()
        ready()
        ui.onNodeWithContentDescription("Complete Open on Android").assertIsDisplayed()
        ui.onNodeWithContentDescription("Appearance").performClick()
        click("Dark")
        click("Christmas")
        ui.onNodeWithContentDescription("Back").performClick()
        ready()
        val reopened = runBlocking { Store(ui.activity.applicationContext).load() }
        Assert.assertEquals("Open on Android", reopened.tasks.single().title)
        Assert.assertEquals("christmas", reopened.prefs.world)
    }
}
