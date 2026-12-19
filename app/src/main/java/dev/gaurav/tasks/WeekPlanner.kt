package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun WeekPlanner(s: Session, b: Book, today: LocalDate) {
    val day = s.weekDay ?: today
    val first = day.weekStart(b.prefs.sunday)
    val week = remember(b, first, today) { b.agendas(first, 7, today) }
    val plan = week.getValue(day)
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    fun select(newDay: LocalDate) {
        if (newDay.year !in 1..9999) return
        s.weekDay = newDay
        showCalendar = false
    }
    Head("Planner", s::back) {
        if (day != today) Link("Today") { select(today) }
        Hit(
            if (showCalendar) I.ic_calendar_week else I.ic_calendar_days,
            if (showCalendar) "Show week" else "Show month",
            c.action,
        ) {
            showCalendar = !showCalendar
        }
    }
    key(day, showCalendar) {
        Feed {
            item("dates") {
                if (showCalendar) CalendarGrid(s, day.toString()) { select(it.date()) }
                else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button, onClickLabel = "Choose date") {
                                    showCalendar = true
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Txt(
                                day.label("MMMM yyyy"),
                                22,
                                700,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Space(6)
                            IconPic(I.ic_chevron_down, 20, c.action)
                        }
                        if (day.minusWeeks(1).year >= 1)
                            Hit(I.ic_chevron_left, "Previous week") { select(day.minusWeeks(1)) }
                        if (day.plusWeeks(1).year <= 9999)
                            Hit(I.ic_chevron_right, "Next week") { select(day.plusWeeks(1)) }
                    }
                    Gap(8)
                    WeekStrip(week, day, ::select)
                    Gap(12)
                    Row(
                        Modifier.padding(horizontal = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Dot(c.action, 8)
                        Space(6)
                        Txt("Open", 13, 500, c.muted)
                        Space(16)
                        Dot(c.success, 8)
                        Space(6)
                        val done = week.values.sumOf { it.done.size }
                        Txt("$done done this week", 13, 500, c.muted)
                    }
                }
                Gap(18)
                Section(day.label("EEEE d MMM"), if (plan.open.isEmpty()) null else "Focus") {
                    s.startFocus(plan.open)
                }
            }
            taskItems(s, plan.open)
            if (plan.done.isNotEmpty()) {
                item("finished") { Section("Completed · ${plan.done.size}") }
                taskItems(s, plan.done)
            }
            if (plan.total == 0)
                item {
                    Empty(
                        "No tasks on this day",
                        "Add a task below to plan it for " + day.label("EEEE d MMM") + ".",
                        I.ic_calendar_days,
                    )
                }
        }
    }
}

@Composable
fun WeekStrip(week: Map<LocalDate, Agenda>, day: LocalDate?, select: (LocalDate) -> Unit) {
    val maximum = maxOf(2, week.values.maxOf { it.total })
    val scroll = rememberScrollState()
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.panel)
    ) {
        val cell = maxOf(maxWidth / 7, maxOf(48f, 44f * fontScale).dp)
        val active = week.keys.indexOf(day)
        LaunchedEffect(active, scroll.maxValue) {
            if (active >= 0 && scroll.maxValue != Int.MAX_VALUE) {
                scroll.scrollTo((active / 6f * scroll.maxValue).roundToInt())
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
            for ((date, plan) in week) {
                if (date.year !in 1..9999) {
                    Spacer(Modifier.width(cell))
                    continue
                }
                val current = date == day
                val color = if (current) c.primary else c.ink
                val palette = c
                Column(
                    Modifier.width(cell)
                        .clip(RoundedCornerShape(18.dp))
                        .then(
                            if (current)
                                Modifier.background(c.selected)
                                    .border(1.5.dp, c.primary, RoundedCornerShape(18.dp))
                            else Modifier
                        )
                        .semantics {
                            selected = current
                            contentDescription = date.label("EEEE d MMMM yyyy")
                            stateDescription = "${plan.open.size} open, ${plan.done.size} done"
                        }
                        .clickable(role = Role.Tab) { select(date) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Txt(date.label("EEE").take(2), 13, 600, if (current) c.ink else c.muted)
                    Gap(4)
                    Txt(date.dayOfMonth.toString(), 19, 700, color)
                    Gap(6)
                    Canvas(Modifier.size(25.dp, 19.dp)) {
                        val radius = CornerRadius(3.dp.toPx())
                        if (plan.total == 0) {
                            drawRoundRect(
                                color.copy(alpha = .2f),
                                Offset(0f, size.height - 2.dp.toPx()),
                                Size(size.width, 2.dp.toPx()),
                                radius,
                            )
                        }
                        fun bar(count: Int, left: Float, tint: androidx.compose.ui.graphics.Color) {
                            if (count == 0) return
                            val h = (size.height * count / maximum).coerceAtLeast(3.dp.toPx())
                            drawRoundRect(
                                tint,
                                Offset(left, size.height - h),
                                Size(size.width * .42f, h),
                                radius,
                            )
                        }
                        val single = size.width * .29f
                        bar(plan.open.size, if (plan.done.isEmpty()) single else 0f, palette.action)
                        bar(
                            plan.done.size,
                            if (plan.open.isEmpty()) single else size.width * .58f,
                            palette.success,
                        )
                    }
                }
            }
        }
    }
}
