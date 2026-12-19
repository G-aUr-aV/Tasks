package dev.gaurav.tasks

import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class CalendarTest {
    private val item =
        Task(
            title = "Pay bill",
            plan = "2026-12-14",
            deadline = "2026-12-16",
            notes = "Private details",
            labels = listOf("Bank"),
        )
    private var book = Book(tasks = listOf(item))
    private var links = emptyMap<String, TaskLink>()
    private var rows = mutableMapOf<String, GoogleItem>()
    private var writes = 0
    private var dropReply = false
    private var stale = false
    private val sync =
        CalendarSync(
            TasksEndpoint { path, method, body ->
                require(path.startsWith("/lists/ours/tasks"))
                val id = path.substringAfterLast('/')
                if (method != "GET") writes++
                when (method) {
                    "GET" -> {
                        require("showHidden=true" in path && "showCompleted=true" in path)
                        buildJsonObject {
                                put("items", codec.encodeToJsonElement(rows.values.toList()))
                            }
                            .toString()
                    }
                    "DELETE" -> {
                        rows.remove(id)
                        ""
                    }
                    "POST",
                    "PATCH" -> {
                        val key = if (method == "POST") uid() else id
                        val fields =
                            rows[key]?.let { codec.encodeToJsonElement(it).jsonObject }
                                ?: emptyMap()
                        val row =
                            remoteJson.decodeFromJsonElement<GoogleItem>(
                                JsonObject(fields + body!! + ("id" to JsonPrimitive(key)))
                            )
                        rows[key] = row
                        if (dropReply) throw IOException()
                        codec.encodeToString(row)
                    }
                    else -> error(method)
                }
            }
        )

    private fun runSync() {
        runBlocking {
            links =
                sync.sync("ours", book, links) {
                    if (stale) throw StaleData()
                    book = it
                }
        }
    }

    @Test
    fun onlyOpenDatedItemsAndNoPrivateNotes() {
        book =
            book
                .put(Task(title = "No date"))
                .put(Task(title = "Old", plan = item.plan, done = 1))
                .put(Task(title = "Removed", plan = item.plan, trash = 1))
        runSync()
        val google = rows.values.single()
        assertEquals(item.title, google.title)
        assertEquals("2026-12-14T00:00:00.000Z", google.due)
        assertEquals(item.marker(), google.notes)
        assertFalse(google.notes.contains("Private"))
        assertFalse(google.notes.contains(item.id))
        runSync()
        assertEquals(1, writes)
    }

    @Test
    fun rescheduleFallbackAndTimezone() {
        book = book.copy(prefs = Preferences(zone = "Asia/Kolkata"))
        runSync()
        book = book.put(item.copy(plan = "", title = "Updated"))
        runSync()
        assertEquals("Updated", rows.values.single().title)
        assertEquals("2026-12-16T00:00:00.000Z", rows.values.single().due)
        book =
            book.put(
                item.copy(
                    plan = "",
                    deadline = "",
                    reminder = Instant.parse("2026-12-17T20:00:00Z").toEpochMilli(),
                )
            )
        runSync()
        assertEquals("2026-12-18T00:00:00.000Z", rows.values.single().due)
    }

    @Test
    fun lostInsertResponseAndRestoreReconcileWithoutDuplicates() {
        dropReply = true
        assertThrows(IOException::class.java) { runSync() }
        dropReply = false
        runSync()
        assertEquals(1, writes)
        links = emptyMap()
        book = codec.decodeFromString<Book>(codec.encodeToString(book))
        runSync()
        assertEquals(rows.keys.single(), links.getValue(item.id).id)
        assertEquals(1, writes)
    }

    @Test
    fun localCompleteAndReopenThenGoogleCompleteAndReopen() {
        runSync()
        val key = rows.keys.single()
        book = book.toggle(item)
        runSync()
        assertTrue(rows.getValue(key).done)
        book = book.toggle(book.finished.single())
        runSync()
        assertFalse(rows.getValue(key).done)
        rows[key] = rows.getValue(key).copy(status = "completed")
        runSync()
        assertEquals(item.id, book.finished.single().id)
        rows[key] = rows.getValue(key).copy(status = "needsAction")
        runSync()
        assertEquals(item.id, book.open.single().id)
        assertEquals(3, writes)
    }

    @Test
    fun staleGoogleCheckCannotOverwritePhoneAndRepeatAppearsOnce() {
        book = book.put(item.copy(repeat = "Daily"))
        runSync()
        val key = rows.keys.single()
        rows[key] = rows.getValue(key).copy(status = "completed")
        stale = true
        assertThrows(StaleData::class.java) { runSync() }
        assertEquals(1, book.open.size)
        stale = false
        runSync()
        runSync()
        assertEquals(item.id, book.open.single().follows)
        assertEquals(2, rows.size)
    }

    @Test
    fun trashAndUnplanOnlyRemoveLinkedCopies() {
        val other = GoogleItem("other", item.title, notes = "User created")
        rows[other.id] = other
        runSync()
        book = book.put(item.copy(trash = 2))
        runSync()
        assertEquals(listOf(other), rows.values.toList())
        book = book.put(item)
        runSync()
        book = book.put(item.copy(plan = "", deadline = ""))
        runSync()
        assertEquals(listOf(other), rows.values.toList())
    }

    @Test
    fun userNotesSurviveRemovalAndUnrelatedRowsSurviveRestore() {
        runSync()
        val key = rows.keys.single()
        rows[key] = rows.getValue(key).copy(notes = "Remember this")
        book = book.put(item.copy(trash = 1))
        runSync()
        assertNull(rows.getValue(key).due)
        assertEquals("Remember this", rows.getValue(key).notes)
        book = Book()
        runSync()
        assertEquals("Remember this", rows.getValue(key).notes)
    }

    @Test
    fun paginationFindsExistingListAndDoesNotCreateDuplicates() {
        val test =
            CalendarSync(
                TasksEndpoint { path, method, _ ->
                    assertEquals("GET", method)
                    if ("pageToken=x%2By" in path)
                        """{"items":[{"id":"ours","title":"Tasks · Daylight"}]}"""
                    else """{"items":[{"id":"mine","title":"Personal"}],"nextPageToken":"x+y"}"""
                }
            )
        assertEquals("ours", test.findList())
    }

    @Test
    fun newListCreatedOnlyAfterLookup() {
        val test =
            CalendarSync(
                TasksEndpoint { path, method, body ->
                    if (method == "GET") "{}"
                    else {
                        assertEquals("POST", method)
                        assertEquals("/users/@me/lists", path)
                        assertEquals(JsonPrimitive(DAYLIGHT_LIST), body!!["title"])
                        """{"id":"new"}"""
                    }
                }
            )
        assertEquals("new", test.findList())
    }
}
