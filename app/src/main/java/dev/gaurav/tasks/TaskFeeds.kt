package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.input.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import java.time.LocalDate

/** One scroll owner per list. Headers can stay reachable with hundreds of tasks. */
@Composable
fun Feed(state: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        state = state,
        contentPadding = PaddingValues(bottom = 32.dp),
        content = content,
    )
}

fun LazyListScope.taskItems(s: Session, list: List<Task>) {
    itemsIndexed(list, key = { _, t -> "row:" + t.id }, contentType = { _, _ -> "task" }) { i, t ->
        val movement =
            if (s.book.prefs.reduced) Modifier else Modifier.animateItem(fadeInSpec = null)
        TaskRow(s, t, movement, divider = i > 0)
    }
}

@Composable
fun Upcoming(s: Session, b: Book, today: LocalDate) {
    val selected = s.selected
    val groups = remember(b.tasks, today) { b.upcoming(today) }
    val week = remember(b, today) { b.agendas(today.plusDays(1), 7, today) }
    Head("Upcoming") {
        if (selected != null) Link("Cancel") { s.selected = null }
        else Hit(I.ic_calendar_days, "Open planner", c.action) { s.openWeek(today.plusDays(1)) }
    }
    if (selected != null) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt("${selected.size} selected", 16, 600, modifier = Modifier.weight(1f))
            Space(6)
            Action("Move " + quantity(selected.size), Modifier, enabled = selected.isNotEmpty()) {
                s.sheet = Sheet.MOVE_TASKS
            }
        }
    }
    Feed {
        item("week") {
            if (selected == null) {
                Section("Next 7 days", if (groups.isNotEmpty()) "Select tasks" else null) {
                    s.selected = emptySet()
                }
                WeekStrip(week, null, s::openWeek)
                Gap(12)
            }
        }
        if (groups.isEmpty())
            item {
                Empty(
                    "No upcoming plans",
                    "Add a task for tomorrow or choose another day above.",
                    I.ic_calendar_week,
                )
            }
        groups.forEach { (day, items) ->
            item("group:$day") {
                Gap(8)
                Section(
                    if (day == today.plusDays(1)) "Tomorrow  ·  " + day.label("EEE d MMM")
                    else day.label(if (day.year == today.year) "EEEE d MMM" else "EEE d MMM yyyy"),
                    if (selected == null) "Add task" else null,
                ) {
                    s.planDraft(day.toString())
                }
            }
            taskItems(s, items)
        }
    }
}

@Composable
fun AllTasks(s: Session, b: Book, today: LocalDate) {
    val filter = s.filter
    val groups = remember(b.tasks, today, filter) { b.groupOpen(today, filter) }
    Head("All tasks", if (s.pages.size > 1) s::back else null) {
        Hit(I.ic_list_filter, "Filter tasks", c.action) { s.sheet = Sheet.FILTER_TASKS }
    }
    if (filter != TaskFilter.ALL)
        Section(filter.title, "Clear filter") { s.filter = TaskFilter.ALL }
    key(filter) {
        Feed {
            if (groups.isEmpty())
                item {
                    Empty(
                        if (filter == TaskFilter.ALL) "No open tasks" else "No matches",
                        "Add a task below or check Done for completed tasks.",
                        I.ic_list_check,
                    )
                }
            groups.forEach { (group, tasks) ->
                item("group:$group") { Section(group) }
                taskItems(s, tasks)
            }
        }
    }
}

@Composable
fun Done(s: Session, b: Book, today: LocalDate) {
    val zone = s.zone
    val groups = remember(b.tasks, zone) { b.finished.groupBy { it.done.at(zone).toLocalDate() } }
    Head("Done", s::back)
    Feed {
        if (groups.isEmpty())
            item {
                Empty(
                    "No completed tasks",
                    "Tap a task’s circle to mark it done.",
                    I.ic_circle_check,
                )
            }
        groups.forEach { (day, list) ->
            item("group:$day") {
                Section(
                    when (day) {
                        today -> "Today  ·  "
                        today.minusDays(1) -> "Yesterday  ·  "
                        else -> ""
                    } + day.label("EEE d MMM yyyy")
                )
            }
            taskItems(s, list)
        }
        if (groups.isNotEmpty()) item { Hint("Tap a checkmark to reopen a task.") }
    }
}

@Composable
fun Trash(s: Session, b: Book) {
    val removed = remember(b.tasks) { b.removed }
    Head("Trash", s::back)
    Feed {
        if (removed.isEmpty())
            item { Empty("Trash is empty", "Tasks you remove appear here.", I.ic_trash) }
        items(removed, key = { it.id }) { task ->
            Panel(Modifier.padding(bottom = 12.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Txt(task.title, 16, 600)
                        Gap(6)
                        Txt(
                            "Returns to " + if (task.done == 0L) "All tasks" else "Done",
                            13,
                            500,
                            c.muted,
                        )
                    }
                    Space()
                    Action("Restore", Modifier, soft = true) { s.trash(task) }
                }
            }
        }
    }
}
