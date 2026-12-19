package dev.gaurav.tasks

import android.accounts.Account
import android.app.job.*
import android.content.*
import android.net.*
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import com.google.android.gms.auth.api.identity.*
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import java.net.*
import java.security.KeyStore
import java.security.MessageDigest
import java.time.Instant
import java.util.concurrent.TimeUnit
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.*

private const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
private const val KEY = "daylight-backup"
private const val JOB = 6102
private const val API = "https://www.googleapis.com"
private const val FILES = "/drive/v3/files"

class BackupError(val explanation: String) : Exception(explanation)

fun authorize(context: Context, account: String, scope: String = SCOPE) =
    Identity.getAuthorizationClient(context)
        .authorize(
            AuthorizationRequest.builder()
                .setAccount(Account(account, "com.google"))
                .setRequestedScopes(listOf(Scope(scope)))
                .build()
        )

private object DeviceKey {
    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    fun forget() = keyStore().deleteEntry(KEY)

    fun wrap(password: CharArray, account: String): String {
        val key =
            keyStore().getKey(KEY, null) as? SecretKey
                ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
                    init(
                        KeyGenParameterSpec.Builder(
                                KEY,
                                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                            )
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .setKeySize(256)
                            .build()
                    )
                    generateKey()
                }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(account.toByteArray())
        return Base64.encodeToString(
            cipher.iv + cipher.doFinal(password.concatToString().toByteArray()),
            Base64.NO_WRAP,
        )
    }

    fun unwrap(value: String, account: String): CharArray {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            keyStore().getKey(KEY, null),
            GCMParameterSpec(128, bytes, 0, 12),
        )
        cipher.updateAAD(account.toByteArray())
        return cipher.doFinal(bytes, 12, bytes.size - 12).decodeToString().toCharArray()
    }
}

class DriveSettings(val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("drive", Context.MODE_PRIVATE)
    val owner
        get() = prefs.getString("owner", "").orEmpty()

    val automatic
        get() = prefs.getBoolean("automatic", false)

    val wifi
        get() = prefs.getBoolean("wifi", true)

    val last
        get() = prefs.getLong("last", 0)

    val lastHash
        get() = prefs.getString("hash", "")

    val error
        get() = prefs.getString("error", "").orEmpty()

    val configured
        get() = prefs.contains("wrapped")

    fun summary() =
        when {
            !configured -> "Off  ·  No automatic backup"
            error != "" -> "Needs attention"
            automatic -> "Daily when tasks change"
            else -> "Manual backups"
        }

    fun password() = DeviceKey.unwrap(prefs.getString("wrapped", "").orEmpty(), owner)

    fun connect(account: String, password: CharArray, auto: Boolean, wifiOnly: Boolean) {
        val secret = DeviceKey.wrap(password, account)
        prefs.commitChecked { clear().putString("owner", account).putString("wrapped", secret) }
        setSchedule(auto, wifiOnly)
    }

    fun saved(hash: String, at: Long) {
        prefs.edit { putLong("last", at).putString("hash", hash).remove("error") }
    }

    fun failed(error: String) {
        prefs.edit { putString("error", error) }
    }

    fun disconnect() {
        ctx.getSystemService(JobScheduler::class.java).cancel(JOB)
        prefs.commitChecked { clear() }
        DeviceKey.forget()
    }

    fun setSchedule(auto: Boolean, onlyWifi: Boolean) {
        val jobs = ctx.getSystemService(JobScheduler::class.java)
        if (!auto) jobs.cancel(JOB)
        else {
            require(configured)
            val job =
                JobInfo.Builder(JOB, ComponentName(ctx, BackupJob::class.java))
                    .setRequiredNetworkType(
                        if (onlyWifi) JobInfo.NETWORK_TYPE_UNMETERED else JobInfo.NETWORK_TYPE_ANY
                    )
                    .setPeriodic(TimeUnit.DAYS.toMillis(1))
                    .setPersisted(true)
                    .build()
            if (jobs.schedule(job) != JobScheduler.RESULT_SUCCESS)
                throw BackupError("Android couldn’t schedule automatic backup.")
        }
        prefs.edit { putBoolean("automatic", auto).putBoolean("wifi", onlyWifi) }
    }
}

@Serializable
data class RemoteCopy(
    val id: String,
    val name: String,
    val createdTime: String,
    val size: String,
    val md5Checksum: String = "",
)

@Serializable
private data class DriveList(
    val files: List<RemoteCopy> = emptyList(),
    val nextPageToken: String? = null,
)

interface DriveFiles {
    fun list(): List<RemoteCopy>

    fun upload(data: ByteArray): RemoteCopy

    fun download(id: String): ByteArray

    fun delete(id: String)
}

internal val remoteJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

internal fun ByteArray.digest(algorithm: String) =
    MessageDigest.getInstance(algorithm).digest(this).joinToString("") { "%02x".format(it) }

private val namePattern = Regex("""Tasks-[0-9]+-[a-f0-9-]{36}\.daylight""")

internal fun encode(s: String) = URLEncoder.encode(s, "UTF-8")

