package dev.gaurav.tasks

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CaptureHintTest {
    private val day = LocalDate.parse("2026-12-14")
    private val project = Project(name = "Garden club")

    private fun hint(title: String) = captureHint(Task(title = title), listOf(project), day)

    @Test
    fun exactSuffixesOnlyAndNeverAnEmptyTitle() {
        for (text in
            listOf(
                "Tomorrow",
                "  Monday",
                "Today at home",
                "Read today’s news",
                "Pay on Fridays",
                "Plan in 100 days",
                "C#Garden club",
                "Plant #Garden",
                "Check #missing",
            )) {
            assertNull(text, hint(text))
        }
        assertEquals("2026-12-21", hint("Return books Monday")!!.after.plan)
        assertEquals("2026-12-15", hint("Call Sam tomorrow")!!.after.plan)
        assertEquals("2026-12-18", hint("Coffee NEXT Friday ")!!.after.plan)
        assertEquals("2027-01-03", hint("Call home in 20 days")!!.after.plan)
        assertEquals("2026-12-14", hint("Order today")!!.after.plan)
    }

    @Test
    fun acceptsProjectNamesWithSpacesButNoAmbiguity() {
        val task =
            Task(title = "Buy seeds #garden club", plan = day.toString(), notes = "Look for rocket")
        assertEquals(
            task.copy(title = "Buy seeds", project = project.id),
            captureHint(task, listOf(project), day)!!.after,
        )
        assertNull(captureHint(task, listOf(project.copy(archived = true)), day))
        assertNull(captureHint(task, listOf(project, project.copy(id = uid())), day))
    }
}
