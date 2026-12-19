package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

@Composable
fun WeekPlanner(s: Session, b: Book) {
    val today = s.day
    val day = s.weekDay ?: today
    val first = day.with(TemporalAdjusters.previousOrSame(if (b.prefs.sunday) DayOfWeek.SUNDAY else DayOfWeek.MONDAY))
    val plan = remember(b, day, today) { b.agenda(day, today) }
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    Head("Planner", s::back) { if (day != today) Link("Today") { s.weekDay = today; showCalendar = false } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).heightIn(min = 48.dp).clickable { showCalendar = !showCalendar },
            verticalAlignment = Alignment.CenterVertically) {
            Txt(day.label("MMMM yyyy"), 22, 700)
            Space(6)
            IconPic(I.ic_chevron_down, 20, c.action)
        }
        Hit(I.ic_chevron_left, "Previous week") { s.weekDay = day.minusWeeks(1) }
        Hit(I.ic_chevron_right, "Next week") { s.weekDay = day.plusWeeks(1) }
    }
    if (showCalendar) {
        CalendarGrid(s, day.toString()) { s.weekDay = it.date(); showCalendar = false }
    } else {
        BoxWithConstraints {
            val width = maxOf(maxWidth / 7, if (compact) 58.dp else 48.dp)
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                repeat(7) { n ->
                    val date = first.plusDays(n.toLong())
                    val checked = date == day
                    val agenda = remember(b, date, today) { b.agenda(date, today) }
                    val color = if (checked) c.on else c.ink
                    Column(Modifier.width(width).padding(vertical = 8.dp).clip(RoundedCornerShape(20.dp))
                        .then(if (checked) Modifier.background(c.btn) else Modifier)
                        .clickable(role = Role.Tab) { s.weekDay = date }.semantics {
                            selected = checked
                            contentDescription = date.label("EEEE d MMMM yyyy") + ", ${agenda.open.size} open, ${agenda.done.size} done"
                        }.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Txt(date.label("EEEEE"), 13, 600, color)
                        Gap(3)
                        Txt(date.dayOfMonth.toString(), 19, 700, color)
                        Gap(5)
                        Dot(if (agenda.total > 0) color else color.copy(0f), 5)
                    }
                }
            }
        }
    }
    Gap(12)
    Section(day.label("EEEE d MMM"), if (plan.open.isEmpty()) null else "Focus") { s.startFocus(plan.open) }
    TaskList(s, plan.open)
    if (plan.done.isNotEmpty()) {
        Section("Completed · ${plan.done.size}")
        TaskList(s, plan.done)
    }
    if (plan.total == 0) Empty("No tasks on this day", "Choose another date or add a plan below.", I.ic_calendar_days)
}

@Composable
fun Focus(s: Session, b: Book) {
    val queue = remember(s.focusQueue, b) {
        val byId = b.open.associateBy { it.id }
        s.focusQueue.mapNotNull { byId[it] }
    }
    Head("Focus", s::back)
    val task = queue.firstOrNull()
    if (task == null) {
        Empty("All done", "You finished this list.", I.ic_circle_check, "Back to my list", s::back)
        return
    }
    Panel {
        if (b.prefs.scenery) Panorama(c, Modifier.fillMaxWidth().aspectRatio(2.145f))
        Column(Modifier.padding(18.dp)) {
            Meta(I.ic_chart_no_axes_column, "${queue.size} left")
            Gap()
            Txt(task.title, 28, 700, Modifier.clickable { s.details(task) })
            Gap(12)
            Link("Task details") { s.details(task) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Action("Complete", Modifier.weight(1f), icon = I.ic_check) { s.toggle(task) }
                if (queue.size > 1) {
                    Space(10)
                    Link("Skip") { s.focusQueue = (s.focusQueue - task.id) + task.id }
                }
            }
        }
    }
    if (queue.size > 1) {
        Gap()
        Section("Up next")
        TaskList(s, queue.drop(1).take(3))
    }
}
