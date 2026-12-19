package dev.gaurav.tasks

import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class LocalCopy(val file: File, val date: String)

@Composable
fun DataPages(s: Session, b: Book) {
    val r = s.recovery
    val page = s.page
    val busy = r.working.isNotEmpty() || s.busy
    Head(page.title, s::back)
    if (r.working != "") {
        Panel {
            Column(Modifier.padding(18.dp)) {
                Txt(r.working, 18, 600)
                Gap()
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Gap()
                Txt("Your list is saved on this phone.", 14, 400, c.muted)
            }
        }
        Gap()
    }
    if (r.error.isNotEmpty()) {
        Info("Couldn’t finish", r.error)
        Gap()
    }
    when (page) {
        Page.DATA_AND_RECOVERY -> RecoveryIndex(s, b)
        Page.LOCAL_BACKUPS -> LocalBackups(s, b, r)
        Page.EXPORT_AS_JSON -> ExportPage(r, busy)
        Page.GOOGLE_DRIVE_BACKUP -> DriveBackupPage(s, r, busy)
        Page.CONNECT_GOOGLE_DRIVE,
        Page.FIND_YOUR_BACKUPS -> DriveAccountPage(s, r, busy)
        Page.BACKUP_PASSWORD,
        Page.SAVE_BACKUP_FILE,
        Page.UNLOCK_BACKUP -> PasswordForm(s, r, busy)
        Page.BACKUP_OPTIONS -> DriveOptionsPage(r, busy)
        Page.RESTORE_A_BACKUP -> DriveCopiesPage(s, r)
        Page.REVIEW_RESTORE -> ReviewRestore(s, b, r, busy)
        else -> error("Unexpected data page")
    }
}

@Composable
private fun RecoveryIndex(s: Session, b: Book) {
    val r = s.recovery
    Section("Backups")
    Panel {
        MenuRow("Google Drive", I.ic_cloud, r.config.summary()) { s.go(Page.GOOGLE_DRIVE_BACKUP) }
        Line(52)
        MenuRow("Local backups", I.ic_archive, "Up to 7 recent copies") { s.go(Page.LOCAL_BACKUPS) }
        Line(52)
        MenuRow("Save backup file", I.ic_download, "Password protected · phone or Drive") {
            s.go(Page.SAVE_BACKUP_FILE)
        }
        Line(52)
        MenuRow("Restore from file", I.ic_upload, "Check contents before replacing") {
            r.openFile()
        }
    }
    Gap(20)
    Section("Tasks and projects")
    Panel {
        MenuRow("Export as JSON", I.ic_file_json, "Readable file without a password") {
            s.go(Page.EXPORT_AS_JSON)
        }
        Line(52)
        MenuRow("Earlier versions", I.ic_history, "Choose a task to review its edits") {
            s.go(Page.VERSION_HISTORY)
        }
        Line(52)
        MenuRow("Trash", I.ic_trash, quantity(b.removed.size) + " removed") { s.go(Page.TRASH) }
    }
    Hint("Local copies stay on this phone. Save a file elsewhere before removing the app.")
}

@Composable
private fun LocalBackups(s: Session, b: Book, r: Recovery) {
    Hint(
        "These copies stay on this phone. Tasks saves a changed list at most once every 24 hours and makes a safety copy before restoring."
    )
    val zone = s.zone
    val copies by
        produceState<List<LocalCopy>?>(null, r.refresh, b, zone) {
            value =
                withContext(Dispatchers.IO) {
                    s.store.copies().map { LocalCopy(it, it.lastModified().stamp(zone)) }
                }
        }
    val list = copies
    if (list == null) LinearProgressIndicator(Modifier.fillMaxWidth())
    else if (list.isEmpty())
        Empty("No copies yet", "Your first saved task will create a local backup.", I.ic_archive)
    else
        Panel {
            list.forEach { (f, date) ->
                MenuRow(
                    date,
                    I.ic_archive,
                    if ("before-restore" in f.name) "Before restore" else "Local backup",
                ) {
                    r.run("Checking local copy") {
                        r.preview = withContext(Dispatchers.IO) { s.store.readCopy(f) }
                        r.source = date + "  ·  On this phone"
                        s.go(Page.REVIEW_RESTORE)
                    }
                }
            }
        }
}

@Composable
private fun ExportPage(r: Recovery, busy: Boolean) {
    Banner(
        "Tasks and projects",
        "Export titles, dates, notes, checklists and labels. Use a backup to keep settings, Trash and history too.",
        I.ic_file_json,
    )
    Gap()
    Info(
        "Anyone with the file can read it",
        "Choose a private location for this export.",
        I.ic_lock,
    )
    Gap(26)
    Action("Choose where to save", enabled = !busy) { r.export() }
}

@Composable
private fun ReviewRestore(s: Session, b: Book, r: Recovery, busy: Boolean) {
    val copy = r.preview ?: return
    Hint(r.source)
    Gap(16)
    Panel {
        Compare("", "On phone", "Backup")
        listOf(
                "Open tasks" to { x: Book -> x.open.size },
                "Completed" to { x: Book -> x.finished.size },
                "Projects" to { x: Book -> x.projects.size },
                "In Trash" to { x: Book -> x.removed.size },
            )
            .forEach { (name, total) ->
                Line()
                Compare(name, total(b).toString(), total(copy).toString())
            }
    }
    Gap(22)
    Info(
        "Replace the data on this phone?",
        "This replaces tasks, projects, settings and history. Tasks saves a local copy first so you can undo the restore.",
    )
    val calendar = CalendarSettings(LocalContext.current)
    if (calendar.enabled)
        Hint(
            "Dated tasks in this backup will sync to Google Tasks for ${calendar.owner}. Disconnect Google Calendar in Settings first to keep them on this phone."
        )
    Gap(24)
    Action("Replace and restore", danger = true, enabled = !busy) {
        s.save(
            "Backup restored",
            safety = true,
            after = {
                s.resetDrafts()
                s.home()
            },
        ) {
            copy
        }
    }
    CenterLink("Cancel") { s.back() }
}

@Composable
fun Compare(label: String, a: String, b: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, 16, 500, modifier = Modifier.weight(1.5f))
        Txt(a, if (label == "") 13 else 16, 500, c.muted, Modifier.weight(1f), center = true)
        Txt(b, if (label == "") 13 else 16, 600, c.action, Modifier.weight(1f), center = true)
    }
}

@Composable
fun CenterLink(label: String, click: () -> Unit) {
    Box(Modifier.fillMaxWidth(), Alignment.Center) { Link(label, click = click) }
}

@Composable
fun Banner(title: String, body: String, icon: Int) {
    Panel {
        Column(Modifier.padding(21.dp)) {
            IconPic(icon, 35, c.action)
            Gap(17)
            Txt(title, 25, 700)
            Gap(6)
            Txt(body, 15, 400, c.muted, lh = 22)
        }
    }
}
