package dev.gaurav.tasks

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class RecordChangesTest {
    // Independent v1 reference representation. Catch dropped rows, extra writes and reordering.
    private fun rows(book: Book) = buildMap {
        put("prefs", codec.encodeToString(book.prefs))
        for (t in book.tasks) put("t:" + t.id, codec.encodeToString(t))
        for (p in book.projects) put("p:" + p.id, codec.encodeToString(p))
        book.versions
            .groupBy { it.task.id }
            .forEach { (id, edits) ->
                edits.forEachIndexed { i, v -> put("v:$id:$i", codec.encodeToString(v)) }
            }
    }

    private fun checkDiff(before: Book, after: Book) {
        val old = rows(before.validate())
        val expected = rows(after.validate())
        val changes = RecordChanges(before, after)
        assertEquals(old.keys - expected.keys, changes.removals.toSet())
        assertEquals(
            expected.filter { (k, v) -> old[k] != v },
            changes.writes.associate { it.key to it.body },
        )
        assertEquals(changes.writes.size, changes.writes.distinctBy { it.key }.size)
        val saved = old.toMutableMap()
        changes.removals.forEach(saved::remove)
        changes.writes.forEach { saved[it.key] = it.body }
        assertEquals(expected, saved)
    }

    @Test
    fun editsMoveRepetitionAndReplacementAgreeWithV1() {
        val p = Project(name = "Writing")
        var book = Book()
        fun change(to: Book) {
            checkDiff(book, to)
            checkDiff(to, book) // undo
            book = to
        }
        change(book.put(p))
        val writer =
            Task(title = "Make a sketch", project = p.id, repeat = "Weekly", plan = "2026-12-14")
        val other = Task(title = "Check ink", project = p.id)
        change(book.put(writer).put(other))
        change(book.put(p.copy(symbol = "sun", name = "Drawing")))
        val short = book
        repeat(35) { i -> change(book.put(book.task(writer.id)!!.copy(notes = "Round $i"))) }
        assertEquals(30, book.versions.size)
        change(book.move(setOf(writer.id, other.id), "2026-12-17"))
        change(book.toggle(book.task(writer.id)!!, 1797246000000))
        change(book.copy(prefs = book.prefs.copy(world = "reef", theme = DisplayMode.DARK)))
        change(short)
        change(Book())
        checkDiff(book, book)
    }

    @Test
    fun aSingleEditWritesTwoRowsEvenInALargeBook() {
        val tasks =
            List(10_000) {
                Task(title = "Task $it", id = it.toString(), notes = "Notes ".repeat(32))
            }
        val book = Book(tasks = tasks).validate()
        val edit = book.put(tasks[7999].copy(title = "Only this one"))
        val changes = RecordChanges(book, edit)
        assertEquals(setOf("t:7999", "v:7999:0"), changes.writes.map { it.key }.toSet())
        assertTrue(changes.removals.isEmpty())
        val theme = edit.copy(prefs = Preferences(theme = DisplayMode.BLACK, world = "dunes"))
        assertEquals("prefs", RecordChanges(edit, theme).writes.single().key)
        assertTrue(
            runCatching { codec.decodeFromString<Preferences>("""{"theme":"Invalid"}""") }.isFailure
        )
        assertTrue(
            runCatching { theme.copy(tasks = tasks + tasks.last()).validateChangesFrom(book) }
                .isFailure
        )
    }
}
