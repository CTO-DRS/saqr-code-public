package com.ctodrs.saqrcode.services.cloud

import com.ctodrs.saqrcode.core.agent.cloud.CloudTransfer
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * v0.2.14 · real file transfer between the phone and the cloud machine (plan and progress math in
 * core/agent/cloud/CloudTransfer). Android-free: the caller hands in streams (SAF picker in, MediaStore out).
 *
 * Up: each piece goes as a one-entry zip through the proxy's existing upload route, then the helper appends it
 * to `<dest>.saqr-part`; the last piece checks the SHA-256 and moves the file into place.
 * Down: the helper prepares the file (gzipped when that is smaller) and the phone reads 40 000-byte slices, three
 * at a time, in order; the bytes are gunzipped when needed and the SHA-256 is checked before the result counts.
 */
class CloudFiles(private val ws: CloudWorkspace, private val clock: () -> Long = System::currentTimeMillis) {

    sealed interface Result {
        data class Ok(val path: String, val bytes: Long) : Result
        data class Failed(val reason: String) : Result
    }

    /** The machine folder [dir] ("" = home): its entries, folders first, or null when it cannot be read. */
    suspend fun list(dir: String): Pair<String, List<CloudTransfer.Entry>>? = ws.onMachine { a, _ ->
        val j = a.list(dir) ?: return@onMachine null
        val arr = j.optJSONArray("items") ?: return@onMachine null
        val items = (0 until arr.length()).map { arr.getJSONObject(it) }
            .map { CloudTransfer.Entry(it.optString("n"), it.optBoolean("d"), it.optLong("s"), it.optLong("t") * 1000) }
            .sortedWith(compareBy<CloudTransfer.Entry> { !it.dir }.thenBy { it.name.lowercase() })
        j.optString("path") to items
    }

    /**
     * Sends the file [open] reads (opened twice: once to hash, once to send, so memory stays one piece) to
     * `[dir]/[name]` on the machine, reporting progress after each piece.
     */
    suspend fun upload(open: () -> InputStream, name: String, size: Long, dir: String = CloudTransfer.UPLOAD_DIR, onProgress: (CloudTransfer.Progress) -> Unit = {}): Result {
        CloudTransfer.refuse(size, up = true)?.let { return Result.Failed(it) }
        val dest = CloudTransfer.join(dir, CloudTransfer.safeName(name))
        val started = clock()
        val md = MessageDigest.getInstance("SHA-256")
        var total = 0L
        runCatching { open().use { s -> val b = ByteArray(64 * 1024); while (true) { val n = s.read(b); if (n < 0) break; md.update(b, 0, n); total += n } } }
            .onFailure { return Result.Failed("cannot_read") }
        if (size > 0 && total != size) return Result.Failed("size_changed")
        CloudTransfer.refuse(total, up = true)?.let { return Result.Failed(it) }
        val sha = md.digest().joinToString("") { "%02x".format(it) }
        var done = 0L
        onProgress(CloudTransfer.Progress(0, total, started, clock()))
        val input = runCatching { open() }.getOrElse { return Result.Failed("cannot_read") }
        input.use { s ->
            for (p in CloudTransfer.plan(total, CloudTransfer.UP_CHUNK)) {
                val piece = readFully(s, p.length) ?: return Result.Failed("size_changed")
                val r = ws.onMachine { a, sb ->
                    val link = sb as? MachineLink ?: return@onMachine "no_upload_route"
                    if (!link.putZip(zipOf(piece))) return@onMachine "upload_failed"
                    val j = a.putPiece(dest, p.index, p.last, if (p.last) sha else "")
                    if (j == null || !j.optBoolean("ok")) "piece_failed" else "ok"
                } ?: "machine_closed"
                if (r != "ok") return Result.Failed(r)
                done += p.length
                onProgress(CloudTransfer.Progress(done, total, started, clock()))
            }
        }
        return Result.Ok(dest, total)
    }

    private fun readFully(s: InputStream, n: Int): ByteArray? {
        val b = ByteArray(n); var off = 0
        while (off < n) { val r = s.read(b, off, n - off); if (r < 0) return null; off += r }
        return b
    }

    /** Reads the machine file [path] into [out], checking its SHA-256; [out] is only complete when Ok returns. */
    suspend fun download(path: String, out: OutputStream, onProgress: (CloudTransfer.Progress) -> Unit = {}): Result {
        val prep = ws.onMachine { a, _ -> a.prepare(path) } ?: return Result.Failed("cannot_read")
        val size = prep.optLong("size", -1); val wire = prep.optLong("wire", -1); val key = prep.optString("key")
        CloudTransfer.refuse(size, up = false)?.let { return Result.Failed(it) }
        if (key.isBlank() || wire < 0) return Result.Failed("cannot_read")
        val started = clock()
        val buf = ByteArrayOutputStream(wire.toInt().coerceAtLeast(0))
        var done = 0L
        onProgress(CloudTransfer.Progress(0, wire, started, clock()))
        val pieces = CloudTransfer.plan(wire, CloudTransfer.DOWN_CHUNK)
        for (batch in pieces.chunked(CloudTransfer.DOWN_PARALLEL)) {
            val parts = coroutineScope {
                batch.map { p -> async { if (p.length == 0) ByteArray(0) else ws.onMachine { a, _ -> a.slice(key, p.offset, p.length) } } }.awaitAll()
            }
            parts.forEachIndexed { i, b ->
                if (b == null || b.size != batch[i].length) return Result.Failed("slice_failed")
                buf.write(b); done += b.size
            }
            onProgress(CloudTransfer.Progress(done, wire, started, clock()))
        }
        val raw = if (prep.optBoolean("gz")) runCatching { GZIPInputStream(buf.toByteArray().inputStream()).use { it.readBytes() } }.getOrNull()
            ?: return Result.Failed("unzip_failed") else buf.toByteArray()
        if (raw.size.toLong() != size || sha256(raw) != prep.optString("sha")) return Result.Failed("checksum")
        out.write(raw)
        out.flush()
        return Result.Ok(path, size)
    }

    companion object {
        fun sha256(b: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

        /** One stored (uncompressed) zip entry named "chunk" holding [bytes]: what the helper's `put` reads. */
        fun zipOf(bytes: ByteArray): ByteArray {
            val bo = ByteArrayOutputStream(bytes.size + 200)
            ZipOutputStream(bo).use { z ->
                val e = ZipEntry("chunk").apply {
                    method = ZipEntry.STORED; size = bytes.size.toLong(); compressedSize = bytes.size.toLong()
                    crc = CRC32().apply { update(bytes) }.value
                }
                z.putNextEntry(e); z.write(bytes); z.closeEntry()
            }
            return bo.toByteArray()
        }
    }
}
