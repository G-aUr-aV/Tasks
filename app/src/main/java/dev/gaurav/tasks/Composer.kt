package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I

// Today, dated plans, projects and All tasks share one editor. The draft (including
// its title) lives in Session while a property sheet or the project editor is open.
@Composable
fun Composer(s: Session, key: String = s.page) {
    val retained = s.draftFor(key)
    val draft = remember(key, s.day, retained) { retained ?: s.newDraft(key) }
    DisposableEffect(key, draft) {
        onDispose { s.dropEmptyDraft(key, draft) }
    }
    val task = draft.task()
    val fm = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    var active by remember { mutableStateOf(false) }
    val expanded = active || draft.changed
    val enabled = task.title.isNotBlank() && !s.busy
    fun edit(field: String) = s.draft(key, draft, field)
    fun submit() {
        if (enabled) s.add(key, task) { fm.clearFocus() }
    }

    LaunchedEffect(s.focus) {
        if (s.focus > 0 && key == s.draftKey) {
            focus.requestFocus()
            keyboard?.show()
            s.focus = 0
        }
    }
    val shape = RoundedCornerShape(17.dp)
    val outline = if (active) Modifier.border(1.5.dp, c.action, shape) else Modifier
    Column(Modifier.fillMaxWidth().clip(shape).background(c.panel).then(outline)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(48.dp).clip(shape).clickable(role = Role.Button, onClickLabel = "New task") {
                    focus.requestFocus()
                    keyboard?.show()
                }, Alignment.Center
            ) {
                Box(Modifier.size(34.dp).background(c.btn, RoundedCornerShape(12.dp)), Alignment.Center) {
                    IconPic(I.ic_plus, 22, c.on, "New task")
                }
            }
            Space(5)
            BasicTextField(
                state = draft.input,
                inputTransformation = InputTransformation.maxLengthTrim(2000),
                modifier = Modifier.weight(1f).focusRequester(focus).onFocusChanged {
                    active = it.isFocused
                    if (active) s.keepDraft(key, draft)
                }
                    .semantics { contentDescription = "Task title" }.heightIn(min = 48.dp),
                lineLimits = TextFieldLineLimits.SingleLine,
                readOnly = s.busy,
                textStyle = style(16, 500),
                cursorBrush = SolidColor(c.action),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done
                ),
                onKeyboardAction = { submit() },
                decorator = { inner ->
                    Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
                        if (task.title.isEmpty()) Txt("Add a task…", 16, 500, c.mut, lines = 1)
                        inner()
                    }
                }
            )
            if (expanded) {
                Box(
                    Modifier.sizeIn(minWidth = 60.dp, minHeight = 48.dp).clip(shape)
                        .clickable(enabled = enabled, role = Role.Button) { submit() },
                    Alignment.Center
                ) { Txt("Add", 16, 700, if (enabled) c.action else c.mut) }
            } else {
                Hit(I.ic_calendar_days, "Choose plan date") { edit("Plan for") }
            }
        }
        if (expanded) {
            Row(
                Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Chip(task.plan.dayLabel(s.day), I.ic_calendar_week) { edit("Plan for") }
                    if (task.notes.isNotEmpty()) {
                        val steps = remember(task.notes) { task.checks().size }
                        Chip(if (steps == 0) "Notes" else "$steps " + if(steps == 1) "step" else "steps",
                            if(steps == 0) I.ic_note else I.ic_list_check) { edit("Edit notes") }
                    }
                    Chip(s.book.project(task.project)?.name ?: "No project", I.ic_folder) { edit("Choose project") }
                    if (task.deadline.isNotEmpty()) Chip("Due " + task.deadline.dayLabel(s.day), I.ic_flag) { edit("Deadline") }
                    if (task.reminder > 0) Chip(task.reminder.clock(s.zone), I.ic_bell) { edit("Set reminder") }
                    if (task.priority > 0) Chip(priorities[task.priority], I.ic_flag) { edit("Priority") }
                    if (task.repeat != "Never") Chip(task.repeat, I.ic_repeat) { edit("Repeat") }
                    if (task.labels.isNotEmpty()) Chip(task.labels.joinToString(), I.ic_tag) { edit("Labels") }
                }
                Hit(I.ic_dots, "Add details") { edit("Add details") }
            }
        }
    }
}
