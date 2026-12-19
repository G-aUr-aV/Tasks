package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import java.time.LocalDate

fun quantity(n: Int) = "$n " + if (n == 1) "task" else "tasks"

@Composable
fun Today(s: Session, b: Book, day: LocalDate) {
    val plan = remember(b, day) { b.agenda(day, day) }
    val tasks = plan.open
    val count = plan.done.size
    val scroll = rememberLazyListState()
    var showDone by rememberSaveable(day) { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = scroll,
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item("sky") {
            DayHead(
                day,
                count,
                count + tasks.size,
                b.prefs,
                onPlan = { s.openWeek(day) },
                onProgress = { s.openWeek(day) },
                onAppearance = { s.go(Page.APPEARANCE) },
            )
        }
        if (tasks.isEmpty()) {
            item("empty") { OpenDay(s, b, count) }
        } else {
            item("heading") {
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(start = 22.dp, end = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Txt("To do", 23, 700, modifier = Modifier.semantics { heading() })
                    Space(9)
                    Txt(tasks.size.toString(), 18, 500, c.muted)
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(
                            role = Role.Button
                        ) {
                            s.startFocus(tasks)
                        },
                        Alignment.Center,
                    ) {
                        Row(
                            Modifier.background(c.panel, CircleShape)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconPic(I.ic_focus, 18, c.action)
                            Space(6)
                            Txt("Focus", 15, 600, c.action)
                        }
                    }
                }
            }
            itemsIndexed(tasks, key = { _, t -> "open:" + t.id }) { index, t ->
                val movement =
                    if (b.prefs.reduced) Modifier else Modifier.animateItem(fadeInSpec = null)
                TaskRow(s, t, movement, divider = index > 0)
            }
        }
        if (count > 0) {
            item("done") {
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .clickable(role = Role.Button) { showDone = !showDone }
                        .padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconPic(I.ic_circle_check, 20, c.success)
                    Space(10)
                    Txt("Completed today", 16, 600, c.ink, Modifier.weight(1f))
                    Txt("$count", 16, 500, c.muted)
                    Space(10)
                    IconPic(
                        if (showDone) I.ic_chevron_down else I.ic_chevron_right,
                        18,
                        c.muted,
                        if (showDone) "Collapse" else "Expand",
                    )
                }
            }
            if (showDone)
                itemsIndexed(plan.done, key = { _, t -> "done:" + t.id }) { i, t ->
                    TaskRow(s, t, divider = i > 0)
                }
        }
        if (b.tasks.isNotEmpty())
            item("all") {
                Box(Modifier.fillMaxWidth(), Alignment.Center) {
                    Link("All tasks") { s.go(Page.ALL_TASKS) }
                }
            }
    }
}

@Composable
private fun OpenDay(s: Session, b: Book, count: Int) {
    if (b.tasks.isEmpty()) {
        Welcome(s)
        return
    }
    if (count > 0)
        Empty(
            "All done for today",
            "You finished " +
                quantity(count) +
                ". See what’s ahead or keep the rest of today free.",
            I.ic_circle_check,
            "View Done",
        ) {
            s.go(Page.DONE)
        }
    else
        Empty(
            "Your day is open",
            "Choose a task from your list or add something below.",
            I.ic_sprout,
            "Plan my day",
        ) {
            s.go(Page.ALL_TASKS)
        }
}

@Composable
fun TaskRow(s: Session, t: Task, modifier: Modifier = Modifier, divider: Boolean = false) {
    val project = s.book.project(t.project)
    val color = project?.let { c.projects[it.color] } ?: c.action
    val done = t.done != 0L
    val selection = s.selected
    val chosen = selection?.contains(t.id) == true
    val checked = chosen || done
    fun select() {
        s.selected = if (chosen) selection - t.id else selection.orEmpty() + t.id
    }
    val shape = if (selection != null) RoundedCornerShape(6.dp) else CircleShape
    val stroke = if (done) c.success else if (chosen) c.primary else color
    val today = s.page == Page.TODAY
    Column(modifier.fillMaxWidth().background(if (chosen) c.soft else Color.Transparent)) {
        if (divider) Line(if (today) 62 else 52)
        Row(
            Modifier.fillMaxWidth()
                .padding(start = if (today) 10.dp else 0.dp, end = if (today) 6.dp else 0.dp)
        ) {
            Box(
                Modifier.size(48.dp, 56.dp)
                    .clip(CircleShape)
                    .semantics {
                        contentDescription =
                            when {
                                selection != null -> "Select "
                                done -> "Reopen "
                                else -> "Complete "
                            } + t.title
                        toggleableState = ToggleableState(checked)
                    }
                    .clickable(role = Role.Checkbox) {
                        if (selection != null) select() else s.toggle(t)
                    },
                Alignment.Center,
            ) {
                Box(
                    Modifier.size(24.dp)
                        .border(2.dp, stroke, shape)
                        .background(if (checked) stroke else stroke.copy(.09f), shape),
                    Alignment.Center,
                ) {
                    if (checked) IconPic(I.ic_check, 18, c.onPrimary)
                }
            }
            Space(4)
            Column(
                Modifier.weight(1f)
                    .heightIn(min = 56.dp)
                    .clickable(
                        onClickLabel = if (selection != null) "Select task" else "Open details"
                    ) {
                        if (selection != null) select() else s.details(t)
                    }
                    .padding(top = 15.dp, bottom = 13.dp)
            ) {
                Txt(t.title, 17, 600, if (done) c.muted else c.ink, lh = 23, strike = done)
                TaskMetadata(s, t, project, color)
            }
            Space(4)
            if (selection == null)
                Box(Modifier.padding(top = 2.dp)) {
                    Hit(I.ic_dots, "Actions for " + t.title) { s.props(t, Sheet.TASK_ACTIONS) }
                }
        }
    }
}

@Composable
private fun TaskMetadata(s: Session, t: Task, project: Project?, color: Color) {
    val day = s.day
    val counts = remember(t.notes) { t.checks() }
    val showPlan =
        s.page in listOf(Page.SEARCH, Page.ALL_TASKS, Page.PROJECT) && t.plan.isNotEmpty() && t.open
    if (
        project == null &&
            counts.isEmpty() &&
            !showPlan &&
            t.deadline.isEmpty() &&
            t.reminder == 0L &&
            t.repeat == "Never" &&
            t.priority == 0 &&
            t.done == 0L
    )
        return
    Gap(4)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (project != null) Meta(ProjectSymbol.forProject(project).icon, project.name, color)
        if (counts.isNotEmpty())
            Meta(I.ic_list_check, "${counts.count { it.groupValues[1] != " " }}/${counts.size}")
        if (t.done != 0L) Meta(I.ic_clock, t.done.clock(s.zone))
        else {
            if (showPlan) Meta(I.ic_calendar_week, t.plan.dayLabel(day))
            if (t.deadline.isNotEmpty()) {
                val due = t.deadline.dayLabel(day).let { if (it == "Today") "today" else it }
                Meta(
                    I.ic_flag,
                    "Due $due",
                    if (t.deadline <= day.toString() || t.plan > t.deadline) c.warning else c.muted,
                )
            }
            if (t.reminder > 0) Meta(I.ic_bell, t.reminder.clock(s.zone))
            if (t.repeat != "Never") Meta(I.ic_repeat, t.repeat)
            if (t.priority > 0) Meta(I.ic_star, priorities[t.priority], c.accent)
        }
    }
}

@Composable
fun Meta(icon: Int, text: String, color: Color = c.muted) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconPic(icon, 15, color)
        Space(4)
        Txt(text, 13, 500, color, lh = 19, lines = 1)
    }
}