internal fun googleRequest(
    token: String,
    url: String,
    method: String,
    body: ByteArray?,
    type: String,
    failure: (Int, String) -> Exception,
): ByteArray {
    val conn = URL(url).openConnection() as HttpURLConnection
    try {
        conn.connectTimeout = 20_000
        conn.readTimeout = 60_000
        conn.instanceFollowRedirects = false
        try {
            conn.requestMethod = method
        } catch (e: ProtocolException) {
            if (method != "PATCH") throw e
            conn.requestMethod = "POST"
            conn.setRequestProperty("X-HTTP-Method-Override", "PATCH")
        }
        conn.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) {
            conn.doOutput = true
            conn.setFixedLengthStreamingMode(body.size)
            conn.setRequestProperty("Content-Type", type)
            conn.outputStream.use { it.write(body) }
        }
        val status = conn.responseCode
        if (status !in 200..299) {
            val error =
                runCatching { conn.errorStream?.readBounded(65536)?.decodeToString() }
                    .getOrNull()
                    .orEmpty()
            throw failure(status, error)
        }
        return if (status == 204) byteArrayOf() else conn.inputStream.readBounded()
    } finally {
        conn.disconnect()
    }
}

class GoogleDrive(private val token: String) : DriveFiles {
    private val fields = "id,name,createdTime,size,md5Checksum"

    private fun request(
        path: String,
        method: String = "GET",
        body: ByteArray? = null,
        type: String = "",
    ): ByteArray =
        googleRequest(token, API + path, method, body, type) { status, error ->
            BackupError(
                when {
                    "storageQuotaExceeded" in error || status == 507 ->
                        "Google Drive is full. Free up space or save a backup file."
                    status == 401 || status == 403 ->
                        "Drive access is unavailable. Reconnect your Google account and try again."
                    status == 404 -> "This copy is no longer available. Refresh your backups."
                    else -> "Drive couldn’t finish the request ($status). Please try again."
                }
            )
        }

    override fun list(): List<RemoteCopy> {
        val result = mutableListOf<RemoteCopy>()
        var page: String? = null
        do {
            val query =
                "?spaces=appDataFolder&orderBy=createdTime%20desc&pageSize=100&fields=nextPageToken,files($fields)" +
                    "&q=" +
                    encode("trashed = false and name contains 'Tasks-'") +
                    (page?.let { "&pageToken=" + encode(it) } ?: "")
            val response =
                remoteJson.decodeFromString<DriveList>(request(FILES + query).decodeToString())
            result.addAll(response.files.filter { namePattern.matches(it.name) })
            page = response.nextPageToken
        } while (page != null)
        return result
    }

    override fun upload(data: ByteArray): RemoteCopy {
        val sep = "Daylight-" + uid()
        val meta =
            """{"name":"Tasks-${System.currentTimeMillis()}-${uid()}.daylight","parents":["appDataFolder"]}"""
        val prefix =
            "--$sep\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$sep\r\nContent-Type: application/octet-stream\r\n\r\n"
        val payload = prefix.toByteArray() + data + "\r\n--$sep--\r\n".toByteArray()
        return remoteJson.decodeFromString(
            request(
                    "/upload$FILES?uploadType=multipart&fields=$fields",
                    "POST",
                    payload,
                    "multipart/related; boundary=$sep",
                )
                .decodeToString()
        )
    }

    override fun download(id: String) = request("$FILES/${encode(id)}?alt=media")

    override fun delete(id: String) {
        request("$FILES/${encode(id)}", "DELETE")
    }
}

// The checksum only checks transport integrity. AES-GCM authenticates the backup itself.
fun rotate(files: DriveFiles, data: ByteArray): RemoteCopy {
    val copy = files.upload(data)
    if (copy.size.toLongOrNull() != data.size.toLong() || copy.md5Checksum != data.digest("MD5"))
        throw BackupError("Drive could not verify the upload. Earlier copies were kept.")
    val listed = files.list()
    if (listed.any { it.id == copy.id }) {
        listed.filterNot { it.id == copy.id }.drop(6).forEach { files.delete(it.id) }
    }
    return copy
}

val driveLock = Mutex()

suspend fun uploadBook(
    settings: DriveSettings,
    account: String,
    api: DriveFiles,
    book: Book,
    auto: Boolean = false,
) =
    driveLock.withLock {
        if (!settings.configured || settings.owner != account || (auto && !settings.automatic))
            return@withLock
        val hash = codec.encodeToString(book).toByteArray().digest("SHA-256")
        if (auto && hash == settings.lastHash) return@withLock
        val password = settings.password()
        val bytes =
            try {
                Archive.seal(book, password)
            } finally {
                password.fill(0.toChar())
            }
        currentCoroutineContext().ensureActive()
        val copy = rotate(api, bytes)
        settings.saved(hash, Instant.parse(copy.createdTime).toEpochMilli())
    }

fun backupFailure(e: Throwable): String =
    when (e) {
        is BackupError -> e.explanation
        is java.io.IOException -> "Check your connection and available storage, then try again."
        is java.security.GeneralSecurityException -> "Set your backup password again on this phone."
        else -> "Couldn’t finish the backup. Your phone’s list hasn’t changed."
    }

class BackupJob : JobService() {
    private var job: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val settings = DriveSettings(this)
        if (!settings.configured || !settings.automatic) return false
        job =
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    if (settings.wifi) {
                        val cm = getSystemService(ConnectivityManager::class.java)
                        if (
                            cm.getNetworkCapabilities(cm.activeNetwork)
                                ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) != true
                        )
                            throw BackupError("Waiting for Wi-Fi")
                    }
                    val owner = settings.owner
                    val result =
                        Tasks.await(authorize(applicationContext, owner), 45, TimeUnit.SECONDS)
                    val token =
                        result.accessToken
                            ?: throw BackupError("Reconnect Google Drive to resume backups.")
                    uploadBook(settings, owner, GoogleDrive(token), store.load(), true)
                    jobFinished(params, false)
                } catch (e: Exception) {
                    if (isActive && settings.configured) {
                        settings.failed(backupFailure(e))
                        jobFinished(params, true)
                    }
                }
            }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        job?.cancel()
        return true
    }
}
