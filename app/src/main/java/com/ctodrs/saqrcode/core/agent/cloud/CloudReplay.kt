package com.ctodrs.saqrcode.core.agent.cloud

import java.io.File
import org.json.JSONObject

/**
 * v0.2.14 · session replay: the cloud desktop's recent pictures and Saqr's step captions, kept on the phone so a
 * finished session can be scrubbed like a timeline (pure java.io + org.json, JVM-tested in V0214Test).
 *
 * Layout under [root]: one folder per session (`<resource>-<openedAt>`), each with `meta.json` (resource, start,
 * end) and `index.jsonl` (one line per kept frame: time, file, caption, screen size) plus the frame files.
 * Only changed pictures are kept (the window's filmstrip already drops repeats), a session keeps at most
 * [maxFrames], and all sessions together stay under [capBytes]: the oldest finished sessions go first, then the
 * oldest frames of the current one. Nothing leaves the phone; Clear deletes everything.
 */
class CloudReplay(private val root: File, val capBytes: Long = DEFAULT_CAP, val maxFrames: Int = MAX_FRAMES) {

    data class Session(val id: String, val resource: String, val startedAt: Long, val endedAt: Long, val frames: Int, val bytes: Long)
    data class Shot(val at: Long, val file: File, val caption: String, val w: Int, val h: Int)

    private fun dir(id: String) = File(root, id)
    private fun safeId(resource: String, openedAt: Long) = resource.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(40).ifBlank { "machine" } + "-" + openedAt

    /** Adds one picture to the session of [resource] opened at [openedAt]; returns the session id. */
    @Synchronized
    fun add(resource: String, openedAt: Long, at: Long, bytes: ByteArray, caption: String, w: Int, h: Int, ext: String = "img"): String {
        val id = safeId(resource, openedAt)
        val d = dir(id).apply { mkdirs() }
        val meta = File(d, META)
        val m = if (meta.exists()) runCatching { JSONObject(meta.readText()) }.getOrDefault(JSONObject()) else JSONObject()
        if (!m.has("resource")) m.put("resource", resource).put("start", openedAt)
        m.put("end", at)
        meta.writeText(m.toString())
        val name = String.format(java.util.Locale.ROOT, "%013d.%s", at, ext.filter { it.isLetterOrDigit() }.take(5).ifBlank { "img" })
        File(d, name).writeBytes(bytes)
        File(d, INDEX).appendText(JSONObject().put("at", at).put("f", name).put("c", caption.take(CAPTION_CAP)).put("w", w).put("h", h).toString() + "\n")
        trimSession(d)
        enforceCap(keep = id)
        return id
    }

    /** Every kept session, newest first. */
    @Synchronized
    fun sessions(): List<Session> = (root.listFiles()?.filter { it.isDirectory } ?: emptyList()).mapNotNull { d ->
        val m = runCatching { JSONObject(File(d, META).readText()) }.getOrNull() ?: return@mapNotNull null
        val frames = shotsIn(d)
        if (frames.isEmpty()) return@mapNotNull null
        Session(d.name, m.optString("resource"), m.optLong("start"), m.optLong("end"), frames.size, size(d))
    }.sortedByDescending { it.startedAt }

    /** The pictures of one session, oldest first (the timeline). */
    @Synchronized
    fun shots(id: String): List<Shot> = shotsIn(dir(id))

    private fun shotsIn(d: File): List<Shot> {
        val idx = File(d, INDEX)
        if (!idx.exists()) return emptyList()
        return idx.readLines().mapNotNull { line ->
            val j = runCatching { JSONObject(line) }.getOrNull() ?: return@mapNotNull null
            val f = File(d, j.optString("f"))
            if (!f.exists()) null else Shot(j.optLong("at"), f, j.optString("c"), j.optInt("w"), j.optInt("h"))
        }
    }

    /** The shot shown at timeline position [fraction] (0 = first, 1 = last). */
    fun at(shots: List<Shot>, fraction: Float): Shot? {
        if (shots.isEmpty()) return null
        val i = (fraction.coerceIn(0f, 1f) * (shots.size - 1) + 0.5f).toInt()
        return shots[i.coerceIn(0, shots.size - 1)]
    }

    @Synchronized fun delete(id: String) { dir(id).deleteRecursively() }

    @Synchronized fun clear() { root.listFiles()?.forEach { it.deleteRecursively() } }

    @Synchronized fun totalBytes(): Long = root.listFiles()?.filter { it.isDirectory }?.sumOf { size(it) } ?: 0L

    private fun size(d: File): Long = d.listFiles()?.sumOf { it.length() } ?: 0L

    /** A session keeps its newest [maxFrames] pictures. */
    private fun trimSession(d: File) {
        val shots = shotsIn(d)
        if (shots.size <= maxFrames) return
        dropOldest(d, shots, shots.size - maxFrames)
    }

    private fun dropOldest(d: File, shots: List<Shot>, n: Int) {
        val gone = shots.take(n)
        gone.forEach { it.file.delete() }
        val keep = gone.map { it.file.name }.toSet()
        val idx = File(d, INDEX)
        idx.writeText(idx.readLines().filter { l -> runCatching { JSONObject(l).optString("f") }.getOrDefault("") !in keep }.joinToString("") { it + "\n" })
    }

    /** Oldest other sessions go first; then the oldest pictures of [keep] until everything fits. */
    private fun enforceCap(keep: String) {
        var total = totalBytes()
        if (total <= capBytes) return
        val others = (root.listFiles()?.filter { it.isDirectory && it.name != keep } ?: emptyList())
            .sortedBy { runCatching { JSONObject(File(it, META).readText()).optLong("end") }.getOrDefault(0L) }
        for (d in others) {
            if (total <= capBytes) return
            total -= size(d)
            d.deleteRecursively()
        }
        val d = dir(keep)
        while (total > capBytes) {
            val shots = shotsIn(d)
            if (shots.size <= 1) return
            dropOldest(d, shots, maxOf(1, shots.size / 10))
            total = totalBytes()
        }
    }

    companion object {
        const val DEFAULT_CAP = 40L * 1024 * 1024
        const val MAX_FRAMES = 600
        const val CAPTION_CAP = 160
        const val META = "meta.json"
        const val INDEX = "index.jsonl"
        /** Cap choices offered in the replay sheet, in MB; 0 = replay off. */
        val CAP_CHOICES_MB = listOf(0, 20, 40, 100)
    }
}
