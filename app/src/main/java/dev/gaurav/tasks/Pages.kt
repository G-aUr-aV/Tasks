package dev.gaurav.tasks

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** Keep scrolling local to the screen. Each newly declared destination must choose a host. */
@Composable
fun PageContent(s: Session, b: Book, today: LocalDate) {
    val padding = if (s.page == Page.TODAY) 0.dp else if (compact) 12.dp else 16.dp
    Column(Modifier.fillMaxSize().padding(horizontal = padding)) {
        when (s.page) {
            Page.TODAY -> Today(s, b, today)
            Page.TASK_DETAILS -> Details(s, b)
            Page.FOCUS -> Focus(s, b)
            Page.PLANNER -> WeekPlanner(s, b, today)
            Page.ALL_TASKS -> AllTasks(s, b, today)
            Page.UPCOMING -> Upcoming(s, b, today)
            Page.SEARCH -> Search(s, b)
            Page.DONE -> Done(s, b, today)
            Page.TRASH -> Trash(s, b)
            Page.PROJECT -> ProjectPage(s, b)
            Page.PROJECTS,
            Page.ARCHIVED_PROJECTS -> ProjectDirectory(s, b, s.page == Page.ARCHIVED_PROJECTS)
            Page.MORE -> ScrollingPage { More(s, b) }
            Page.NEW_PROJECT,
            Page.EDIT_PROJECT -> ScrollingPage { ProjectEditor(s, b) }
            Page.VERSION_HISTORY -> VersionIndex(s, b)
            Page.EARLIER_VERSIONS,
            Page.REVIEW_CHANGES -> ScrollingPage { TaskHistory(s, b) }
            Page.SETTINGS,
            Page.APPEARANCE,
            Page.PLANNING,
            Page.REMINDERS,
            Page.ISSUE_LINKS -> ScrollingPage { Settings(s, b) }
            Page.GOOGLE_CALENDAR -> ScrollingPage { CalendarScreen(s, b) }
            Page.GOOGLE_DRIVE_BACKUP,
            Page.BACKUP_PASSWORD,
            Page.BACKUP_OPTIONS,
            Page.DATA_AND_RECOVERY,
            Page.LOCAL_BACKUPS,
            Page.SAVE_BACKUP_FILE,
            Page.EXPORT_AS_JSON,
            Page.RESTORE_A_BACKUP,
            Page.UNLOCK_BACKUP,
            Page.REVIEW_RESTORE,
            Page.CONNECT_GOOGLE_DRIVE,
            Page.FIND_YOUR_BACKUPS -> ScrollingPage { DataPages(s, b) }
        }
    }
}

@Composable
private fun ScrollingPage(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        content()
    }
}
