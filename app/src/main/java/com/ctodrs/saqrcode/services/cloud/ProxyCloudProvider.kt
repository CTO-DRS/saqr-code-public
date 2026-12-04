package com.ctodrs.saqrcode.services.cloud

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * v0.1.65 · The real provider: a thin client for our own token proxy (a free Cloudflare Worker
 * in front of Daytona). The app only knows the proxy address and a shared token; the Daytona
 * key lives in the Worker as a secret and never reaches the phone.
 *
 * The snapshot goes up as one zip, is unpacked into ~/work on the sandbox, and every command
 * runs there. Output arrives when the command finishes, then is replayed line by line.
 */
class ProxyCloudProvider(private val baseUrl: String, private val token: String) : CloudProvider {
    override suspend fun open(): CloudSandbox {
        val r = call("POST", "/open", null, null, 60_000)
        val id = r.optString("id")
        if (id.isBlank()) throw CloudException(r.optString("detail").ifBlank { "The cloud machine did not start (${r.optString("error", "no reply")})." })
        return ProxySandbox(id)
    }

    private inner class ProxySandbox(val id: String) : CloudSandbox, DesktopCapable, MachineLink {
        private var closed = false
        /** v0.2.14: the desktop's current size (the helper can change it); agent clicks and looks use it. */
        @Volatile var screen: Pair<Int, Int> = CloudDesktop.W to CloudDesktop.H
        private var routes: Set<String>? = null

        override suspend fun upload(files: List<CloudFile>) {
            val zip = ByteArrayOutputStream()
            ZipOutputStream(zip).use { z ->
                files.forEach { f ->
                    z.putNextEntry(ZipEntry(f.path.trimStart('/')))
                    z.write(f.bytes)
                    z.closeEntry()
                }
            }
            val up = call("PUT", "/s/$id/zip", zip.toByteArray(), "application/zip", 120_000)
            if (!up.optBoolean("ok")) throw CloudException("Upload to the cloud machine failed (${up.optString("error", up.optString("status"))}).")
            val un = exec("rm -rf \"\$HOME/work\"; mkdir -p \"\$HOME/work\" && cd \"\$HOME/work\" && (unzip -oq /tmp/snap.zip || python3 -m zipfile -e /tmp/snap.zip .)", 120)
            if (un.exitCode != 0) throw CloudException("Could not unpack the project on the cloud machine.")
        }

        override suspend fun exec(command: String, timeoutSec: Int, onLine: (String) -> Unit): CloudExecResult {
            val started = System.currentTimeMillis()
            val body = JSONObject().put("command", "cd \"\$HOME/work\" 2>/dev/null; $command").put("timeout", timeoutSec).toString().toByteArray()
            val r = call("POST", "/s/$id/exec", body, "application/json", (timeoutSec + 30) * 1000L)
            if (r.has("error")) throw CloudException(r.optString("detail").ifBlank { "Cloud command failed (${r.optString("error")})." })
            val out = r.optString("output")
            out.lineSequence().forEach { if (it.isNotEmpty()) onLine(it) }
            return CloudExecResult(r.optInt("exit", -1), out, r.optBoolean("timedOut"), System.currentTimeMillis() - started)
        }

        override suspend fun desktop(action: String, args: org.json.JSONObject): String {
            val (sw, sh) = screen
            val (path, body) = CloudDesktop.build(action, args, sw, sh) ?: return "Error: bad arguments for $action (screen is ${sw}x$sh; actions: ${CloudDesktop.ACTIONS.joinToString()})."
            val r = if (path.endsWith("start") ) call("POST", "/s/$id/$path", null, null, 90_000)
                else call("POST", "/s/$id/$path", body?.toByteArray(), "application/json", 90_000)
            return CloudDesktop.describe(action, r, sw, sh)
        }

        override suspend fun screenSize(w: Int, h: Int) { if (w > 0 && h > 0) screen = w to h }

        override suspend fun putZip(zip: ByteArray): Boolean =
            call("PUT", "/s/$id/zip", zip, "application/zip", 180_000).optBoolean("ok")

        override suspend fun pingMs(): Long? = withContext(Dispatchers.IO) {
            val t0 = System.nanoTime()
            val c = URL(baseUrl.trimEnd('/') + "/").openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 10_000; c.readTimeout = 10_000
                // any answer (the root answers 401 without a token) proves the link
                val code = c.responseCode
                runCatching { (if (code in 200..299) c.inputStream else c.errorStream)?.close() }
                if (code <= 0) null else (System.nanoTime() - t0) / 1_000_000
            } catch (e: Exception) { null } finally { c.disconnect() }
        }

        override suspend fun proxyRoutes(): Set<String> = routes ?: run {
            val r = runCatching { call("GET", "/s/$id/caps", null, null, 15_000) }.getOrNull()
            val arr = r?.optJSONArray("routes")
            val set = if (arr == null) emptySet() else (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
            routes = set
            set
        }

        override suspend fun proxyPost(route: String): JSONObject = call("POST", "/s/$id/$route", null, null, 120_000)

        override suspend fun liveUrl(control: Boolean): String? =
            CloudLive.parseUrl(call("GET", "/s/$id/live" + if (control) "?control=1" else "", null, null, 20_000))

        override suspend fun frame(): ByteArray? =
            CloudDesktop.parseFrame(call("GET", "/s/$id/cu/screenshot", null, null, 30_000))

        override suspend fun close() {
            if (closed) return
            closed = true
            runCatching { call("DELETE", "/s/$id", null, null, 30_000) }
        }
    }

    private suspend fun call(method: String, path: String, body: ByteArray?, type: String?, timeoutMs: Long): JSONObject =
        withContext(Dispatchers.IO) {
            val c = URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
            try {
                c.requestMethod = method
                c.connectTimeout = 15_000
                c.readTimeout = timeoutMs.toInt()
                c.setRequestProperty("x-saqr-token", token)
                if (body != null) {
                    c.doOutput = true
                    c.setRequestProperty("content-type", type ?: "application/octet-stream")
                    c.outputStream.use { it.write(body) }
                }
                val code = c.responseCode
                val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
                if (code == 401) throw CloudException("The cloud service refused the token. Check the cloud token in Settings.")
                runCatching { JSONObject(text) }.getOrElse { JSONObject().put("error", "HTTP $code") }
            } catch (e: CloudException) {
                throw e
            } catch (e: Exception) {
                throw CloudException("Could not reach the cloud service (${e.javaClass.simpleName}).")
            } finally {
                c.disconnect()
            }
        }
}
