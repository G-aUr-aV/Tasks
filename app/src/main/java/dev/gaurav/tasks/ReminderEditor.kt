package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import java.time.*

// Calendar math is kept independent of the UI. A spring-forward gap is invalid,
// and editing the later occurrence of a repeated hour preserves the original offset.
fun reminderInstant(
    date: LocalDate,
    hour: String,
    minute: String,
    zone: ZoneId,
    original: Long,
): Long? {
    val h = hour.toIntOrNull()?.takeIf { it in 0..23 } ?: return null
    val m = minute.toIntOrNull()?.takeIf { it in 0..59 } ?: return null
    val local = date.atTime(h, m)
    val options = zone.rules.getValidOffsets(local)
    val prior = original.takeIf { it > 0 }?.at(zone)?.offset
    val offset = options.firstOrNull { it == prior } ?: options.firstOrNull() ?: return null
    return local.toInstant(offset).toEpochMilli()
}

@Composable
fun ReminderField(s: Session, t: Task) {
    val context = LocalContext.current
    val zone = s.zone
    val initial =
        remember(t.id, t.reminder, zone) {
            if (t.reminder > 0) t.reminder.at(zone) else s.now().plusHours(1)
        }
    var date by rememberSaveable {
        mutableStateOf(
            if (t.reminder == 0L && t.plan > s.day.toString()) t.plan
            else initial.toLocalDate().toString()
        )
    }
    var hour by rememberSaveable { mutableStateOf(initial.hour.digits()) }
    var minute by rememberSaveable { mutableStateOf(initial.minute.digits()) }
    var calendar by rememberSaveable { mutableStateOf(false) }
    val timestamp = reminderInstant(date.date(), hour, minute, zone, t.reminder)
    var recheck by remember { mutableStateOf(false) }
    val future = timestamp != null && timestamp > s.now().toInstant().toEpochMilli()
    fun choose(value: ZonedDateTime) {
        date = value.toLocalDate().toString()
        hour = value.hour.digits()
        minute = value.minute.digits()
        calendar = false
        recheck = false
    }
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Chip("In 15 min", I.ic_timer) { choose(s.now().plusMinutes(15)) }
        Chip("In 1 hour") { choose(s.now().plusHours(1)) }
        Chip("Tomorrow, 09:00") { choose(s.day.plusDays(1).atTime(9, 0).atZone(zone)) }
    }
    Gap(10)
    Panel {
        MenuRow("Date", I.ic_calendar_week, value = date.date().label("EEE d MMM yyyy")) {
            calendar = !calendar
        }
        if (calendar)
            Column(Modifier.padding(horizontal = 8.dp)) {
                CalendarGrid(s, date) {
                    date = it
                    calendar = false
                    recheck = false
                }
            }
        Line(52)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Txt("Time · 24 hour", 16, 600)
            Gap(10)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    Field(
                        "Hour",
                        hour,
                        {
                            hour = it.filter(Char::isDigit).take(2)
                            recheck = false
                        },
                        keyboard = KeyboardType.Number,
                    )
                }
                Txt(":", 24, 700, c.muted, Modifier.padding(horizontal = 8.dp))
                Box(Modifier.weight(1f)) {
                    Field(
                        "Minute",
                        minute,
                        {
                            minute = it.filter(Char::isDigit).take(2)
                            recheck = false
                        },
                        keyboard = KeyboardType.Number,
                    )
                }
            }
            Gap(12)
            Meta(I.ic_globe, zone.id)
        }
    }
    Gap(12)
    when {
        timestamp == null ->
            Info(
                "Check the time",
                "Use an hour from 0 to 23 and minutes from 0 to 59. A clock change can skip an hour.",
            )
        !future || recheck -> Info("Choose a future time", "This time has already passed.")
        !s.book.prefs.notifications -> Hint("Reminders are off. You can turn them on in Settings.")
        else ->
            Hint(
                "Notify me on this phone on " +
                    timestamp.at(zone).toLocalDate().label("EEE d MMM") +
                    " at " +
                    timestamp.clock(zone) +
                    "."
            )
    }
    Gap(12)
    Action("Set reminder", icon = I.ic_bell, enabled = future && !recheck) {
        if (timestamp == null || timestamp <= s.now().toInstant().toEpochMilli()) recheck = true
        else
            s.applyField(t.copy(reminder = timestamp), "Reminder changed") {
                if (s.book.prefs.notifications && !notificationsAllowed(context))
                    s.sheet = Sheet.ALLOW_TASK_REMINDERS
            }
    }
    if (t.reminder != 0L)
        Link("Remove reminder") { s.applyField(t.copy(reminder = 0), "Reminder removed") }
}

private fun Int.digits() = toString().padStart(2, '0')
