package com.ctodrs.saqrcode.services.cloud

import java.io.File
import java.security.MessageDigest

/**
 * v0.1.65 · One chat's cloud workspace. Opens a throwaway sandbox on first use, uploads the
 * project (never secrets), runs commands, and records every second against the daily cap.
 * All results are plain text for the model, with secrets redacted and output tailed.
 */
class CloudWorkspace(
    private val provider: CloudProvider,
    private val ledger: CloudLedger,
    private val limits: CloudLimits,
    private val projectDir: File,
    private val redact: (String) -> String = { it },
    private val clock: () -> Long = System::currentTimeMillis,
    /** v0.1.78: the user's saved cloud secrets, injected as environment variables for each command. */
    private val env: () -> Map<String, String> = { emptyMap() },
) {
    private var sandbox: CloudSandbox? = null
    private var uploadedHash: String? = null
    private var lastUsedAt = 0L

    val isOpen get() = sandbox != null

    /** SAQR AI phase 5: the same redaction for live output lines and labels shown in the chat. */
    fun redactLine(s: String): String = redact(s)

    fun idleExpired(): Boolean = sandbox != null && clock() - lastUsedAt > limits.idleKillSec * 1000L

    suspend fun sync(): String = guarded { sb -> syncInto(sb) }

    suspend fun run(command: String, timeoutSec: Int?, onLine: (String) -> Unit = {}): String = guarded { sb ->
        thawIfFrozen()
        val note = syncInto(sb)
        val t = minOf(limits.commandTimeout(timeoutSec).toLong(), ledger.remainingSeconds(limits)).toInt().coerceAtLeast(1)
        val full = ProjectSecrets.envPrefix(env()) + command
        val r = if (t > 540) CloudLongRun.run(sb, full, t, onLine = onLine) else sb.exec(full, t, onLine)
        format(r) + (if (note.startsWith("Note")) "\n$note" else "")
    }

    suspend fun desktop(action: String, args: org.json.JSONObject): String = guarded { sb ->
        thawIfFrozen()
        (sb as? DesktopCapable)?.let { redact(it.desktop(action, args)) } ?: "Error: this cloud machine has no desktop."
    }

    // ---------------------------------------------------------------- v0.2.14: the machine helper

    private var agent: MachineAgent? = null
    /** The helper's capabilities on this machine (null until [machineCaps] ran, or when the helper cannot run). */
    @Volatile var caps: MachineAgent.Caps? = null
        private set
    /** True while the desktop's processes are stopped by [pause]. */
    @Volatile var frozen: Boolean = false
        private set

    /**
     * Runs [block] with the machine's helper. Never opens a machine (null when none is open or today's minutes
     * are used up); every call counts against the daily limit like any cloud call. Failures are null, not crashes.
     */
    suspend fun <T> onMachine(block: suspend (MachineAgent, CloudSandbox) -> T?): T? {
        val sb = sandbox ?: return null
        if (ledger.remainingSeconds(limits) <= 0) return null
        val a = agent ?: MachineAgent(sb).also { agent = it }
        val start = clock()
        return try { block(a, sb).also { lastUsedAt = clock() } } catch (e: CloudException) { null } catch (e: java.io.IOException) { null }
        catch (e: org.json.JSONException) { null }
        finally { ledger.add(((clock() - start) + 999) / 1000) }
    }

    /** Reads (and keeps) what the machine can do; the proxy's own routes are asked once too. */
    suspend fun machineCaps(): MachineAgent.Caps? = onMachine { a, sb ->
        val routes = (sb as? MachineLink)?.let { runCatching { it.proxyRoutes() }.getOrDefault(emptySet()) } ?: emptySet()
        a.caps(routes)?.also { c ->
            caps = c; frozen = c.frozen
            if (c.w > 0) (sb as? DesktopCapable)?.screenSize(c.w, c.h)
        }
    }

    /** v0.2.14: a frame at a quality and size; falls back to the proxy's PNG when the helper cannot grab. */
    suspend fun frameAs(format: String, quality: Int, scale: Float, budget: Int): MachineAgent.Frame? {
        val c = caps ?: machineCaps()
        thawIfFrozen() // a frozen screen cannot be grabbed (the proxy's screenshot would hang)
        if (c?.realFrames == true) {
            onMachine { a, _ -> a.frame(format, quality, scale, budget) }?.let { return it }
        }
        val png = frame() ?: return null
        val (w, h) = c?.takeIf { it.w > 0 }?.let { it.w to it.h } ?: (CloudDesktop.W to CloudDesktop.H)
        return MachineAgent.Frame(png, w, h, "png", 100, w, h)
    }

    /** Pointer ops in the helper's wire form ("m 10 20;d 1;u 1;w 0 3"); false when the machine has no XTest. */
    suspend fun pointer(spec: String): Boolean {
        val c = caps ?: machineCaps()
        if (c?.realPointer != true) return false
        thawIfFrozen()
        return onMachine { a, _ -> a.pointer(spec) } == true
    }

    /** Sets the desktop size (fitted inside the machine's maximum); returns the size it reports afterwards. */
    suspend fun resolution(w: Int, h: Int): Pair<Int, Int>? {
        val c = caps ?: machineCaps()
        if (c?.resolution != true) return null
        thawIfFrozen()
        return onMachine { a, sb -> a.resolution(w, h)?.also { (rw, rh) -> (sb as? DesktopCapable)?.screenSize(rw, rh); caps = caps?.copy(w = rw, h = rh) } }
    }

    /**
     * Pauses the machine or wakes it. With a proxy that lists native `stop` and `start` routes (Daytona's sandbox
     * stop/start: the provider stops counting the machine's time) the whole machine stops and its desktop is started
     * again on wake. Today's proxy has neither, so the desktop's processes are stopped instead (SIGSTOP: exact state
     * kept, no CPU) and continued on wake.
     */
    suspend fun pause(on: Boolean): Boolean {
        if (frozen == on) return true
        val c = caps
        val ok = if (c?.pauseKind == MachineAgent.Pause.PROVIDER) providerPause(on) else onMachine { a, _ -> a.freeze(on) } == true
        if (ok) frozen = on
        return ok
    }

    private suspend fun providerPause(on: Boolean): Boolean {
        val sb = sandbox ?: return false
        val link = sb as? MachineLink ?: return false
        val r = runCatching { link.proxyPost(if (on) "stop" else "start") }.getOrNull() ?: return false
        if (r.has("error")) return false
        if (!on) runCatching { (sb as? DesktopCapable)?.desktop("start", org.json.JSONObject()) }
        lastUsedAt = clock()
        return true
    }

    private suspend fun thawIfFrozen() { if (frozen) pause(false) }

    /** v0.2.15: a live noVNC link (null when the proxy has no "live" route or the machine is not open). */
    suspend fun liveUrl(control: Boolean): String? {
        val c = caps ?: return null
        if (!CloudLive.supported(c.proxyRoutes)) return null
        val link = sandbox as? MachineLink ?: return null
        thawIfFrozen()
        return runCatching { link.liveUrl(control) }.getOrNull().also { if (it != null) lastUsedAt = clock() }
    }

    /** Phone → proxy round trip, and phone → machine round trip through the helper (ms each, null = no answer). */
    suspend fun ping(): Pair<Long?, Long?> {
        val sb = sandbox ?: return null to null
        val proxy = (sb as? MachineLink)?.let { runCatching { it.pingMs() }.getOrNull() }
        val t0 = clock()
        val ok = onMachine { a, _ -> a.ping() } == true
        return proxy to (if (ok) clock() - t0 else null)
    }

    /**
     * v0.2.9 «النافذة»: the desktop's current picture for the live window. Never opens a machine (null when
     * none is open or it has no desktop) and, like every cloud call, counts against the daily limit.
     */
    suspend fun frame(): ByteArray? {
        val sb = sandbox ?: return null
        if (sb !is DesktopCapable || ledger.remainingSeconds(limits) <= 0) return null
        val start = clock()
        return try { sb.frame().also { lastUsedAt = clock() } } catch (e: CloudException) { null } catch (e: java.io.IOException) { null }
        finally { ledger.add(((clock() - start) + 999) / 1000) }
    }

    /** Detects the project's test command from its files and runs it. */
    suspend fun test(timeoutSec: Int?, onLine: (String) -> Unit = {}): String {
        val names = projectDir.walkTopDown().maxDepth(2).filter { it.isFile }.map { it.name }.toSet()
        val cmd = CloudTests.detect(names) ?: CloudTests.fallback(names) ?: return "Error: no test setup found (looked for gradlew, package.json with a test script, pytest files). Use cloud_run with the exact command."
        return run(cmd, timeoutSec ?: 600, onLine)
    }

    suspend fun close() {
        val sb = sandbox ?: return
        sandbox = null
        uploadedHash = null
        agent = null; caps = null; frozen = false
        runCatching { sb.close() }
    }

    private suspend fun guarded(block: suspend (CloudSandbox) -> String): String {
        if (ledger.remainingSeconds(limits) <= 0) {
            return "Error: the daily cloud limit is used up (${limits.dailyMinutes} min). Continue with local tools, or ask the user to raise the limit in Settings."
        }
        val start = clock()
        return try {
            val sb = sandbox ?: provider.open().also { sandbox = it }
            val out = block(sb)
            lastUsedAt = clock()
            out
        } catch (e: CloudException) {
            close()
            "Error: ${redact(e.message ?: "cloud workspace failed")}"
        } finally {
            ledger.add(((clock() - start) + 999) / 1000)
        }
    }

    private suspend fun syncInto(sb: CloudSandbox): String {
        val snap = CloudSnapshot.collect(projectDir)
        val h = hash(snap.files)
        if (h == uploadedHash) return "Already in sync."
        sb.upload(snap.files)
        uploadedHash = h
        val extra = buildString {
            if (snap.skipped.isNotEmpty()) append("${snap.skipped.size} file(s) kept off the cloud (secrets, build output or too large).")
            if (snap.truncated) append(" Project exceeds the upload limit, so some files are missing there.")
        }.trim()
        return if (snap.truncated) "Note: $extra" else "Uploaded ${snap.files.size} files. $extra".trim()
    }

    private fun hash(files: List<CloudFile>): String {
        val md = MessageDigest.getInstance("SHA-256")
        files.forEach { md.update(it.path.toByteArray()); md.update(0); md.update(it.bytes) }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun format(r: CloudExecResult): String {
        val head = (if (r.timedOut) "[cloud · timed out]" else "[cloud · exit ${r.exitCode}]") + " ${r.millis / 1000}s\n"
        val clean = redact(r.output).ifBlank { "(no output)" }
        val body = if (clean.length > MAX_OUTPUT) "…[earlier output cut]\n" + clean.takeLast(MAX_OUTPUT) else clean
        return head + body
    }

    companion object { const val MAX_OUTPUT = 6_000 }
}

object CloudTests {
    /** File names in the project's top two levels → a test command, or null when nothing is recognisable. */
    fun detect(names: Set<String>): String? = when {
        "gradlew" in names -> "(command -v java >/dev/null || (sudo apt-get update -qq && sudo apt-get install -y -qq openjdk-21-jdk-headless)) && chmod +x gradlew && ./gradlew test --console=plain --no-daemon"
        "package.json" in names -> "npm install --no-audit --no-fund --silent && npm test --silent"
        "requirements.txt" in names || "pyproject.toml" in names || names.any { it.startsWith("test_") && it.endsWith(".py") } ->
            "(test -f requirements.txt && pip install -q -r requirements.txt); python -m pytest -q"
        "pubspec.yaml" in names -> "flutter test"
        else -> null
    }

    /** v0.1.85 · No test setup: a quick syntax check of the project's own JS or Python files instead of an error. */
    fun fallback(names: Set<String>): String? = when {
        names.any { it.endsWith(".js") || it.endsWith(".mjs") } ->
            "for f in \$(find . -maxdepth 2 -name '*.js' -not -path './node_modules/*' | head -50); do node --check \"\$f\" || exit 1; done; echo 'No tests found. Syntax check passed for the JavaScript files.'"
        names.any { it.endsWith(".py") } ->
            "python3 -m compileall -q . && echo 'No tests found. Syntax check passed for the Python files.'"
        else -> null
    }
}
