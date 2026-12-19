package dev.gaurav.tasks

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PlannerTest {
    val day = LocalDate.parse("2026-12-14")
    val plan = day.toString()
    val now = day.atTime(19, 30).toInstant(java.time.ZoneOffset.UTC).toEpochMilli()

    @Test
    fun todayIncludesDueButNotUndated() {
        assertTrue(Task(title = "Rent", deadline = plan).today(day))
        assertFalse(Task(title = "Ideas").today(day))
        assertTrue(Task(title = "Send", plan = "2026-12-10").today(day))
    }

    @Test
    fun movePreservesDeadlinesAndHistory() {
        val t = Task(title = "Tap", plan = plan, deadline = "2026-12-16")
        val changed = Book(tasks = listOf(t)).move(setOf(t.id), "2026-12-17")
        assertEquals(t.deadline, changed.tasks.single().deadline)
        assertEquals(plan, changed.versions.single().task.plan)
    }

    @Test
    fun recurringTaskKeepsOriginalAndResetsChecklist() {
        val t =
            Task(title = "Water", plan = plan, repeat = "Weekly", every = 2, notes = "- [x] Fern")
        val changed = Book(tasks = listOf(t)).toggle(t, now)
        assertEquals(now, changed.task(t.id)!!.done)
        assertEquals("2026-12-28", changed.open.single().plan)
        assertEquals("- [ ] Fern", changed.open.single().notes)
    }
}
