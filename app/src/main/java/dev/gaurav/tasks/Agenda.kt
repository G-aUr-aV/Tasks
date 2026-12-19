package dev.gaurav.tasks

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private val orderByPriority =
    compareByDescending<Task> { it.priority }.thenByDescending { it.created }

fun LocalDate.weekStart(sunday: Boolean): LocalDate =
    with(TemporalAdjusters.previousOrSame(if (sunday) DayOfWeek.SUNDAY else DayOfWeek.MONDAY))

data class Agenda(val open: List<Task>, val done: List<Task>) {
    val total
        get() = open.size + done.size
}

/**
 * A single pass over the book feeds Today, the week strip and the selected day. A plan and a
 * deadline can mark two different dates, but never double count on one day. Completion is always
 * attributed to the day it happened in the planner's time zone.
 */
fun Book.agendas(first: LocalDate, days: Int, today: LocalDate): Map<LocalDate, Agenda> {
    val dates = List(days) { first.plusDays(it.toLong()) }
    val inRange = dates.associateBy { it.toString() }
    val pending = dates.associateWith { mutableListOf<Task>() }
    val finished = dates.associateWith { mutableListOf<Task>() }
    val zone = prefs.zoneId()
    for (task in tasks) {
        if (task.trash != 0L) continue
        if (task.done != 0L) {
            finished[task.done.at(zone).toLocalDate()]?.add(task)
            continue
        }
        val planned = inRange[task.plan]
        val due = inRange[task.deadline]
        if (planned != null) pending.getValue(planned).add(task)
        if (due != null && due != planned) pending.getValue(due).add(task)
        if (today in pending && today != planned && today != due && task.today(today)) {
            pending.getValue(today).add(task)
        }
    }
    return dates.associateWith { day ->
        Agenda(
            pending.getValue(day).sortedWith(orderByPriority),
            finished.getValue(day).sortedByDescending { it.done },
        )
    }
}

fun Book.agenda(date: LocalDate, today: LocalDate) = agendas(date, 1, today).getValue(date)

fun Book.upcoming(today: LocalDate): Map<LocalDate, List<Task>> =
    open
        .filter { it.plan.ifEmpty { it.deadline } > today.toString() }
        .sortedWith(orderByPriority)
        .groupBy { it.plan.ifEmpty { it.deadline }.date() }
        .toSortedMap()

enum class TaskFilter(val title: String) {
    ALL("All"),
    HIGH("High priority"),
    DEADLINE("Has deadline"),
    OVERDUE("Overdue"),
    UNPLANNED("No date"),
    UNFILED("No project"),
    ALERTS("Reminders"),
    REPEATING("Repeating");

    fun matches(task: Task, day: LocalDate) =
        when (this) {
            ALL -> true
            HIGH -> task.priority == 3
            DEADLINE -> task.deadline.isNotEmpty()
            OVERDUE -> task.deadline.isNotEmpty() && task.deadline < day.toString()
            UNPLANNED -> task.plan.isEmpty()
            UNFILED -> task.project.isEmpty()
            ALERTS -> task.reminder > 0
            REPEATING -> task.repeat != "Never"
        }
}

fun Book.groupOpen(today: LocalDate, filter: TaskFilter): Map<String, List<Task>> {
    val visible = open.filter { filter.matches(it, today) }.sortedWith(orderByPriority)
    val groups =
        visible.groupBy { t ->
            when {
                t.plan.isEmpty() -> "Unscheduled"
                t.plan <= today.toString() -> "Today and earlier"
                else -> "Upcoming"
            }
        }
    return listOf("Unscheduled", "Today and earlier", "Upcoming")
        .mapNotNull { group ->
            val tasks = groups[group] ?: return@mapNotNull null
            group to if (group == "Upcoming") tasks.sortedBy { it.plan } else tasks
        }
        .toMap()
}
