# Changelog

## [Android v2.0.0 · Little Worlds](https://github.com/G-aUr-aV/Tasks/releases/tag/v2.0.0) — 2026-12-19

Android 8.0 or later. Install over the signed 1.0.1 release to keep your tasks and checklists.

### Appearance and planning

- Choose from Skyway, Christmas, Canopy, Reef, Lanterns and Dunes with separate day and night paintings, pure black, optional daily rotation and a compact view.
- Capture from the bottom of a list or an Android shortcut. Accept or undo date and project suggestions. Start from a checklist or reuse recent steps.
- Open a weekly workload view, switch to a month, focus on one task and search notes or completed work.
- Personalize projects with colors and symbols. Preview recurring dates and use quick reminder times.
- Pin a Today widget that shows counts and a quick entry button while keeping task text in the app.
- Improve tablet, landscape and large-text layouts. Add contrast checks over the art and a reduced-motion test.

### Data and compatibility

- Share a date model across screens, serialize only changed records and preserve the existing Room database, backup format and Google list name.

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
