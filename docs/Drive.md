# Google connections

- [Google Cloud project](https://console.cloud.google.com/home/dashboard?project=tasks-daylight) — Tasks Daylight (`tasks-daylight`)
- [Google Drive API](https://console.cloud.google.com/apis/api/drive.googleapis.com/metrics?project=tasks-daylight) — enabled
- [Google Tasks API](https://console.cloud.google.com/apis/api/tasks.googleapis.com/metrics?project=tasks-daylight) — enabled
- Android application ID — `dev.gaurav.tasks`
- Release certificate SHA-1 — `8E:48:04:B4:9C:3C:F2:F9:E9:4E:83:88:0D:9B:98:AB:65:0B:AE:B3`
- Drive scope — `https://www.googleapis.com/auth/drive.appdata`
- Google Tasks scope — `https://www.googleapis.com/auth/tasks`

As of 14 December 2026, the [Google Auth Platform](https://console.cloud.google.com/auth/overview?project=tasks-daylight) project has a personal Android client registered to the package and certificate above. It remains in external Testing mode with one test user. On 15 December 2026, Google confirmed that it saved both scopes above. Reloading [Data access](https://console.cloud.google.com/auth/scopes?project=tasks-daylight) confirmed Drive app data and Google Tasks were the only entries. Personal authorization still happens on the phone. Google may require renewed consent. The debug key is separate. Keep the release key private and backed up for future updates.

## Private Drive backup

The [Android authorization flow](https://developer.android.com/identity/authorization) is separate from local use. The app obtains a token as needed for its [private app data folder](https://developers.google.com/workspace/drive/api/guides/appdata), uploads encrypted files, compares the byte count and server checksum, and prunes older successful copies. The account and password are excluded from the archive. The encryption password cannot be reset by Google.

The file picker route is independent. Under More → Settings → Data and recovery → Save backup file, choose a password and a location. If the Google Drive provider appears in Android’s picker, select it to store a regular encrypted file you can see in Drive. Restore these files through Restore from file. Files saved this way are separate from automatic backups and you control their retention.

## Tasks in Google Calendar

[Google Calendar displays dated Google Tasks](https://support.google.com/calendar/answer/9901136?hl=en). The [Tasks API](https://developers.google.com/workspace/tasks/reference/rest/v1/tasks) accepts a scheduled date and discards its time component. Android handles timed reminders. Clearing only a plan will leave the item scheduled if a deadline or reminder remains. An entirely undated item stays on the phone.

The [write permission](https://developers.google.com/workspace/tasks/auth) covers all Google Tasks. The app reads list names and IDs to find Tasks · Daylight, then reads task rows only in that list. It skips unrelated rows. If two lists have that name, rename the extra one. A matching code in the Google notes enables recovery after an interrupted insert or a restore. The phone also stores the Google IDs and prior checkbox states privately, outside the backup.

- Use the phone to edit titles and dates. Google title edits can be replaced by the phone version. The Google title is limited to 1,024 characters. Deleting a Google copy directly may cause an open task to be added again. Keep the matching code and list in place to ensure reconnection.
- A change to a linked checkbox in Google comes back to the phone when the phone checkbox still matches its previous state. Phone changes take precedence. A recurring task creates the next occurrence on completion. Completed history from before linking stays local.
- Moving a linked task to Trash or clearing all dates removes its managed Google copy. Additional Google notes or subtasks cause only the scheduled date to be cleared. Restoring a backup never deletes Google rows just because they are absent from the backup. Restored dated tasks are eligible to sync if the phone is still connected.
- Sync requires a network. Android may delay background jobs. The app requests a check every 30 minutes, on local changes, and on return after two minutes. The signed app can also sync on demand. Disconnect stops future jobs and forgets the local links. Revoke Google's grants from your account connections if needed.
