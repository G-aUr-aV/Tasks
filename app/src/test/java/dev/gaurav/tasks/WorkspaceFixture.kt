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
import org.robolectric.annotation.*

abstract class WorkspaceFixture {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    protected val session
        get() = ui.activity.session

    @After
    fun isolate() {
        ready()
        runBlocking { session.store.change { Book() } }
    }

    protected val time = ZonedDateTime.of(2026, 12, 14, 19, 30, 0, 0, ZoneId.of("Asia/Kolkata"))

    protected fun ready() {
        ui.waitUntil(60_000) { session.store.book.value != null && !session.busy }
        ui.waitForIdle()
    }

    protected fun awaitSearch() {
        ui.waitForIdle()
        ui.waitUntil(10_000) { ui.onAllNodesWithTag("searching").fetchSemanticsNodes().isEmpty() }
        ui.waitForIdle()
    }

    protected fun click(s: String) {
        ui.onNodeWithText(s).performClick()
        ready()
    }

    protected fun capture(name: String): File {
        ui.waitForIdle()
        ui.waitUntil(10_000) {
            ui.onAllNodesWithTag("loading-scene", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isEmpty()
        }
        return ui.runOnIdle {
            val v = WindowInspector.getGlobalWindowViews().last { it.isShown }
            val bitmap = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bitmap))
            val file = File("build/reports/daylight/$name.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            file
        }
    }

    protected fun fixture() {
        ready()
        val projects =
            listOf("Home", "Website relaunch", "Health", "Reading", "Studio", "Travel")
                .mapIndexed { i, n -> Project(name = n, color = i) }
        val titles =
            listOf(
                "Pay electricity bill",
                "Draft the hero copy for the landing page",
                "Review pull request for the pricing table",
                "Book dentist appointment",
                "Water the plants",
                "Finish chapter 4 of Designing Data-Intensive Applications",
                "Send colour proofs to the printer",
                "Return library books",
                "Send the print invoice",
                "Buy plant food",
            )
        val now = time.toInstant().toEpochMilli()
        val rows =
            titles.mapIndexed { i, n ->
                Task(
                    title = n,
                    plan = "2026-12-14",
                    project = projects[listOf(0, 1, 1, 2, 0, 3, 4, 3, 4, 0)[i]].id,
                    deadline =
                        when (i) {
                            0 -> "2026-12-14"
                            1 -> "2026-12-16"
                            else -> ""
                        },
                    created = now - i,
                    done = if (i >= 7) now else 0,
                    reminder = if (i == 4) now + 1800000 else 0,
                    labels = if (i == 1) listOf("Launch") else emptyList(),
                    notes =
                        if (i == 1)
                            "Keep the headline short enough to fit on two lines on a phone.\n\n- [x] Collect three reference sites\n- [ ] Write two headline options\n- [ ] Pick one with Sam"
                        else "",
                )
            }
        ui.runOnIdle { session.fixedTime = time }
        runBlocking {
            session.store.change {
                Book(tasks = rows, projects = projects, prefs = Preferences(zone = time.zone.id))
            }
        }
        ready()
    }
}
