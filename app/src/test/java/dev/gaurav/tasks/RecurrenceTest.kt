package dev.gaurav.tasks

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class RecurrenceTest {
    private val utc = ZoneOffset.UTC
    private val now = LocalDate.of(2027, 3, 6)

    @Test
    fun disabledMalformedAndFinalRepeatsStop() {
        val t = Task(title = "Collect tickets", plan = "9999-12-31", repeat = "Daily")
        assertNull(t.nextOccurrence(now, utc))
        assertNull(t.copy(plan = "", every = 0).nextOccurrence(now, utc))
        assertNull(t.copy(plan = "", repeat = "Never").nextOccurrence(now, utc))
        assertNull(t.copy(plan = "", deadline = t.plan).nextOccurrence(now, utc))
        val completed =
            Book(tasks = listOf(t)).toggle(t, now.atStartOfDay(utc).toInstant().toEpochMilli())
        assertEquals(t.id, completed.validate().finished.single().id)
        assertTrue(completed.open.isEmpty())
    }

    @Test
    fun oldDailyAndWeeklyTasksSkipMissedRunsWithoutChangingTheCadence() {
        val task = Task(title = "Practice", plan = "0001-01-01", repeat = "Daily", every = 3)
        for (interval in listOf("Daily", "Weekly")) {
            val next = task.copy(repeat = interval).nextOccurrence(now, utc)!!
            val step = if (interval == "Daily") 3L else 21L
            assertTrue(next.plan > now && next.plan <= now.plusDays(step))
            assertEquals(0L, (next.plan.toEpochDay() - task.plan.date().toEpochDay()) % step)
        }
        val onDay = task.copy(plan = now.toString())
        assertEquals(now.plusDays(3), onDay.nextOccurrence(now, utc)!!.plan)
        assertEquals(now.plusDays(3), onDay.nextOccurrence(now.minusWeeks(1), utc)!!.plan)
    }

    @Test
    fun monthsDeadlinesAndReminderWallTimeKeepTheirMeaning() {
        val zone = ZoneId.of("America/New_York")
        val task =
            Task(
                title = "Book club",
                plan = "2027-01-31",
                repeat = "Monthly",
                deadline = "2027-02-01",
                reminder =
                    LocalDate.of(2027, 1, 31).atTime(9, 30).atZone(zone).toInstant().toEpochMilli(),
            )
        val occurrence = task.nextOccurrence(now, zone)!!
        assertEquals("2027-03-28", occurrence.plan.toString())
        assertEquals("2027-03-29", occurrence.deadline.toString())
        assertEquals(occurrence.plan, occurrence.reminder.at(zone).toLocalDate())
        assertEquals("09:30", occurrence.reminder.clock(zone))
        val leap = Task(title = "Renew", plan = "2024-02-29", repeat = "Yearly")
        assertEquals("2028-02-28", leap.nextOccurrence(now, utc)!!.plan.toString())
    }
}
