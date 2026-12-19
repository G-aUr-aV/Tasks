package dev.gaurav.tasks

import android.content.ClipData
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import kotlinx.coroutines.launch

@Composable
fun ColumnScope.Details(s: Session, b: Book) {
    val task = s.current
    if (task == null) {
        Head("Task unavailable", s::back)
        NoticeBar(s)
        Hint("Return to the list to see the latest changes.")
        return
    }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    Head("Task details", s::back) {
        if (!compact)
            Hit(I.ic_copy, "Copy name") {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Task", task.title)))
                }
                s.notice = Notice("Task name copied")
            }
        Hit(I.ic_dots, "Task actions", c.action) { s.props(task, Sheet.TASK_ACTIONS) }
    }
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
        Column(Modifier.padding(horizontal = 4.dp)) {
            Txt(
                task.title,
                28,
                700,
                modifier =
                    Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .semantics { heading() }
                        .clickable(role = Role.Button, onClickLabel = "Rename task") {
                            s.props(task, Sheet.EDIT_TITLE)
                        }
                        .padding(vertical = 6.dp),
                lh = 35,
            )
            if (b.prefs.tracker.isNotEmpty()) {
                issuePattern
                    .findAll(task.title)
                    .map { it.value }
                    .distinct()
                    .forEach { id ->
                        Link("Open $id ↗") {
                            runCatching { uri.openUri(b.prefs.tracker.replace("{key}", id)) }
                                .onFailure { s.notice = Notice("No browser available") }
                        }
                    }
            }
            Gap(8)
            Properties(s, b, task)
        }
        Gap(16)
        TaskNotes(s, task)
        Gap(14)
        Panel {
            MenuRow("Edit history", I.ic_history, "Last edit · " + task.updated.stamp(s.zone)) {
                s.go(Page.EARLIER_VERSIONS)
            }
        }
        Gap(24)
    }
    NoticeBar(s)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!compact) {
            Dot(c.success, 8)
            Space()
            Txt(if (s.busy) "Saving…" else "Saved", 14, 500, c.muted, Modifier.weight(1f))
            Space(12)
        }
        val label =
            when {
                compact && s.busy -> "Saving…"
                task.done == 0L -> "Complete"
                else -> "Reopen"
            }
        Action(label, Modifier.weight(1.7f), icon = I.ic_check, enabled = !s.busy) {
            s.toggle(task)
        }
    }
}

@Composable
private fun Properties(s: Session, b: Book, t: Task) {
    val project = b.project(t.project)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (project == null) Chip("No project", I.ic_folder) { s.props(t, Sheet.CHOOSE_PROJECT) }
        else {
            val color = c.projects[project.color]
            Box(
                Modifier.widthIn(max = 260.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClickLabel = "Change project") {
                        s.props(t, Sheet.CHOOSE_PROJECT)
                    },
                Alignment.Center,
            ) {
                Row(
                    Modifier.background(color.copy(.12f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconPic(ProjectSymbol.forProject(project).icon, 18, color)
                    Space(6)
                    Txt(project.name, 13, 600, color, lines = 1)
                }
            }
        }
        Chip(t.plan.dayLabel(s.day), I.ic_calendar_week) { s.props(t, Sheet.PLAN_FOR) }
        if (t.deadline != "")
            Chip("Due " + t.deadline.dayLabel(s.day), I.ic_flag) { s.props(t, Sheet.DEADLINE) }
        if (t.reminder > 0)
            Chip(t.reminder.stamp(s.zone), I.ic_bell) { s.props(t, Sheet.SET_REMINDER) }
        if (t.repeat != "Never") Chip(t.repeat, I.ic_repeat) { s.props(t, Sheet.REPEAT) }
        if (t.priority > 0) Chip(priorities[t.priority], I.ic_star) { s.props(t, Sheet.PRIORITY) }
        if (t.labels.isNotEmpty())
            Chip(t.labels.joinToString(", "), I.ic_tag) { s.props(t, Sheet.LABELS) }
        Hit(I.ic_plus, "Add a property", c.action) { s.props(t, Sheet.ADD_A_PROPERTY) }
    }
}

@Composable
fun TaskNotes(s: Session, t: Task) {
    val checks = remember(t.notes) { t.checks() }
    val notes = remember(t.notes) { checkPattern.replace(t.notes, "").trim() }
    Panel {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt("Notes", 17, 600, modifier = Modifier.weight(1f).semantics { heading() })
                Hit(I.ic_pencil, "Edit notes", c.action) { s.props(t, Sheet.EDIT_NOTES) }
            }
            if (notes.isNotEmpty()) {
                Markdown(notes)
                Gap(14)
            } else if (checks.isEmpty()) {
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                        s.props(t, Sheet.EDIT_NOTES)
                    },
                    Alignment.CenterStart,
                ) {
                    Txt("Add notes, links or a checklist…", 15, 400, c.muted)
                }
            }
            if (checks.isNotEmpty()) {
                val done = checks.count { it.groupValues[1] != " " }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt(
                        "Checklist",
                        16,
                        600,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    Txt(
                        "$done of ${checks.size}",
                        14,
                        600,
                        if (done == checks.size) c.success else c.action,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Gap(10)
                ProgressRail(
                    done.toFloat() / checks.size,
                    if (done == checks.size) c.success else c.action,
                )
                Gap(8)
                checks.forEachIndexed { index, item ->
                    val checked = item.groupValues[1] != " "
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .semantics { toggleableState = ToggleableState(checked) }
                            .clickable(role = Role.Checkbox) { s.toggleStep(t, index) }
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked, null)
                        Space(12)
                        Txt(
                            item.groupValues[2],
                            16,
                            500,
                            if (checked) c.muted else c.ink,
                            strike = checked,
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { s.props(t, Sheet.ADD_STEP) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconPic(I.ic_plus, 21, c.action)
                Space(12)
                Txt("Add step", 15, 600, c.action)
            }
        }
    }
}
