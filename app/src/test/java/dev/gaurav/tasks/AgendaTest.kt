package dev.gaurav.tasks

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class AgendaTest {
    val day: LocalDate = LocalDate.parse("2026-12-14")
    private val tomorrow = day.plusDays(1)

    @Test
    fun openTodayAndWeekUseTheSameRules() {
        val dueToday =
            Task(
                title = "Book",
                priority = 1,
                plan = tomorrow.toString(),
                deadline = day.toString(),
            )
        val late = Task(title = "Buy", plan = "2026-12-09")
        val both =
            Task(title = "Confirm", priority = 2, plan = day.toString(), deadline = day.toString())
        val dueOnly = Task(title = "Return", deadline = tomorrow.toString())
        val finished =
            Task(title = "Cook", done = Instant.parse("2026-12-13T19:00:00Z").toEpochMilli())
        val trash = late.copy(id = uid(), trash = 3)
        val book =
            Book(
                tasks = listOf(dueToday, late, both, dueOnly, finished, trash),
                prefs = Preferences(zone = "Asia/Kolkata"),
            )
        val days = book.agendas(day, 7, day)
        assertEquals(7, days.size)
        assertEquals(Agenda(listOf(both, dueToday, late), listOf(finished)), days[day])
        assertEquals(days[day], book.agenda(day, day))
        assertEquals(listOf(dueToday, dueOnly), days[tomorrow]!!.open)
        assertEquals(listOf(dueToday, dueOnly), book.upcoming(day)[tomorrow])
        assertEquals(0, book.copy(prefs = Preferences(zone = "UTC")).agenda(day, day).done.size)
        assertEquals(day, day.weekStart(false))
        assertEquals(day.minusDays(1), day.weekStart(true))
    }

    @Test
    fun searchIsScopedDeduplicatedAndIgnoresTrash() {
        val project = Project(name = "Festival")
        val first = Task(title = "Festival list", project = project.id, notes = "Festival colours")
        val second = Task(title = "Finish", labels = listOf("festival"), done = 1)
        val third = Task(title = "Venue", notes = "Festival venue option")
        val trash = third.copy(id = uid(), trash = 12)
        val b = Book(tasks = listOf(first, second, third, trash), projects = listOf(project))
        val matches = b.search("  festival ", SearchScope.ALL)
        assertEquals(setOf(first, second), matches.titles.toSet())
        assertEquals(listOf(third), matches.notes)
        assertEquals(listOf(project), matches.projects)
        assertEquals(listOf(first), b.search("festival", SearchScope.OPEN).titles)
        assertEquals(listOf(second), b.search("", SearchScope.DONE).titles)
        assertEquals(setOf(first, third), b.search("festival", SearchScope.NOTES).notes.toSet())
    }

    @Test
    fun emptyAndFilteredGroupsAreDeterministic() {
        val a = Task(title = "Later", plan = "2026-12-15")
        val b = Task(title = "Unscheduled")
        val c = Task(title = "Due", plan = "2026-12-11", deadline = "2026-12-13")
        val book = Book(tasks = listOf(a, b, c))
        assertEquals(listOf(b, c, a), book.groupOpen(day, TaskFilter.ALL).values.flatten())
        assertEquals(listOf(c), book.groupOpen(day, TaskFilter.OVERDUE).values.flatten())
        assertTrue(book.groupOpen(day, TaskFilter.ALERTS).isEmpty())
    }

    @Test
    fun searchCountsOpenTasksOnceAndCanStopObsoleteWork() {
        val project = Project(name = "Read")
        val tasks =
            List(500) { Task(title = "Notes $it", project = project.id) } +
                Task(title = "Filed", project = project.id, done = 1) +
                Task(title = "Gone", project = project.id, trash = 1)
        val b = Book(tasks = tasks, projects = listOf(project))
        assertEquals(500, b.search("Read", SearchScope.ALL).projectCounts[project.id])
        var checks = 0
        val cancelled = runCatching {
            b.search("Old query", SearchScope.NOTES) {
                if (++checks == 2) throw kotlinx.coroutines.CancellationException("new query")
            }
        }
        assertTrue(cancelled.exceptionOrNull() is kotlinx.coroutines.CancellationException)
        assertEquals(2, checks)
    }
}
