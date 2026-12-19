package dev.gaurav.tasks

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ReminderTimeTest {
    private val zone = ZoneId.of("America/New_York")
    private val day = LocalDate.parse("2026-03-08")

    @Test
    fun invalidTimeAndDaylightSavingGapAreExplicit() {
        assertNull(reminderInstant(day, "ab", "15", zone, 0L))
        assertNull(reminderInstant(day, "10", "", zone, 0L))
        assertNull(reminderInstant(day, "24", "00", zone, 0L))
        assertNull(reminderInstant(day, "19", "60", zone, 0L))
        assertNull(reminderInstant(day, "02", "45", zone, 0L))
        assertEquals("03:45", reminderInstant(day, "3", "45", zone, 0L)!!.clock(zone))
    }

    @Test
    fun preservesEarlierOrLaterOccurrenceOfFallBackTime() {
        val dst = LocalDate.parse("2026-11-01")
        val first = dst.atTime(1, 30).atZone(zone)
        val second = first.withLaterOffsetAtOverlap()
        val early = first.toInstant().toEpochMilli()
        val late = second.toInstant().toEpochMilli()
        assertNotEquals(early, late)
        assertEquals(early, reminderInstant(dst, "01", "30", zone, 0))
        assertEquals(late, reminderInstant(dst, "01", "30", zone, late))
    }
}
