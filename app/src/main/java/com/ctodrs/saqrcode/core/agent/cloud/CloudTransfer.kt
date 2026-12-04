package com.ctodrs.saqrcode.core.agent.cloud

/**
 * v0.2.14 · files between the phone and the cloud machine (pure, JVM-tested in V0214Test).
 *
 * Up: the phone sends the file in pieces through the proxy's existing upload route (one zip with one entry per
 * piece); the machine's helper appends each piece to `<name>.saqr-part` and, after the last one, checks the
 * SHA-256 and renames it into place. Down: the helper gzips the file when that makes it smaller, then the phone
 * reads it in slices small enough for one command reply (the proxy cuts a reply at 60 000 characters) and checks
 * the SHA-256 at the end. Both report progress after every piece.
 */
object CloudTransfer {
    /** One upload piece (the proxy takes this comfortably in one request). */
    const val UP_CHUNK = 4 * 1024 * 1024
    /** One download slice: 40 000 bytes → 53 336 base64 characters, under the 60 000-character reply cap. */
    const val DOWN_CHUNK = 40_000
    /** How many download slices are in flight at once. */
    const val DOWN_PARALLEL = 3
    const val MAX_UP_BYTES = 100L * 1024 * 1024
    const val MAX_DOWN_BYTES = 25L * 1024 * 1024
    /** Where uploads land on the machine, under its home folder. */
    const val UPLOAD_DIR = "Uploads"

    data class Piece(val index: Int, val offset: Long, val length: Int, val last: Boolean)

    /** The pieces for [size] bytes in [chunk]-sized parts (an empty file is one empty last piece). */
    fun plan(size: Long, chunk: Int): List<Piece> {
        require(chunk > 0)
        if (size <= 0) return listOf(Piece(0, 0, 0, true))
        val n = ((size + chunk - 1) / chunk).toInt()
        return List(n) { i ->
            val off = i.toLong() * chunk
            Piece(i, off, minOf(chunk.toLong(), size - off).toInt(), i == n - 1)
        }
    }

    /** Progress of one transfer; [fraction] is 0..1, [etaSec] null until there is a rate. */
    data class Progress(val done: Long, val total: Long, val startedAt: Long, val now: Long) {
        val fraction: Float get() = if (total <= 0) 1f else (done.toFloat() / total).coerceIn(0f, 1f)
        val percent: Int get() = (fraction * 100).toInt()
        val bytesPerSec: Long? get() = (now - startedAt).takeIf { it > 300 && done > 0 }?.let { done * 1000 / it }
        val etaSec: Long? get() = bytesPerSec?.takeIf { it > 0 }?.let { ((total - done).coerceAtLeast(0) + it - 1) / it }
    }

    /**
     * A file name that is safe to create on either side: no folders, no control characters, no leading dots that
     * would hide it, at most 120 characters, and never empty.
     */
    fun safeName(name: String): String {
        val base = name.substringAfterLast('/').substringAfterLast('\\')
            .filter { it.code >= 0x20 && it != '\u007f' && it !in "<>:\"|?*" }
            .trim().trimStart('.')
        return base.take(120).ifBlank { "file" }
    }

    /** A machine path under its home: [dir] ("" = home) joined with [name], with no way out of home. */
    fun join(dir: String, name: String): String {
        val parts = (dir.split('/') + name.split('/')).filter { it.isNotBlank() && it != "." }
        val out = ArrayList<String>()
        parts.forEach { if (it == "..") { if (out.isNotEmpty()) out.removeAt(out.size - 1) } else out += it }
        return out.joinToString("/")
    }

    /** The parent of a machine path ("" for home). */
    fun parent(path: String): String = path.trimEnd('/').substringBeforeLast('/', "")

    /** Why a transfer is refused before it starts, or null when it may go. */
    fun refuse(size: Long, up: Boolean): String? = when {
        size < 0 -> "unknown_size"
        up && size > MAX_UP_BYTES -> "too_big"
        !up && size > MAX_DOWN_BYTES -> "too_big"
        else -> null
    }

    /** "12.4 MB" style, for the progress line. */
    fun human(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(java.util.Locale.ROOT, "%.1f KB", bytes / 1024f)
        else -> String.format(java.util.Locale.ROOT, "%.1f MB", bytes / (1024f * 1024f))
    }

    /** One entry of a machine folder listing. */
    data class Entry(val name: String, val dir: Boolean, val size: Long, val modified: Long)
}
