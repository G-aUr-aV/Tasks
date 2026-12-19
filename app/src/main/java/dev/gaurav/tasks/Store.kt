package dev.gaurav.tasks

import android.app.Application
import android.content.Context
import androidx.room.*
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString

// One row per task, project or revision. Only changed rows are rewritten.
@Entity(tableName = "records") data class Record(@PrimaryKey val key: String, val body: String)

@Dao
interface Records {
    @Query("SELECT * FROM records ORDER BY rowid") fun load(): List<Record>

    @Insert(onConflict = OnConflictStrategy.REPLACE) fun write(records: List<Record>)

    @Query("DELETE FROM records WHERE `key` = :key") fun remove(key: String)
}

@Database(entities = [Record::class], version = 1, exportSchema = true)
abstract class DatabaseFile : RoomDatabase() {
    abstract fun records(): Records
}

private fun List<Record>.book() =
    Book(
            prefs =
                firstOrNull { it.key == "prefs" }
                    ?.let { codec.decodeFromString<Preferences>(it.body) } ?: Preferences(),
            projects =
                filter { it.key.startsWith("p:") }.map { codec.decodeFromString<Project>(it.body) },
            tasks =
                filter { it.key.startsWith("t:") }
                    .map { codec.decodeFromString<Task>(it.body) }
                    .sortedByDescending { it.created },
            versions =
                filter { it.key.startsWith("v:") }
                    .sortedBy { it.key.substringAfterLast(':').toInt() }
                    .map { codec.decodeFromString<Version>(it.body) },
        )
        .validate()

class TasksApp : Application() {
    val store by lazy { Store(this) }
}

val Context.store
    get() = (applicationContext as TasksApp).store

class Store(private val context: Context) {
    private val db = Room.databaseBuilder(context, DatabaseFile::class.java, "daylight.db").build()
    private val lock = Mutex()
    private val _book = MutableStateFlow<Book?>(null)
    val book = _book.asStateFlow()
    private val folder
        get() = File(context.noBackupFilesDir, "versions")

    fun copies() =
        folder
            .listFiles()
            ?.filter { it.extension == "gz" }
            ?.sortedByDescending { it.name }
            .orEmpty()

    suspend fun load(): Book =
        withContext(Dispatchers.IO) {
            lock.withLock { _book.value ?: db.records().load().book().also { _book.value = it } }
        }

    private fun snapshot(book: Book, safety: Boolean) {
        if (
            !safety &&
                (book == Book() ||
                    copies().firstOrNull()?.lastModified()?.let {
                        System.currentTimeMillis() - it < 86_400_000L
                    } == true)
        )
            return
        folder.mkdirs()
        val name = System.currentTimeMillis().toString() + if (safety) "-before-restore" else ""
        val file = File(folder, "pending")
        GZIPOutputStream(file.outputStream()).bufferedWriter().use {
            it.write(codec.encodeToString(book))
        }
        check(file.renameTo(File(folder, "$name.gz")))
        copies().drop(7).forEach { it.delete() }
    }

    fun readCopy(file: File): Book =
        GZIPInputStream(file.inputStream()).bufferedReader().use {
            codec.decodeFromString<Book>(it.readText()).validate()
        }

    suspend fun change(
        expected: Book? = null,
        safety: Boolean = false,
        transform: (Book) -> Book,
    ): Book =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val before = _book.value ?: db.records().load().book()
                if (expected != null && before != expected) throw StaleData()
                val after = transform(before).validateChangesFrom(before)
                if (before != after) {
                    val delta = RecordChanges(before, after)
                    if (safety) snapshot(before, true)
                    db.runInTransaction {
                        val records = db.records()
                        delta.removals.forEach(records::remove)
                        if (delta.writes.isNotEmpty()) records.write(delta.writes)
                    }
                    _book.value = after
                    if (before.tasks != after.tasks || before.prefs != after.prefs) {
                        runCatching { TodayWidget.refresh(context) }
                    }
                    if (
                        before.tasks != after.tasks ||
                            before.prefs.notifications != after.prefs.notifications
                    )
                        runCatching { Alerts.update(context, before, after) }
                    if (before.tasks != after.tasks || before.prefs.zone != after.prefs.zone)
                        runCatching { CalendarSettings(context).enqueue() }
                    if (!safety) runCatching { snapshot(after, false) }
                } else _book.value = before
                after
            }
        }
}

class StaleData : Exception()
