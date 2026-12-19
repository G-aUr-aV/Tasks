package dev.gaurav.tasks

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoreTest {
    @Test
    fun aNewConnectionSeesOnlyCommittedRowsAndRestoresAllHistory() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = context.store
        val project = Project(name = "Comics")
        val first = Task(title = "Sketch", project = project.id)
        val second = Task(title = "Shading", project = project.id, created = first.created + 1)
        val initial = Book(projects = listOf(project), tasks = listOf(second, first))
        store.change { initial }
        try {
            repeat(33) { round ->
                store.change { b ->
                    val current = b.task(first.id)!!
                    b.put(current.copy(notes = "Draft $round"))
                }
            }
            val changed =
                store.change { b ->
                    b.copy(prefs = b.prefs.copy(theme = DisplayMode.DARK, world = "reef"))
                }
            val reopened = Store(context).load()
            assertEquals(changed.tasks.toSet(), reopened.tasks.toSet())
            assertEquals(changed.versions, reopened.versions)
            assertEquals(30, reopened.versions.size)
            assertEquals(changed.prefs, reopened.prefs)
            assertTrue(
                runCatching { store.change(initial) { Book() } }.exceptionOrNull() is StaleData
            )
            assertTrue(runCatching { store.change { it.copy(projects = emptyList()) } }.isFailure)
            assertEquals(reopened, Store(context).load())
            store.change(changed, safety = true) { initial }
            assertEquals(initial, Store(context).load())
            assertEquals(changed, store.readCopy(store.copies().first()))
            store.change { Book() }
            assertEquals(Book(), Store(context).load())
        } finally {
            store.change { Book() }
        }
        Unit
    }
}
