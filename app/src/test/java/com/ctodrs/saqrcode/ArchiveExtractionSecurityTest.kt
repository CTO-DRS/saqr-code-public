package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.terminal.ArchivePathGuard
import com.ctodrs.saqrcode.terminal.TarExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.Locale

class ArchiveExtractionSecurityTest {
    @Test fun rejectsTarEntryOutsideDestination() {
        val root = Files.createTempDirectory("saqr-tar-root").toFile()
        val outside = File(root.parentFile, "${root.name}-escaped")
        try {
            expectIOException { TarExtractor.extract(ByteArrayInputStream(tar(entry("../${outside.name}", '0', "bad"))), root) }
            assertFalse(outside.exists())
        } finally {
            root.deleteRecursively()
            outside.delete()
        }
    }

    @Test fun rejectsTarSymlinkEscape() {
        val root = Files.createTempDirectory("saqr-tar-link").toFile()
        try {
            expectIOException { TarExtractor.extract(ByteArrayInputStream(tar(entry("escape", '2', link = "../../outside"))), root) }
            assertFalse(File(root.parentFile, "outside").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun preservesSafeRootfsAbsoluteSymlinks() {
        val root = Files.createTempDirectory("saqr-tar-safe-link").toFile()
        try {
            val bytes = tar(entry("bin", '2', link = "/usr/bin"), entry("usr/bin/tool", '0', "ok"))
            TarExtractor.extract(ByteArrayInputStream(bytes), root)
            assertTrue(Files.isSymbolicLink(File(root, "bin").toPath()))
            assertEquals("ok", File(root, "bin/tool").readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun rejectsZipTraversalAndSymlinkedParentEscape() {
        val root = Files.createTempDirectory("saqr-zip-root").toFile()
        val outside = Files.createTempDirectory("saqr-zip-outside")
        try {
            expectIOException { ArchivePathGuard.entry(root, "../${outside.fileName}/escaped.txt") }
            Files.createSymbolicLink(File(root, "escape").toPath(), outside)
            expectIOException { ArchivePathGuard.entry(root, "escape/escaped.txt") }
            assertFalse(Files.exists(outside.resolve("escaped.txt")))
        } finally {
            root.deleteRecursively()
            outside.toFile().deleteRecursively()
        }
    }

    private fun expectIOException(block: () -> Unit) {
        try {
            block()
            throw AssertionError("Expected IOException")
        } catch (_: IOException) {
            // expected
        }
    }

    private data class TarEntry(val name: String, val type: Char, val data: String = "", val link: String = "")
    private fun entry(name: String, type: Char, data: String = "", link: String = "") = TarEntry(name, type, data, link)

    private fun tar(vararg entries: TarEntry): ByteArray {
        val out = ByteArrayOutputStream()
        for (item in entries) {
            val data = item.data.toByteArray(Charsets.UTF_8)
            val header = ByteArray(512)
            writeString(header, 0, 100, item.name)
            writeOctal(header, 100, 8, 0b110100100)
            writeOctal(header, 108, 8, 0)
            writeOctal(header, 116, 8, 0)
            writeOctal(header, 124, 12, data.size.toLong())
            writeOctal(header, 136, 12, 0)
            java.util.Arrays.fill(header, 148, 156, ' '.code.toByte())
            header[156] = item.type.code.toByte()
            writeString(header, 157, 100, item.link)
            writeString(header, 257, 6, "ustar")
            header[262] = '0'.code.toByte()
            writeString(header, 263, 2, "00")
            val sum = header.sumOf { it.toInt() and 0xff }
            writeString(header, 148, 8, String.format(Locale.ROOT, "%06o\u0000 ", sum))
            out.write(header)
            out.write(data)
            if (data.size % 512 != 0) out.write(ByteArray(512 - data.size % 512))
        }
        out.write(ByteArray(1024))
        return out.toByteArray()
    }

    private fun writeString(bytes: ByteArray, offset: Int, length: Int, value: String) {
        val raw = value.toByteArray(Charsets.UTF_8)
        require(raw.size <= length)
        raw.copyInto(bytes, offset, 0, raw.size)
    }

    private fun writeOctal(bytes: ByteArray, offset: Int, length: Int, value: Long) {
        writeString(bytes, offset, length, value.toString(8).padStart(length - 1, '0') + '\u0000')
    }
}
