package dev.gaurav.tasks

import java.time.LocalDate
import java.time.ZoneId

/** A deterministic preview, independent of checklist length or generated task ids. */
internal data class Occurrence(val plan: LocalDate, val deadline: LocalDate?, val reminder: Long)

internal fun Task.nextOccurrence(day: LocalDate, zone: ZoneId): Occurrence? {
    if (every !in 1..999 || repeat == "Never") return null
    val origin = if (plan.isEmpty()) day else plan.date()
    val period = every.toLong()
    val next =
        when (repeat) {
            "Daily",
            "Weekly" -> {
                val stride = period * if (repeat == "Weekly") 7 else 1
                val distance = (day.toEpochDay() - origin.toEpochDay()).coerceAtLeast(0)
                origin.plusDays((distance / stride + 1) * stride)
            }
            "Monthly",
            "Yearly" -> {
                // Preserve calendar clipping, including January 31 to February 28 to March 28.
                val months = period * if (repeat == "Yearly") 12 else 1
                var candidate = origin.plusMonths(months)
                while (candidate <= day && candidate.year <= 9999) candidate =
                    candidate.plusMonths(months)
                candidate
            }
            else -> return null
        }
    if (next.year !in 1..9999) return null
    val shift = next.toEpochDay() - origin.toEpochDay()
    val due = deadline.takeIf(String::isNotEmpty)?.date()?.plusDays(shift)
    if (due != null && due.year !in 1..9999) return null
    val alarm =
        if (reminder == 0L) 0L
        else {
            val shifted = reminder.at(zone).plusDays(shift)
            if (shifted.year !in 1..9999) return null
            shifted.toInstant().toEpochMilli()
        }
    return Occurrence(next, due, alarm)
}

internal fun Task.next(now: Long, zone: ZoneId): Task? {
    val next = nextOccurrence(now.at(zone).toLocalDate(), zone) ?: return null
    return copy(
        id = uid(),
        follows = id,
        plan = next.plan.toString(),
        created = now,
        updated = now,
        done = 0,
        deadline = next.deadline?.toString().orEmpty(),
        reminder = next.reminder,
        notes = checkPattern.replace(notes) { "- [ ] " + it.groupValues[2] },
    )
}
