package dev.gaurav.tasks

/** Routes are types. Changing copy can no longer break a click target or an editor. */
enum class Page(val title: String, val startId: String? = null) {
    TODAY("Today", "Today"),
    UPCOMING("Upcoming", "Upcoming"),
    SEARCH("Search", "Search"),
    MORE("More", "More"),
    ALL_TASKS("All tasks", "All tasks"),
    PLANNER("Planner"),
    FOCUS("Focus"),
    DONE("Done"),
    TRASH("Trash"),
    PROJECT("Project"),
    PROJECTS("Projects"),
    NEW_PROJECT("New project"),
    EDIT_PROJECT("Edit project"),
    ARCHIVED_PROJECTS("Archived projects"),
    TASK_DETAILS("Task details"),
    EARLIER_VERSIONS("Earlier versions"),
    REVIEW_CHANGES("Review changes"),
    SETTINGS("Settings"),
    APPEARANCE("Appearance"),
    PLANNING("Planning"),
    REMINDERS("Reminders"),
    ISSUE_LINKS("Issue links"),
    GOOGLE_CALENDAR("Google Calendar"),
    GOOGLE_DRIVE_BACKUP("Google Drive backup"),
    BACKUP_PASSWORD("Backup password"),
    BACKUP_OPTIONS("Backup options"),
    DATA_AND_RECOVERY("Data and recovery"),
    LOCAL_BACKUPS("Local backups"),
    VERSION_HISTORY("Version history"),
    SAVE_BACKUP_FILE("Save backup file"),
    EXPORT_AS_JSON("Export as JSON"),
    RESTORE_A_BACKUP("Restore a backup"),
    UNLOCK_BACKUP("Unlock backup"),
    REVIEW_RESTORE("Review restore"),
    CONNECT_GOOGLE_DRIVE("Connect Google Drive"),
    FIND_YOUR_BACKUPS("Find your backups");

    companion object {
        val tabs = listOf(TODAY, UPCOMING, SEARCH, MORE)
        val starts = tabs + ALL_TASKS

        fun start(id: String) = starts.firstOrNull { it.startId == id } ?: TODAY
    }
}

enum class Sheet(val title: String) {
    NONE(""),
    FILTER_TASKS("Filter tasks"),
    MOVE_TASKS("Move tasks"),
    CHECKLISTS("Checklists"),
    DISCARD_DRAFT("Discard draft?"),
    ARCHIVE_PROJECT("Archive project"),
    TASK_ACTIONS("Task actions"),
    ADD_STEP("Add step"),
    ALLOW_TASK_REMINDERS("Allow task reminders?"),
    CHOOSE_PROJECT("Choose project"),
    EDIT_NOTES("Edit notes"),
    PLAN_FOR("Plan for"),
    DEADLINE("Deadline"),
    PRIORITY("Priority"),
    LABELS("Labels"),
    SET_REMINDER("Set reminder"),
    REPEAT("Repeat"),
    EDIT_TITLE("Edit title"),
    ADD_DETAILS("Add details"),
    ADD_A_PROPERTY("Add a property"),
    TEXT_SIZE("Text size"),
    OPEN_ON("Open on"),
    WEEK_STARTS_ON("Week starts on"),
    SNOOZE_FOR("Snooze for"),
    TIME_ZONE("Time zone"),
}
