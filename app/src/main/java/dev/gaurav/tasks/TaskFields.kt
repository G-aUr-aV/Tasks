@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I

@Composable
internal fun TaskFields(s: Session, b: Book, t: Task) {
    when (s.sheet) {
        Sheet.EDIT_TITLE -> {
            var title by rememberSaveable { mutableStateOf(t.title) }
            Field("Task title", title, { title = it.take(2000) }, 2)
            Gap()
            Action("Save title", enabled = title.isNotBlank()) {
                s.applyField(t.copy(title = title.trim()), "Title edited")
            }
        }
        Sheet.CHOOSE_PROJECT -> ProjectPicker(s, b, t)
        Sheet.PLAN_FOR,
        Sheet.DEADLINE -> DateFields(s, t)
        Sheet.PRIORITY ->
            Choices(priorities, priorities[t.priority]) {
                s.applyField(t.copy(priority = priorities.indexOf(it)), "Priority changed")
            }
        Sheet.LABELS -> LabelEditor(s, b, t)
        Sheet.EDIT_NOTES -> NotesEditor(s, t)
        Sheet.SET_REMINDER -> ReminderField(s, t)
        Sheet.REPEAT -> RepeatEditor(s, t)
        else -> {
            Panel {
                if (s.editing) {
                    MenuRow(
                        "Checklists",
                        I.ic_list_check,
                        "Use a starter or reuse your own steps",
                    ) {
                        s.checklistIndex = -1
                        s.sheet = Sheet.CHECKLISTS
                    }
                    Line(52)
                }
                MenuRow("Deadline", I.ic_flag, t.deadline.ifBlank { "Optional" }) {
                    s.sheet = Sheet.DEADLINE
                }
                Line(52)
                MenuRow(
                    "Reminder",
                    I.ic_bell,
                    if (t.reminder > 0) t.reminder.stamp(s.zone) else "Choose a date and time",
                ) {
                    s.sheet = Sheet.SET_REMINDER
                }
                Line(52)
                MenuRow("Repeat", I.ic_repeat, t.repeat) { s.sheet = Sheet.REPEAT }
                Line(52)
                MenuRow("Priority", I.ic_flag, value = priorities[t.priority]) {
                    s.sheet = Sheet.PRIORITY
                }
                Line(52)
                MenuRow("Labels", I.ic_tag, t.labels.joinToString(", ")) { s.sheet = Sheet.LABELS }
                if (s.editing) {
                    Line(52)
                    MenuRow("Notes and checklist", I.ic_note) { s.sheet = Sheet.EDIT_NOTES }
                }
            }
            if (s.editing && s.draftFor(s.draftKey)?.changed == true) {
                Link("Discard draft", c.danger) { s.sheet = Sheet.DISCARD_DRAFT }
            }
            Gap()
            Action(if (s.editing) "Back to draft" else "Back to task", soft = true) {
                s.sheet = Sheet.NONE
            }
        }
    }
}

@Composable
private fun ProjectPicker(s: Session, b: Book, t: Task) {
    Panel {
        MenuRow("No project", I.ic_folder, value = if (t.project == "") "✓" else "") {
            s.applyField(t.copy(project = ""), "Project removed")
        }
        b.projects
            .filterNot { it.archived }
            .forEach { p ->
                Line(52)
                MenuRow(
                    p.name,
                    ProjectSymbol.forProject(p).icon,
                    iconColor = c.projects[p.color],
                    value = if (t.project == p.id) "✓" else "",
                ) {
                    s.applyField(t.copy(project = p.id), "Project changed")
                }
            }
        Line(52)
        MenuRow("New project", I.ic_plus) { s.newProject() }
    }
    Hint("You can change the project after saving.")
}

@Composable
private fun LabelEditor(s: Session, b: Book, t: Task) {
    var text by rememberSaveable { mutableStateOf(t.labels.joinToString(", ")) }
    val labels = text.split(',').map { it.trim() }.filter(String::isNotBlank).distinct()
    Field("Separate labels with commas", text, { text = it.take(1200) })
    val recent =
        remember(b.tasks) {
            b.tasks
                .asSequence()
                .filter { it.trash == 0L && it.labels.isNotEmpty() }
                .sortedByDescending { it.updated }
                .flatMap { it.labels }
                .distinct()
                .take(10)
                .toList()
        }
    if (recent.isNotEmpty()) {
        Section("Recently used")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            recent.forEach { label ->
                Chip(label, if (label in labels) I.ic_check else null, label in labels) {
                    text =
                        (if (label in labels) labels - label else labels + label).joinToString(", ")
                }
            }
        }
    }
    Gap()
    Action("Apply labels") { s.applyField(t.copy(labels = labels), "Labels changed") }
}

@Composable
private fun RepeatEditor(s: Session, t: Task) {
    var frequency by rememberSaveable { mutableStateOf(t.repeat) }
    var every by rememberSaveable { mutableStateOf(t.every.toString()) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        intervals.forEach { n -> Chip(n, on = n == frequency) { frequency = n } }
    }
    Gap()
    val count = every.toIntOrNull() ?: 0
    val next = t.copy(repeat = frequency, every = if (frequency == "Never") 1 else count)
    val occurrence = remember(next, s.day, s.zone) { next.nextOccurrence(s.day, s.zone) }
    if (frequency != "Never") {
        val unit =
            mapOf(
                "Daily" to "days",
                "Weekly" to "weeks",
                "Monthly" to "months",
                "Yearly" to "years",
            )[frequency]
        Field(
            "Repeat every ($unit)",
            every,
            { every = it.filter(Char::isDigit).take(3) },
            keyboard = KeyboardType.Number,
        )
        if (occurrence != null)
            Hint(
                "Completing this task creates the next one for " +
                    occurrence.plan.label("EEEE d MMMM yyyy") +
                    "."
            )
        else if (count > 0)
            Hint(
                "The next task would go beyond the last supported year. Choose a shorter interval or an earlier date."
            )
        else Hint("Choose an interval from 1 to 999.")
    }
    Gap()
    Action("Save repeat", enabled = frequency == "Never" || occurrence != null) {
        s.applyField(next, "Repeat changed")
    }
}
