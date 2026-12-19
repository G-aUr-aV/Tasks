package dev.gaurav.tasks

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I

/** This index can contain every task on the phone. Only bind the visible rows. */
@Composable
fun VersionIndex(s: Session, b: Book) {
    Head(Page.VERSION_HISTORY.title, s::back)
    val edits =
        remember(b.tasks, b.versions) {
            val touched = b.versions.mapTo(HashSet()) { it.task.id }
            b.tasks.filter { it.id in touched }.sortedByDescending { it.updated }
        }
    Feed {
        if (edits.isEmpty())
            item {
                Empty("No previous versions", "Edits to your tasks will appear here.", I.ic_history)
            }
        items(edits, key = { it.id }) { task ->
            MenuRow(task.title, I.ic_history, task.updated.stamp(s.zone)) {
                s.target = task
                s.draftKey = ""
                s.go(Page.EARLIER_VERSIONS)
            }
        }
    }
}

@Composable
fun TaskHistory(s: Session, b: Book) {
    val t = s.current ?: return
    if (s.page == Page.EARLIER_VERSIONS) {
        Head(s.page.title, s::back)
        Txt(t.title, 22, 600, modifier = Modifier.padding(6.dp))
        Gap()
        val versions = b.versions.filter { it.task.id == t.id }
        Panel {
            MenuRow(t.updated.stamp(s.zone), I.ic_history, "Current version") { s.back() }
            versions.forEach { v ->
                Line(52)
                MenuRow(
                    v.task.updated.stamp(s.zone),
                    I.ic_note,
                    "Before · " + v.reason.lowercase(),
                ) {
                    s.version = v
                    s.go(Page.REVIEW_CHANGES)
                }
            }
        }
        if (versions.isEmpty()) Hint("When you edit this task, earlier versions will appear here.")
        return
    }
    if (s.page == Page.REVIEW_CHANGES) {
        val v = s.version?.task ?: return
        Head("Review changes", s::back)
        Hint(v.updated.stamp(s.zone))
        Panel {
            Column(Modifier.padding(18.dp)) {
                Txt(v.title, 22, 600)
                Gap(12)
                Txt(b.project(v.project)?.name ?: "No project", 15, 500, c.muted)
                Txt("Plan · " + v.plan.dayLabel(s.day), 15, 500, c.muted)
                Txt("Deadline · " + v.deadline.dayLabel(s.day), 15, 500, c.muted)
                if (v.reminder > 0) Txt("Reminder · " + v.reminder.stamp(s.zone), 15, 500, c.muted)
                Txt(v.labels.joinToString(" · "), 14, 500, c.action)
                Gap(12)
                Txt(v.notes.ifBlank { "No notes" }, 15, 400)
            }
        }
        Hint(
            "Restore these details and keep the task’s current completion status. The current version will stay in history."
        )
        Action("Restore this version") {
            val restored = v.copy(done = t.done, trash = t.trash)
            s.save(
                "Earlier version restored",
                after = {
                    s.back()
                    s.back()
                    s.target = restored
                },
            ) {
                it.put(restored, "Version restored")
            }
        }
        return
    }
}
