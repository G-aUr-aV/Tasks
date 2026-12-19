package dev.gaurav.tasks

import org.junit.Assert.*
import org.junit.Test

class DriveTest {
    private class FakeDrive : DriveFiles {
        val copies = MutableList(7) { RemoteCopy(it.toString(), "", "", "1") }
        var md5 = "900150983cd24fb0d6963f7d28e17f72"
        var full = false
        val deleted = mutableListOf<String>()

        override fun list() = copies

        override fun upload(data: ByteArray): RemoteCopy {
            if (full) throw BackupError("Full")
            val new = RemoteCopy("new", "file", "", data.size.toString(), md5)
            copies.add(0, new)
            return new
        }

        override fun download(id: String) = byteArrayOf()

        override fun delete(id: String) {
            deleted.add(id)
        }
    }

    @Test
    fun keepSevenOnlyAfterVerification() {
        val api = FakeDrive()
        rotate(api, "abc".toByteArray())
        assertEquals(listOf("6"), api.deleted)
    }

    @Test
    fun incompleteOrRejectedUploadPreservesPriorCopies() {
        val api = FakeDrive()
        api.full = true
        assertTrue(runCatching { rotate(api, "abc".toByteArray()) }.isFailure)
        api.full = false
        api.md5 = "bad"
        assertTrue(runCatching { rotate(api, "abc".toByteArray()) }.isFailure)
        assertTrue(api.deleted.isEmpty())
    }
}
