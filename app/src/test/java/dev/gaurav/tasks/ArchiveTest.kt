package dev.gaurav.tasks

import org.junit.Assert.*
import org.junit.Test

class ArchiveTest {
    private val password = "My test password 42".toCharArray()
    private val book =
        Book(
            tasks = listOf(Task(title = "Take notes", notes = "Private words", plan = "2026-12-14"))
        )

    @Test
    fun encryptedCopiesArePortableAndDifferent() {
        val one = Archive.seal(book, password)
        assertFalse(one.contentEquals(Archive.seal(book, password)))
        assertFalse(String(one).contains("Private words"))
        assertEquals(book, Archive.open(one, password))
    }

    @Test
    fun wrongPasswordAndTamperingFail() {
        val one = Archive.seal(book, password)
        assertTrue(runCatching { Archive.open(one, "Some other password".toCharArray()) }.isFailure)
        one[one.lastIndex] = (one.last().toInt() xor 1).toByte()
        assertTrue(runCatching { Archive.open(one, password) }.isFailure)
        assertTrue(runCatching { Archive.open(one.copyOf(32), password) }.isFailure)
    }

    @Test
    fun invalidBooksAreRejected() {
        val t = book.tasks.single()
        listOf(
                book.copy(format = 2),
                book.copy(tasks = listOf(t, t)),
                book.copy(tasks = listOf(t.copy(every = 0))),
                book.copy(tasks = listOf(t.copy(plan = "2025-14-45"))),
                book.copy(tasks = listOf(t.copy(project = "missing"))),
            )
            .forEach { assertTrue(runCatching { it.validate() }.isFailure) }
    }
}
