package dev.gaurav.tasks

import android.app.job.*
import android.content.*
import androidx.core.content.edit
import com.google.android.gms.tasks.Tasks
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString

private const val CHANGED = 6103
private const val PERIODIC = 6104
private val calendarLock = Mutex()

internal fun calendarFailure(e: Exception) =
    when (e) {
        is CalendarError -> e.message.orEmpty()
        is StaleData -> "Tasks changed during sync. Try again."
        is java.io.IOException -> "Check your connection. Tasks will try again later."
        else -> "Couldn’t connect to Google Tasks. Check Google Play services and try again."
    }

internal class CalendarSettings(context: Context) {
    private val ctx = context.applicationContext
    val prefs = ctx.getSharedPreferences("calendar", Context.MODE_PRIVATE)
    val owner
        get() = prefs.getString("owner", "").orEmpty()

    val enabled
        get() = owner.isNotBlank()

    val last
        get() = prefs.getLong("last", 0)

    val error
        get() = prefs.getString("error", "").orEmpty()

    private val jobs
        get() = ctx.getSystemService(JobScheduler::class.java)

    private fun job(id: Int) =
        JobInfo.Builder(id, ComponentName(ctx, CalendarJob::class.java))
            .setPersisted(true)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)

    fun enqueue(foreground: Boolean = false) {
        if (!enabled) return
        if (foreground && System.currentTimeMillis() - last < 120_000L) return
        if (jobs.getPendingJob(CHANGED) == null)
            jobs.schedule(job(CHANGED).setMinimumLatency(if (foreground) 0 else 8_000L).build())
    }

    suspend fun disconnect() =
        calendarLock.withLock {
            prefs.commitChecked { clear() }
            jobs.cancel(CHANGED)
            jobs.cancel(PERIODIC)
        }

    suspend fun sync(account: String, token: String? = null, connect: Boolean = false) =
        calendarLock.withLock {
            if (account.isBlank()) return@withLock
            if (connect) {
                require(!enabled && token != null)
                val periodic = job(PERIODIC).setPeriodic(TimeUnit.MINUTES.toMillis(30)).build()
                if (jobs.schedule(periodic) != JobScheduler.RESULT_SUCCESS)
                    throw CalendarError("Android couldn’t schedule Google Tasks. Try again.")
                prefs.commitChecked { clear().putString("owner", account) }
            }
            if (account != owner) return@withLock
            try {
                val access =
                    token
                        ?: Tasks.await(authorize(ctx, account, TASKS_SCOPE), 45, TimeUnit.SECONDS)
                            .accessToken
                        ?: throw CalendarError(
                            "Google Tasks needs permission. Tap Sync now to continue."
                        )
                val coroutine = currentCoroutineContext()
                val before = ctx.store.load()
                var expected = before
                val sync =
                    CalendarSync(googleTasks(access)) {
                        coroutine.ensureActive()
                        if (ctx.store.book.value != expected) throw StaleData()
                    }
                val list =
                    prefs.getString("list", null)
                        ?: sync.findList().also { prefs.commitChecked { putString("list", it) } }
                val links =
                    codec.decodeFromString<Map<String, TaskLink>>(
                        prefs.getString("links", null) ?: "{}"
                    )
                val next =
                    sync.sync(list, before, links) { changed ->
                        expected = ctx.store.change(before) { changed }
                    }
                prefs.commitChecked {
                    putString("links", codec.encodeToString(next))
                        .putLong("last", System.currentTimeMillis())
                        .remove("error")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                prefs.edit { putString("error", calendarFailure(e)) }
                throw e
            }
        }
}

class CalendarJob : JobService() {
    private val service = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val work = mutableMapOf<Int, Job>()

    override fun onStartJob(params: JobParameters): Boolean {
        val settings = CalendarSettings(this)
        val owner = settings.owner
        if (owner.isBlank()) return false
        work[params.jobId] =
            service.launch {
                val retry =
                    try {
                        withContext(Dispatchers.IO) { settings.sync(owner) }
                        false
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        e is java.io.IOException || e is StaleData
                    }
                work.remove(params.jobId)
                jobFinished(params, retry)
            }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work.remove(params.jobId)?.cancel()
        return true
    }

    override fun onDestroy() {
        service.cancel()
        super.onDestroy()
    }
}
