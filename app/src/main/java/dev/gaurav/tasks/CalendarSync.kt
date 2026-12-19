package dev.gaurav.tasks

import java.time.ZoneId
import kotlinx.serialization.*
import kotlinx.serialization.json.*

internal const val DAYLIGHT_LIST = "Tasks · Daylight"
internal const val TASKS_SCOPE = "https://www.googleapis.com/auth/tasks"

internal class CalendarError(message: String) : Exception(message)

internal fun Task.calendarDate(zone: ZoneId): String? =
    when {
        trash != 0L -> null
        plan.isNotEmpty() -> plan
        deadline.isNotEmpty() -> deadline
        reminder > 0 -> reminder.at(zone).toLocalDate().toString()
        else -> null
    }

// Stable across restores and lost insert responses, without exposing the local database ID.
internal fun Task.marker() = "$DAYLIGHT_LIST · " + id.toByteArray().digest("SHA-256").take(20)

private fun Task.googleTitle() = title.take(1024).dropLastWhile { it.isHighSurrogate() }

@Serializable
internal data class GoogleItem(
    val id: String,
    val title: String = "",
    val notes: String = "",
    val due: String? = null,
    val status: String = "needsAction",
    val parent: String? = null,
    val deleted: Boolean = false,
) {
    val done
        get() = status == "completed"
}

@Serializable
private data class Results(
    val items: List<GoogleItem> = emptyList(),
    val nextPageToken: String? = null,
)

@Serializable internal data class TaskLink(val id: String, val done: Boolean)

internal fun interface TasksEndpoint {
    fun request(path: String, method: String, body: JsonObject?): String
}

internal fun googleTasks(token: String) = TasksEndpoint { path, method, body ->
    googleRequest(
            token,
            "https://tasks.googleapis.com/tasks/v1$path",
            method,
            body?.toString()?.toByteArray(),
            "application/json; charset=UTF-8",
        ) { code, _ ->
            CalendarError(
                when (code) {
                    401,
                    403 -> "Google Tasks needs permission. Try Sync now or reconnect your account."
                    404 ->
                        "The Google list or task changed. Try again or reconnect to make a new list."
                    429 -> "Google Tasks is busy. Try again in a few minutes."
                    else -> "Google Tasks couldn’t finish the request ($code). Try again."
                }
            )
        }
        .decodeToString()
}

internal class CalendarSync(
    private val api: TasksEndpoint,
    private val checkActive: () -> Unit = {},
) {
    private fun call(path: String, method: String = "GET", body: JsonObject? = null): String {
        checkActive()
        return api.request(path, method, body)
    }

    private fun readAll(path: String): List<GoogleItem> = buildList {
        var page: String? = null
        do {
            val query = path + (page?.let { "&pageToken=" + encode(it) } ?: "")
            val response = remoteJson.decodeFromString<Results>(call(query))
            addAll(response.items.filterNot { it.deleted })
            page = response.nextPageToken
        } while (!page.isNullOrEmpty())
    }

    fun findList(): String {
        val path = "/users/@me/lists"
        val matches =
            readAll("$path?maxResults=100&fields=nextPageToken,items(id,title)").filter {
                it.title == DAYLIGHT_LIST
            }
        if (matches.size > 1)
            throw CalendarError(
                "Several Google lists are named $DAYLIGHT_LIST. Rename the extra lists and try again."
            )
        return matches.singleOrNull()?.id
            ?: remoteJson
                .decodeFromString<GoogleItem>(
                    call(path, "POST", buildJsonObject { put("title", DAYLIGHT_LIST) })
                )
                .id
    }

    // Pull only the checkboxes of known links. A changed local checkbox wins a conflict.
    suspend fun sync(
        listId: String,
        book: Book,
        links: Map<String, TaskLink>,
        applyChecks: suspend (Book) -> Unit,
    ): Map<String, TaskLink> {
        val path = "/lists/${encode(listId)}/tasks"
        val rows =
            readAll(
                "$path?maxResults=100&showCompleted=true&showHidden=true" +
                    "&fields=nextPageToken,items(id,title,due,status,notes,parent,deleted)"
            )
        val lookup = rows.associateBy { it.id }
        val parents = rows.mapNotNull { it.parent }.toSet()
        val markers = rows.groupBy { it.notes.lineSequence().firstOrNull() }
        fun linked(t: Task): GoogleItem? {
            links[t.id]?.let { prior ->
                lookup[prior.id]?.let {
                    return it
                }
            }
            val candidates = markers[t.marker()].orEmpty()
            if (candidates.size > 1)
                throw CalendarError(
                    "More than one Google task has the same Daylight reference. Remove the duplicate reference and try again."
                )
            return candidates.singleOrNull()
        }
        val zone = book.prefs.zoneId()
        var updated = book
        for (t in book.tasks) {
            val prior = links[t.id] ?: continue
            val row = lookup[prior.id] ?: continue
            if (
                t.calendarDate(zone) != null &&
                    prior.done == (t.done != 0L) &&
                    row.done != prior.done
            )
                updated = updated.toggle(t)
        }
        checkActive()
        if (updated != book) applyChecks(updated)

        val next = mutableMapOf<String, TaskLink>()
        for (t in updated.tasks) {
            val row = linked(t)
            val date = t.calendarDate(zone)
            if (date == null) {
                // Never delete a task with user notes or children, or one matched only by text.
                if (row != null && row.id == links[t.id]?.id) {
                    if (row.notes == t.marker() && row.id !in parents && row.parent == null)
                        call("$path/${encode(row.id)}", "DELETE")
                    else {
                        if (row.due != null)
                            call(
                                "$path/${encode(row.id)}",
                                "PATCH",
                                buildJsonObject { put("due", JsonNull) },
                            )
                        next[t.id] = TaskLink(row.id, row.done)
                    }
                }
                continue
            }
            val done = t.done != 0L
            if (row == null && done) continue // Don't backfill completion history.
            val patch = buildJsonObject {
                if (row == null) put("notes", t.marker())
                if (row?.title != t.googleTitle()) put("title", t.googleTitle())
                if (row?.due?.take(10) != date) put("due", date + "T00:00:00.000Z")
                if (row?.done != done) {
                    put("status", if (done) "completed" else "needsAction")
                    if (!done && row != null) put("completed", JsonNull)
                }
            }
            val remoteId =
                when {
                    row == null ->
                        remoteJson.decodeFromString<GoogleItem>(call(path, "POST", patch)).id
                    else -> {
                        if (patch.isNotEmpty()) call("$path/${encode(row.id)}", "PATCH", patch)
                        row.id
                    }
                }
            next[t.id] = TaskLink(remoteId, done)
        }
        return next
    }
}
