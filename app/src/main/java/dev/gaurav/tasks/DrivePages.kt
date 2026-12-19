package dev.gaurav.tasks

import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.gaurav.tasks.R.drawable as I
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Composable
internal fun DriveBackupPage(s: Session, r: Recovery, busy: Boolean) {
    val config = r.config
    var disconnect by remember { mutableStateOf(false) }
    // Drive settings are written outside Compose. Re-read after every completed operation.
    key(r.refresh) {
        if (!config.configured) {
            Banner(
                "Back up your tasks",
                "Save a password-protected copy in Google Drive. You can keep using Tasks offline without a Google account.",
                I.ic_cloud_upload,
            )
            Gap(24)
            Section("What’s included")
            Panel {
                MenuRow(
                    "Tasks and projects",
                    I.ic_list_check,
                    "Notes, checklists, labels and dates",
                )
                Line(52)
                MenuRow("History and settings", I.ic_history, "Done, Trash and previous versions")
            }
            Gap(12)
            Hint(
                "Tasks uses its own private folder in Drive. To move your list to another phone, restore a backup there."
            )
            Gap(28)
            Action("Connect Google Drive", enabled = !busy) { s.go(Page.CONNECT_GOOGLE_DRIVE) }
            CenterLink("Restore an existing backup") { s.go(Page.FIND_YOUR_BACKUPS) }
        } else {
            val last = config.last
            if (config.error.isNotEmpty()) {
                Info("Automatic backup", config.error)
                Gap()
            }
            Banner(
                if (last == 0L) "Ready to back up" else "Last successful backup",
                if (last == 0L) "Make your first copy on Google Drive."
                else last.stamp(s.zone) + "\nYour backup is password protected.",
                I.ic_cloud,
            )
            Gap()
            Action("Back up now", icon = I.ic_cloud_upload, enabled = !busy) {
                r.authenticate(DriveAction.BACKUP)
            }
            Gap(24)
            Panel {
                MenuRow(
                    "Restore a backup",
                    I.ic_history,
                    "Keep the seven latest successful copies",
                ) {
                    r.authenticate(DriveAction.RESTORE)
                }
                Line(52)
                MenuRow(
                    "Automatic backup",
                    I.ic_calendar_week,
                    "Daily when tasks change",
                    switch = config.automatic,
                ) {
                    r.run("Updating options") { config.setSchedule(!config.automatic, config.wifi) }
                }
                Line(52)
                MenuRow("Wi-Fi only", I.ic_wifi, "For automatic backups", switch = config.wifi) {
                    r.run("Updating options") { config.setSchedule(config.automatic, !config.wifi) }
                }
            }
            Section("Google account")
            Panel { MenuRow(config.owner, I.ic_cloud, "Password protected") }
            CenterLink("Disconnect Google Drive") { disconnect = true }
        }
        CenterLink("Save a backup file instead") { s.go(Page.SAVE_BACKUP_FILE) }
        CenterLink("Restore from file") { r.openFile() }
    }
    if (disconnect)
        AlertDialog(
            onDismissRequest = { disconnect = false },
            title = { Txt("Disconnect Google Drive?", 22, 600) },
            text = {
                Txt(
                    "Future backups will stop. Your tasks stay on this phone and existing copies stay in Drive.",
                    15,
                    400,
                )
            },
            confirmButton = {
                Link("Disconnect", c.danger) {
                    disconnect = false
                    r.run("Disconnecting") {
                        withContext(Dispatchers.IO) { driveLock.withLock { config.disconnect() } }
                        r.forget()
                        r.account = ""
                        r.copies = emptyList()
                    }
                }
            },
            dismissButton = { Link("Stay connected") { disconnect = false } },
        )
}

@Composable
internal fun DriveAccountPage(s: Session, r: Recovery, busy: Boolean) {
    val page = s.page
    Hint("Choose your Google account. Tasks will request access to its own app data in Drive.")
    Gap()
    Panel { MenuRow("Private app storage", I.ic_lock, "No access to your other Drive files") }
    Hint("Cancel at any time to keep working offline.")
    Gap(24)
    Action("Choose Google account", enabled = !busy) {
        r.authenticate(
            if (page == Page.FIND_YOUR_BACKUPS) DriveAction.RESTORE else DriveAction.CONNECT,
            "",
        )
    }
    CenterLink("Use a backup file") {
        if (page == Page.FIND_YOUR_BACKUPS) r.openFile() else s.go(Page.SAVE_BACKUP_FILE)
    }
}

@Composable
internal fun DriveOptionsPage(r: Recovery, busy: Boolean) {
    var daily by rememberSaveable { mutableStateOf(true) }
    var wifi by rememberSaveable { mutableStateOf(true) }
    Panel {
        MenuRow("Google Drive", I.ic_cloud, r.account)
        Line(52)
        MenuRow("Backup password", I.ic_lock, "Set for this account")
    }
    Gap(16)
    Section("Automatic backup")
    Panel {
        MenuRow("Back up daily", I.ic_calendar_week, "Only when tasks change", switch = daily) {
            daily = !daily
        }
        Line(52)
        MenuRow("Wi-Fi only", I.ic_wifi, "Wait for a Wi-Fi connection", switch = wifi) {
            wifi = !wifi
        }
    }
    Hint(
        "Keep the seven latest successful backups. A failed upload leaves your previous copies in place."
    )
    Gap()
    Action("Back up now", icon = I.ic_cloud_upload, enabled = !busy) { r.connect(daily, wifi) }
}

@Composable
internal fun DriveCopiesPage(s: Session, r: Recovery) {
    Hint(r.account + "  ·  Google Drive")
    if (r.copies.isEmpty())
        Empty(
            "No backups found",
            "Try another account or restore an encrypted backup file.",
            I.ic_cloud,
        )
    else
        Panel {
            r.copies.forEach { copy ->
                MenuRow(
                    Instant.parse(copy.createdTime).toEpochMilli().stamp(s.zone),
                    I.ic_history,
                    "${(copy.size.toLong()+1023)/1024} KB  ·  Password protected",
                ) {
                    r.selected = copy
                    r.authenticate(DriveAction.DOWNLOAD, r.account)
                }
            }
        }
    CenterLink("Refresh") { r.authenticate(DriveAction.RESTORE, r.account) }
    if (!r.config.configured)
        CenterLink("Choose another account") { r.authenticate(DriveAction.RESTORE, "") }
}
