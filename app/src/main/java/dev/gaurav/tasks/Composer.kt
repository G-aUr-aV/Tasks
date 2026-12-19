package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.*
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
fun Composer(s: Session, key: String) {
    val retained = s.draftFor(key)
    val draft = remember(key, s.day, retained) { retained ?: s.newDraft(key) }
    DisposableEffect(key, draft) { onDispose { s.dropEmptyDraft(key, draft) } }
    val task = draft.task()
    val fm = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    var active by remember { mutableStateOf(false) }
    val expanded = active || draft.changed
    val enabled = task.title.isNotBlank() && !s.busy
    fun edit(field: Sheet) = s.draft(key, draft, field)
    fun submit() {
        s.add(key, draft.task()) { fm.clearFocus() }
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
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(48.dp).clip(shape).clickable(
                    role = Role.Button,
                    onClickLabel = "New task",
                ) {
                    focus.requestFocus()
                    keyboard?.show()
                },
                Alignment.Center,
            ) {
                Box(
                    Modifier.size(34.dp).background(c.primary, RoundedCornerShape(12.dp)),
                    Alignment.Center,
                ) {
                    IconPic(I.ic_plus, 22, c.onPrimary, "New task")
                }
            }
            Space(5)
            BasicTextField(
                state = draft.input,
                inputTransformation = InputTransformation.maxLengthTrim(2000),
                modifier =
                    Modifier.weight(1f)
                        .focusRequester(focus)
                        .onFocusChanged {
                            active = it.isFocused
                            if (active) s.keepDraft(key, draft)
                        }
                        .semantics { contentDescription = "Task title" }
                        .heightIn(min = 48.dp),
                lineLimits = TextFieldLineLimits.SingleLine,
                readOnly = s.busy,
                textStyle = style(16, 500),
                cursorBrush = SolidColor(c.action),
                keyboardOptions =
                    KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                onKeyboardAction = { submit() },
                decorator = { inner ->
                    Box(
                        Modifier.padding(top = 10.dp, bottom = 10.dp, end = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (task.title.isEmpty()) Txt("Add a task…", 16, 500, c.muted, lines = 1)
                        inner()
                    }
                },
            )
            if (expanded) {
                Box(
                    Modifier.sizeIn(minWidth = 60.dp, minHeight = 48.dp).clip(shape).clickable(
                        enabled = enabled,
                        role = Role.Button,
                    ) {
                        submit()
                    },
                    Alignment.Center,
                ) {
                    Txt("Add", 16, 700, if (enabled) c.action else c.muted)
                }
            } else {
                Hit(I.ic_calendar_days, "Choose plan date") { edit(Sheet.PLAN_FOR) }
            }
        }
        if (expanded) {
            val projects = s.book.projects
            val day = s.day
            val suggestion = remember(task, projects, day) { captureHint(task, projects, day) }
            val applied = draft.lastHint()
            val separate = compact && (suggestion != null || applied != null)
            if (separate) {
                Row(Modifier.padding(horizontal = 10.dp).horizontalScroll(rememberScrollState())) {
                    CaptureOffers(suggestion, applied, draft)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val scroll = rememberScrollState()
                LaunchedEffect(suggestion?.label, applied?.label) {
                    if (suggestion != null || applied != null) scroll.scrollTo(0)
                }
                Row(
                    Modifier.weight(1f).horizontalScroll(scroll),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val appliedProject = applied?.field == CaptureHint.Field.PROJECT
                    val appliedDate = applied?.field == CaptureHint.Field.PLAN
                    if (appliedProject) {
                        Chip(
                            s.book.project(task.project)?.name ?: "No project",
                            I.ic_folder,
                            true,
                        ) {
                            edit(Sheet.CHOOSE_PROJECT)
                        }
                    }
                    Chip(task.plan.dayLabel(s.day), I.ic_calendar_week, appliedDate) {
                        edit(Sheet.PLAN_FOR)
                    }
                    if (!separate) CaptureOffers(suggestion, applied, draft)
                    if (task.notes.isNotEmpty()) {
                        val steps = remember(task.notes) { task.checks().size }
                        Chip(
                            if (steps == 0) "Notes"
                            else "$steps " + if (steps == 1) "step" else "steps",
                            if (steps == 0) I.ic_note else I.ic_list_check,
                        ) {
                            edit(Sheet.EDIT_NOTES)
                        }
                    }
                    if (!appliedProject)
                        Chip(s.book.project(task.project)?.name ?: "No project", I.ic_folder) {
                            edit(Sheet.CHOOSE_PROJECT)
                        }
                    if (task.deadline.isNotEmpty())
                        Chip("Due " + task.deadline.dayLabel(s.day), I.ic_flag) {
                            edit(Sheet.DEADLINE)
                        }
                    if (task.reminder > 0)
                        Chip(task.reminder.clock(s.zone), I.ic_bell) { edit(Sheet.SET_REMINDER) }
                    if (task.priority > 0)
                        Chip(priorities[task.priority], I.ic_flag) { edit(Sheet.PRIORITY) }
                    if (task.repeat != "Never")
                        Chip(task.repeat, I.ic_repeat) { edit(Sheet.REPEAT) }
                    if (task.labels.isNotEmpty())
                        Chip(task.labels.joinToString(), I.ic_tag) { edit(Sheet.LABELS) }
                }
                Hit(I.ic_dots, "Add details") { edit(Sheet.ADD_DETAILS) }
            }
        }
    }
}

// A link offers a change. Only the destination chip is highlighted after a tap.
@Composable
private fun CaptureOffers(suggestion: CaptureHint?, applied: CaptureHint?, draft: CaptureDraft) {
    if (applied != null) {
        Link("Undo suggestion") { draft.applyHint(applied, true) }
    }
    if (suggestion != null) {
        Row(
            Modifier.heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) { draft.applyHint(suggestion, false) }
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconPic(
                if (suggestion.field == CaptureHint.Field.PLAN) I.ic_calendar_days else I.ic_folder,
                17,
                c.action,
            )
            Space(5)
            Txt(suggestion.label, 14, 600, c.action, Modifier.widthIn(max = 260.dp), lines = 1)
        }
    }
}
