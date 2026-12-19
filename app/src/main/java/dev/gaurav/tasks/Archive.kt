package dev.gaurav.tasks

import java.io.*
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.*
import javax.crypto.spec.*
import kotlinx.serialization.encodeToString

const val MAX_BYTES = 32 * 1024 * 1024

fun InputStream.readBounded(limit: Int = MAX_BYTES): ByteArray = use {
    val out = ByteArrayOutputStream()
    val chunk = ByteArray(32768)
    while (true) {
        val count = read(chunk)
        if (count < 0) break
        require(out.size() + count <= limit) { "File too large" }
        out.write(chunk, 0, count)
    }
    out.toByteArray()
}

// File version fixes the key derivation parameters. Never trust input for work factors.
object Archive {
    private val header = "DAYLIGHT01".toByteArray()
    private val rng = SecureRandom()

    private fun cipher(mode: Int, password: CharArray, salt: ByteArray, iv: ByteArray): Cipher {
        val spec = PBEKeySpec(password, salt, 600_000, 256)
        val bytes =
            try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(bytes, "AES"), GCMParameterSpec(128, iv))
                updateAAD(header)
            }
        } finally {
            bytes.fill(0)
        }
    }

    fun seal(book: Book, password: CharArray): ByteArray {
        require(password.size >= 8)
        val json = codec.encodeToString(book.validate()).toByteArray()
        require(json.size <= MAX_BYTES)
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(json) }
        val salt = ByteArray(16).also(rng::nextBytes)
        val iv = ByteArray(12).also(rng::nextBytes)
        val data = cipher(Cipher.ENCRYPT_MODE, password, salt, iv).doFinal(out.toByteArray())
        return (header + salt + iv + data).also { require(it.size <= MAX_BYTES) }
    }

    fun open(file: ByteArray, password: CharArray): Book {
        val start = header.size
        require(
            file.size in start + 44..MAX_BYTES && file.copyOfRange(0, start).contentEquals(header)
        )
        val salt = file.copyOfRange(start, start + 16)
        val iv = file.copyOfRange(start + 16, start + 28)
        val zip =
            cipher(Cipher.DECRYPT_MODE, password, salt, iv)
                .doFinal(file, start + 28, file.size - start - 28)
        val json = GZIPInputStream(zip.inputStream()).readBounded()
        return codec
            .decodeFromString<Book>(json.decodeToString(throwOnInvalidSequence = true))
            .validate()
    }
}
