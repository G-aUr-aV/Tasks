package dev.gaurav.tasks

import android.app.Application
import android.content.Context
import androidx.room.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

// One row per task, project or revision. Only changed rows are rewritten.
@Entity(tableName="records")
data class Record(@PrimaryKey val key: String, val body: String)

@Dao interface Records {
    @Query("SELECT * FROM records ORDER BY rowid") fun load(): List<Record>
    @Insert(onConflict=OnConflictStrategy.REPLACE) fun write(records: List<Record>)
    @Query("DELETE FROM records WHERE `key` = :key") fun remove(key: String)
}
@Database(entities=[Record::class], version=1, exportSchema=true)
abstract class DatabaseFile : RoomDatabase() { abstract fun records(): Records }

private fun Book.rows() = buildMap {
    put("prefs",codec.encodeToString(prefs))
    tasks.forEach { put("t:"+it.id,codec.encodeToString(it)) }
    projects.forEach { put("p:"+it.id,codec.encodeToString(it)) }
    versions.groupBy { it.task.id }.forEach { (id, edits) ->
        edits.forEachIndexed { i,v -> put("v:$id:$i",codec.encodeToString(v)) }
    }
}
private fun List<Record>.book() = Book(
    prefs=firstOrNull { it.key=="prefs" }?.let { codec.decodeFromString<Preferences>(it.body) } ?: Preferences(),
    projects=filter { it.key.startsWith("p:") }.map { codec.decodeFromString<Project>(it.body) },
    tasks=filter { it.key.startsWith("t:") }.map { codec.decodeFromString<Task>(it.body) }.sortedByDescending { it.created },
    versions=filter { it.key.startsWith("v:") }.sortedBy { it.key.substringAfterLast(':').toInt() }
        .map { codec.decodeFromString<Version>(it.body) }
).validate()

class TasksApp: Application() {
    val store by lazy { Store(this) }
}
val Context.store get() = (applicationContext as TasksApp).store

class Store(private val context: Context) {
    private val db = Room.databaseBuilder(context, DatabaseFile::class.java, "daylight.db").build()
    private val lock = Mutex()
    private val _book = MutableStateFlow<Book?>(null)
    val book = _book.asStateFlow()
    private val folder get() = File(context.noBackupFilesDir,"versions")
    fun copies() = folder.listFiles()?.filter { it.extension=="gz" }?.sortedByDescending { it.name }.orEmpty()

    suspend fun load(): Book = withContext(Dispatchers.IO) {
        lock.withLock { _book.value ?: db.records().load().book().also { _book.value=it } }
    }

    private fun snapshot(book: Book, safety: Boolean) {
        if (!safety && (book==Book() || copies().firstOrNull()?.lastModified()?.let {
                System.currentTimeMillis()-it < 86_400_000L } == true)) return
        folder.mkdirs()
        val name = System.currentTimeMillis().toString()+if(safety) "-before-restore" else ""
        val file = File(folder,"pending")
        GZIPOutputStream(file.outputStream()).bufferedWriter().use { it.write(codec.encodeToString(book)) }
        check(file.renameTo(File(folder,"$name.gz")))
        copies().drop(7).forEach { it.delete() }
    }

    fun readCopy(file: File): Book = GZIPInputStream(file.inputStream()).bufferedReader().use {
        codec.decodeFromString<Book>(it.readText()).validate()
    }

    suspend fun change(expected: Book? = null, safety: Boolean = false, transform: (Book)->Book): Book =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val before = _book.value ?: db.records().load().book()
                if (expected!=null && before!=expected) throw StaleData()
                val after = transform(before).validate()
                if (before!=after) {
                    // Appearance changes never have to encode a user's entire history.
                    val prefsOnly = before.copy(prefs = after.prefs) == after
                    val old = if (prefsOnly) emptyMap() else before.rows()
                    val new = if (prefsOnly) mapOf("prefs" to codec.encodeToString(after.prefs)) else after.rows()
                    if (safety) snapshot(before,true)
                    db.runInTransaction {
                        (old.keys-new.keys).forEach { db.records().remove(it) }
                        db.records().write(new.filter { old[it.key]!=it.value }.map { Record(it.key,it.value) })
                    }
                    _book.value=after
                    if (before.tasks != after.tasks || before.prefs != after.prefs) {
                        runCatching { TodayWidget.refresh(context) }
                    }
                    if (!prefsOnly || before.prefs.notifications != after.prefs.notifications)
                        runCatching { Alerts.update(context,before,after) }
                    if(before.tasks!=after.tasks || before.prefs.zone!=after.prefs.zone)
                        runCatching { CalendarSettings(context).enqueue() }
                    if (!safety) runCatching { snapshot(after,false) }
                } else _book.value=before
                after
            }
        }
}
class StaleData: Exception()

