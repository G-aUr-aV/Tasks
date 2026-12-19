package dev.gaurav.tasks

import android.app.Application
import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Tasks
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement

enum class DriveAction {
    CONNECT,
    BACKUP,
    RESTORE,
    DOWNLOAD,
}

class Recovery(val s: Session) {
    val context = s.getApplication<Application>()
    val config = DriveSettings(context)
    var working by mutableStateOf("")
    var error by mutableStateOf("")
    var account by mutableStateOf("")
    var command: DriveAction? = null
        private set

    var secret: CharArray? = null
    var pendingFile: ByteArray? = null
    var preview by mutableStateOf<Book?>(null)
    var source by mutableStateOf("")
    var selected: RemoteCopy? = null
    var copies by mutableStateOf<List<RemoteCopy>>(emptyList())
    var refresh by mutableIntStateOf(0)
    var chooseAccount: () -> Unit = {}
    var resolve: (IntentSenderRequest) -> Unit = {}
    var saveAs: (String) -> Unit = {}
    var exportAs: (String) -> Unit = {}
    var openFile: () -> Unit = {}

    fun forget() {
        secret?.fill(0.toChar())
        secret = null
        pendingFile = null
        preview = null
        selected = null
    }

    fun run(label: String, block: suspend () -> Unit) {
        if (working.isNotEmpty()) return
        working = label
        error = ""
        s.viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = backupFailure(e)
                if (s.page !in dataRoutes) s.notice = Notice(error)
            } finally {
                working = ""
                refresh++
            }
        }
    }

    fun authenticate(action: DriveAction, owner: String = config.owner) {
        if (working.isNotEmpty()) return
        command = action
        error = ""
        if (owner.isEmpty()) {
            runCatching { chooseAccount() }
                .onFailure { error = "Google accounts are unavailable. Use a backup file instead." }
            return
        }
        account = owner
        run("Connecting to Google Drive") {
            val auth =
                try {
                    withContext(Dispatchers.IO) {
                        Tasks.await(authorize(context, owner), 45, TimeUnit.SECONDS)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    throw BackupError(
                        "Couldn’t connect to Drive. Check Google Play services, your account and the network. You can also use a backup file."
                    )
                }
            if (auth.hasResolution()) {
                resolve(IntentSenderRequest.Builder(requireNotNull(auth.pendingIntent)).build())
            } else authorized(auth.accessToken)
        }
    }

    suspend fun authorized(token: String?) {
        if (token == null)
            throw BackupError(
                "Drive access wasn’t granted. You can try again or use a backup file."
            )
        val api = GoogleDrive(token)
        when (command ?: throw BackupError("That request expired. Please try again.")) {
            DriveAction.CONNECT -> s.go(Page.BACKUP_PASSWORD)
            DriveAction.BACKUP -> {
                working = "Saving to Google Drive"
                val current = s.book
                withContext(Dispatchers.IO) { uploadBook(config, account, api, current) }
                error = ""
                s.notice = Notice("Backup complete")
            }
            DriveAction.RESTORE -> {
                working = "Finding your backups"
                copies = withContext(Dispatchers.IO) { api.list() }
                if (s.page != Page.RESTORE_A_BACKUP) s.go(Page.RESTORE_A_BACKUP)
            }
            DriveAction.DOWNLOAD -> {
                val copy = checkNotNull(selected)
                working = "Downloading backup"
                pendingFile = withContext(Dispatchers.IO) { api.download(copy.id) }
                source =
                    Instant.parse(copy.createdTime).toEpochMilli().stamp(s.zone) +
                        "  ·  Google Drive"
                s.go(Page.UNLOCK_BACKUP)
            }
        }
    }

    fun write(uri: Uri?, plain: Boolean) {
        if (uri == null) {
            pendingFile = null
            return
        }
        val bytes = pendingFile ?: return
        pendingFile = null
        run("Saving file") {
            withContext(Dispatchers.IO) {
                checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use {
                    it.write(bytes)
                }
            }
            s.back()
            s.notice = Notice(if (plain) "Export saved" else "Backup file saved")
        }
    }

    fun read(uri: Uri?) {
        if (uri == null) return
        run("Reading file") {
            pendingFile =
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openInputStream(uri)).readBounded()
                }
            source = "Tasks backup file"
            s.go(Page.UNLOCK_BACKUP)
        }
    }

    fun unlock(password: CharArray) {
        run("Checking backup") {
            try {
                val bytes = checkNotNull(pendingFile)
                preview = withContext(Dispatchers.Default) { Archive.open(bytes, password) }
                s.go(Page.REVIEW_RESTORE)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error =
                    "The password didn’t match or the file is damaged. Nothing on this phone has changed."
            } finally {
                password.fill(0.toChar())
            }
        }
    }

    fun export() {
        val b = s.book
        run("Preparing export") {
            pendingFile =
                withContext(Dispatchers.Default) {
                    buildJsonObject {
                            put(
                                "tasks",
                                codec.encodeToJsonElement(b.tasks.filter { it.trash == 0L }),
                            )
                            put("projects", codec.encodeToJsonElement(b.projects))
                        }
                        .toString()
                        .toByteArray()
                }
            exportAs("Tasks-${s.day}.json")
        }
    }

    fun connect(auto: Boolean, wifi: Boolean) {
        val password = secret ?: return
        run("Protecting your backup") {
            withContext(Dispatchers.IO) {
                driveLock.withLock { config.connect(account, password, auto, wifi) }
            }
            forget()
            s.pages =
                s.pages
                    .takeWhile { it != Page.CONNECT_GOOGLE_DRIVE }
                    .ifEmpty { listOf(Page.GOOGLE_DRIVE_BACKUP) }
            working = "Connecting to Google Drive"
            val auth =
                withContext(Dispatchers.IO) {
                    Tasks.await(authorize(context, account), 45, TimeUnit.SECONDS)
                }
            command = DriveAction.BACKUP
            if (auth.hasResolution())
                resolve(IntentSenderRequest.Builder(requireNotNull(auth.pendingIntent)).build())
            else authorized(auth.accessToken)
        }
    }
}

val dataRoutes =
    setOf(
        Page.GOOGLE_DRIVE_BACKUP,
        Page.BACKUP_PASSWORD,
        Page.BACKUP_OPTIONS,
        Page.DATA_AND_RECOVERY,
        Page.LOCAL_BACKUPS,
        Page.VERSION_HISTORY,
        Page.SAVE_BACKUP_FILE,
        Page.EXPORT_AS_JSON,
        Page.RESTORE_A_BACKUP,
        Page.UNLOCK_BACKUP,
        Page.REVIEW_RESTORE,
        Page.CONNECT_GOOGLE_DRIVE,
        Page.FIND_YOUR_BACKUPS,
    )
