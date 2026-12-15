# Changelog

## Unreleased

## Android 1.0.1

- Target Android API 37 while keeping Android 8.0 as the minimum supported version.
- Reject unknown reminder actions and malformed reminder links before opening task storage.
- Update task entry, note editing, search and backup password fields to current Compose APIs.
- Align completion timestamps with the planner clock and update Android dependencies.

### Maintenance

- Verify release builds and screen-off reminders on hosted Android emulators.
- Run CodeQL for Kotlin, Python and Actions. Group related Dependabot updates.
- Document privacy, contributions, private vulnerability reporting and release verification.

## Android 1.0.0

- Plan tasks offline with Today, Upcoming, projects, search, checklists, deadlines and recurring reminders.
- Restore prior edits, undo bulk changes and recover tasks from Trash.
- Save encrypted backups through the Android file picker or connect Google Drive for scheduled backups.
- Optionally show dated items as checkable Google Tasks in Calendar.
