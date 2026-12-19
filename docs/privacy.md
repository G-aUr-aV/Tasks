# Privacy and permissions

Tasks works offline. A new installation starts with an empty list. Drive backup and Calendar sharing each require a separate opt-in.

## On the phone

Tasks, notes, checklists, projects, trash and history are stored in app-private storage. Local snapshots live there too. Android automatic app backup is disabled. Uninstalling removes that local data. Before uninstalling, save an encrypted copy elsewhere and verify that it opens.

Reminder notifications can show a task title, project and time. Android controls what appears on a locked screen. Use system notification settings to limit previews. Copying a title puts it on the system clipboard.

### Launcher and drafts

Pinning Today lets the Android launcher display the date, completed and total counts, and the current scene. The widget opens Today or focuses quick entry. It receives no task title, task ID or note. Removing the widget leaves the list intact.

Date and project suggestions run locally on the words in the editor. An unsaved draft stays in memory while navigating or rotating the screen. Save it before force-stopping the app. Device keyboards and clipboard history have their own settings.

## What leaves the phone

| Action | Data and destination |
| --- | --- |
| Save an encrypted backup | The selected document provider receives a password-protected `.daylight` archive including history, settings and trash. |
| Export JSON | The chosen provider receives readable task data. Keep this file private. |
| Connect Drive backup | Encrypted archives go to the app’s private Drive folder. The app uses Android Keystore to protect the saved backup password. Keep a separate copy of the password for recovery. |
| Connect Google Tasks | Google receives scheduled task titles, dates, completion states and a matching identifier. Notes, checklists and project details stay local. Google Calendar displays the dated tasks in the Tasks layer. |

Disconnecting stops the corresponding integration. Existing remote copies can remain. To remove them, manage the backups or Google tasks separately. Revoke access in your Google Account connections. See [Google connections](Drive.md) for scopes and [recovery checks](Verification.md) for restore behavior.

## Android permissions

- Internet and network state support Google connections and network constraints for scheduled backups.
- Notifications allow reminder alerts. Boot completion lets Android restore reminder schedules after restart.
- The system file picker grants access to selected files. Tasks does not request broad storage, contacts or Android Calendar permissions.

[Report a security concern privately](../.github/SECURITY.md).
