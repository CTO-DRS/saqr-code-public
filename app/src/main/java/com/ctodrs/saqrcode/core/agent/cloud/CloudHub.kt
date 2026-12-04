package com.ctodrs.saqrcode.core.agent.cloud

import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.services.cloud.CloudWorkspace
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive

/**
 * SAQR AI phase 5 (v0.2.3) · the shared cloud computer.
 *
 * One [CloudWorkspace] per resource (a project's cloud computer) for every agent of that project
 * instead of a copy per session, one controller at a time through [CloudControl], and a live
 * [View] the chat and «كمبيوتر صقر» both read: status, who controls it and in which role, the
 * current command and when it started, the live (redacted) output tail and the last desktop look.
 *
 * The workspace keeps its daily cap, per-command timeout and five-minute idle close; the old rule
 * "no sandbox outlives a turn" holds through [endTurn], except while the user holds control.
 * No Android types: unit-tested with a fake sandbox in SaqrAiPhase5Test.
 */
class CloudHub(
    val control: CloudControl = CloudControl(),
    private val clock: () -> Long = System::currentTimeMillis,
    /** (resource, state, detail) for SaqrEvent.CloudStateChanged; detail is already short and redacted. */
    private val onState: (String, String, String) -> Unit = { _, _, _ -> },
) {
    enum class Status(val id: String) { CLOSED("closed"), IDLE("idle"), RUNNING("running") }

    data class View(
        val resource: String,
        val status: Status = Status.CLOSED,
        val controller: String = "",
        val controllerKind: CloudControl.Kind? = null,
        val role: String = "",
        val command: String = "",
        val startedAt: Long = 0,
        val output: String = "",
        val desktop: String = "",
        val lastResult: String = "",
        /** v0.2.9: the newest desktop click (Saqr's or the user's), for the window's ripple. */
        val mark: Mark? = null,
        /** v0.2.10: when the machine opened (panel uptime). */
        val openedAt: Long = 0,
        /** v0.2.10: why Saqr needs the user on the desktop ("login", "code", "captcha", "decision"), "" = nothing. */
        val needsYou: String = "",
    ) {
        val userHasControl get() = controllerKind == CloudControl.Kind.USER
        val running get() = status == Status.RUNNING
    }

    /** v0.2.9 «النافذة»: where a desktop click landed (1024×768), who made it and what it was for. */
    data class Mark(val x: Int, val y: Int, val by: String, val label: String, val at: Long)

    private val lock = Any()
    private val workspaces = HashMap<String, CloudWorkspace>()
    private val jobs = HashMap<String, Deferred<String>>()
    private val stopped = HashSet<String>()
    private val _views = MutableStateFlow<Map<String, View>>(emptyMap())
    val views: StateFlow<Map<String, View>> = _views

    fun view(resource: String): View? = _views.value[resource]

    /** The resources with an open machine, for the screen and the parent chat. */
    fun open(): List<View> = _views.value.values.filter { it.status != Status.CLOSED }.sortedBy { it.resource }

    private fun update(resource: String, f: (View) -> View) = synchronized(lock) {
        val cur = _views.value[resource] ?: View(resource)
        _views.value = _views.value + (resource to f(cur))
    }

    /** Re-reads the controller from [control] (a lease may have expired or moved). */
    fun refresh(resource: String) {
        val h = control.holder(resource)
        update(resource) { it.copy(controller = h?.holder.orEmpty(), controllerKind = h?.kind, role = h?.role.orEmpty()) }
    }

    fun workspace(resource: String): CloudWorkspace? = synchronized(lock) { workspaces[resource] }

    /** The shared workspace of [resource], created once by [create] (null = not connected). */
    fun attach(resource: String, create: () -> CloudWorkspace?): CloudWorkspace? {
        val ws = synchronized(lock) { workspaces[resource] ?: create()?.also { workspaces[resource] = it } } ?: return null
        if ((view(resource)?.status ?: Status.CLOSED) == Status.CLOSED) { update(resource) { it.copy(status = Status.IDLE, openedAt = clock(), needsYou = "") }; refresh(resource) }
        return ws
    }

    /** Null when [who] in [role] could take control now; otherwise the refusal (nothing is acquired). */
    fun deniedFor(resource: String, who: String, role: AgentRole?): String? {
        if (!CloudControl.mayControl(role)) return CloudControl.refusal(CloudControl.Grant.Denied(CloudControl.Deny.ROLE))
        val h = control.holder(resource) ?: return null
        return when {
            h.kind == CloudControl.Kind.USER -> CloudControl.refusal(CloudControl.Grant.Denied(CloudControl.Deny.USER_HAS_CONTROL, h))
            h.holder != who -> CloudControl.refusal(CloudControl.Grant.Denied(CloudControl.Deny.BUSY, h))
            else -> null
        }
    }

    /**
     * An agent's cloud call: take (or keep) control, run [block] with a live-output sink, then check
     * the lease again — if the user took over meanwhile, the result says so and the agent stops there.
     */
    suspend fun agentCall(
        resource: String, who: String, role: AgentRole?, label: String, desktop: Boolean = false,
        /** v0.2.9: a desktop click's point, so the user's window shows where Saqr clicked. */
        point: Pair<Int, Int>? = null,
        block: suspend (CloudWorkspace, (String) -> Unit) -> String,
    ): String {
        sweepIdle()
        val ws = workspace(resource) ?: return "Error: the cloud computer is not connected."
        val g = control.acquireAgent(resource, who, role)
        if (g is CloudControl.Grant.Denied) { refresh(resource); return CloudControl.refusal(g) }
        val lease = (g as CloudControl.Grant.Ok).lease
        refresh(resource)
        if (point != null) update(resource) { it.copy(mark = Mark(point.first, point.second, who, ws.redactLine(label).take(LABEL_CAP), clock())) }
        val out = execute(resource, ws, label, desktop, block)
        return if (control.valid(lease)) out else "$out\n\n$PREEMPTED_NOTE"
    }

    /** The user takes control now (the agent stops at its next safe point). */
    fun userTake(resource: String): CloudControl.Lease {
        val l = control.takeByUser(resource)
        clearNeedsYou(resource)
        refresh(resource)
        onState(resource, "user_control", "")
        return l
    }

    /** The user hands control back (agents may take it again). */
    fun userHandBack(resource: String): Boolean {
        val l = control.holder(resource)?.takeIf { it.kind == CloudControl.Kind.USER } ?: return false
        val ok = control.release(l)
        refresh(resource)
        if (ok) onState(resource, "released", "")
        return ok
    }

    /** A command the user runs while holding control. */
    suspend fun userRun(resource: String, command: String, timeoutSec: Int? = null, label: String? = null): String {
        val cmd = command.trim()
        if (cmd.isEmpty()) return "Error: the command is empty."
        val ws = workspace(resource) ?: return "Error: the cloud computer is not open."
        val l = control.holder(resource)?.takeIf { it.kind == CloudControl.Kind.USER } ?: return "Error: take control first."
        control.renew(l)
        return execute(resource, ws, label ?: cmd, false) { w, on -> w.run(cmd, timeoutSec, on) }
    }

    /**
     * v0.2.9 «النافذة»: a desktop action the user makes from the live window (click, type, key, start) while
     * holding control. It does not go through [execute], so it never waits behind or blocks a command.
     */
    suspend fun userDesktop(resource: String, action: String, args: org.json.JSONObject): String {
        val ws = workspace(resource) ?: return "Error: the cloud computer is not open."
        val l = control.holder(resource)?.takeIf { it.kind == CloudControl.Kind.USER } ?: return "Error: take control first."
        control.renew(l)
        if (action == "click") update(resource) {
            it.copy(mark = Mark(args.optInt("x"), args.optInt("y"), USER, "", clock()))
        }
        control.record(resource, "desktop $action", USER)
        return ws.desktop(action, args)
    }

    /**
     * v0.2.10 «عين الصقر»: the user asks about (part of) the screen. Read-only, so it needs no control;
     * it refuses while a command runs rather than racing it.
     */
    suspend fun userLook(resource: String, ask: String): String {
        val ws = workspace(resource) ?: return "Error: the cloud computer is not open."
        if (synchronized(lock) { resource in jobs }) return "Error: Saqr is busy on the machine; ask again in a moment."
        control.record(resource, "desktop look", USER)
        return ws.desktop("look", org.json.JSONObject().put("ask", ask.take(300)))
    }

    /** The user has seen the "needs you" note (opened the window or took control). */
    fun clearNeedsYou(resource: String) { if (view(resource)?.needsYou?.isNotEmpty() == true) update(resource) { it.copy(needsYou = "") } }

    /** v0.2.9: the live window's picture; anyone may watch, nothing opens a machine for it. */
    suspend fun frame(resource: String): ByteArray? = workspace(resource)?.frame()

    // ---------------------------------------------------------------- v0.2.14: the cloud computer made real

    /** A frame at a quality and size (CloudScreen.Spec); falls back to the proxy's PNG on a machine without Pillow. */
    suspend fun frameAs(resource: String, spec: CloudScreen.Spec): com.ctodrs.saqrcode.services.cloud.MachineAgent.Frame? =
        workspace(resource)?.frameAs(spec.format, spec.quality, spec.scale, spec.budget)

    /** v0.2.15: a live video link for [resource] (control = the user may drive it). */
    suspend fun liveUrl(resource: String, control: Boolean): String? = workspace(resource)?.liveUrl(control)

    /** What the machine can do (read again until its desktop runs; null = helper unavailable, the window keeps the old ways). */
    suspend fun caps(resource: String): com.ctodrs.saqrcode.services.cloud.MachineAgent.Caps? =
        workspace(resource)?.let { ws -> ws.caps?.takeIf { it.w > 0 } ?: ws.machineCaps() }

    /** True when the user holds [resource]'s wheel (renews the lease). */
    private fun userHolds(resource: String): Boolean {
        val l = control.holder(resource)?.takeIf { it.kind == CloudControl.Kind.USER } ?: return false
        control.renew(l)
        return true
    }

    /** Real pointer ops from the window (moves, button down/up, wheel) while the user drives; false = not sent. */
    suspend fun userPointer(resource: String, ops: List<CloudPointer.Op>): Boolean {
        val ws = workspace(resource) ?: return false
        if (ops.isEmpty() || !userHolds(resource)) return false
        val (w, h) = ws.caps?.takeIf { it.w > 0 }?.let { it.w to it.h } ?: (CloudWindow.W to CloudWindow.H)
        return ws.pointer(CloudPointer.encode(ops, w, h))
    }

    /** The user changes the desktop size (fitted inside the machine's maximum); returns the size now in use. */
    suspend fun userResolution(resource: String, w: Int, h: Int): Pair<Int, Int>? {
        val ws = workspace(resource) ?: return null
        if (!userHolds(resource)) return null
        control.record(resource, "desktop resolution ${w}x$h", USER)
        return ws.resolution(w, h)
    }

    /** Phone → proxy and phone → machine round trips in ms (null = no answer); read-only, anyone may ask. */
    suspend fun ping(resource: String): Pair<Long?, Long?> = workspace(resource)?.ping() ?: (null to null)

    /**
     * The idle guard's real pause: the desktop's processes stop (state kept exactly, no CPU) and start again on
     * resume or as soon as Saqr or a command uses the machine. Refused while a command runs.
     */
    suspend fun pause(resource: String, on: Boolean): Boolean {
        val ws = workspace(resource) ?: return false
        if (on && synchronized(lock) { resource in jobs }) return false
        return ws.pause(on).also { ok -> if (ok) control.record(resource, if (on) "paused" else "resumed", USER) }
    }

    fun paused(resource: String): Boolean = workspace(resource)?.frozen == true

    /** File transfer for [resource] (null when no machine is open). Uploads need the wheel; the UI checks it. */
    fun files(resource: String): com.ctodrs.saqrcode.services.cloud.CloudFiles? =
        workspace(resource)?.let { com.ctodrs.saqrcode.services.cloud.CloudFiles(it) }

    /** Stops the running command (user's Stop button); logged. */
    fun stop(resource: String): Boolean {
        val j = synchronized(lock) { jobs[resource]?.also { stopped += resource } } ?: return false
        control.record(resource, "stopped", control.holder(resource)?.holder ?: "-")
        j.cancel()
        return true
    }

    private suspend fun execute(
        resource: String, ws: CloudWorkspace, label: String, desktop: Boolean,
        block: suspend (CloudWorkspace, (String) -> Unit) -> String,
    ): String {
        if (synchronized(lock) { resource in jobs }) return "Error: a command is already running on the cloud computer. Wait for it or stop it."
        val shown = ws.redactLine(label).lineSequence().firstOrNull().orEmpty().take(LABEL_CAP)
        val buf = StringBuilder()
        var lastPush = 0L
        update(resource) { it.copy(status = Status.RUNNING, command = shown, startedAt = clock(), output = "") }
        onState(resource, "running", shown)
        val sink: (String) -> Unit = { line ->
            val tail = synchronized(buf) {
                buf.append(ws.redactLine(line)).append('\n')
                if (buf.length > LIVE_CAP * 2) buf.delete(0, buf.length - LIVE_CAP)
                buf.takeLast(LIVE_CAP).toString()
            }
            val now = clock()
            if (now - lastPush >= PUSH_MS) { lastPush = now; update(resource) { it.copy(output = tail) } }
        }
        var result = ""
        try {
            result = coroutineScope {
                val d = async { block(ws, sink) }
                synchronized(lock) { jobs[resource] = d }
                try { d.await() } catch (e: CancellationException) {
                    if (!currentCoroutineContext().isActive || !synchronized(lock) { resource in stopped }) throw e
                    STOPPED_NOTE
                }
            }
            return result
        } finally {
            synchronized(lock) { jobs.remove(resource); stopped.remove(resource) }
            val tail = synchronized(buf) { buf.takeLast(LIVE_CAP).toString() }
            update(resource) {
                it.copy(status = if (workspace(resource) != null) Status.IDLE else Status.CLOSED, output = tail,
                    lastResult = result.take(RESULT_CAP), desktop = if (desktop && result.isNotBlank()) result.take(RESULT_CAP) else it.desktop)
            }
            refresh(resource)
            onState(resource, "idle", if (result == STOPPED_NOTE) "stopped" else "")
            val need = if (desktop) CloudExtras.needsYou(result) else null
            if (need != null && view(resource)?.userHasControl != true) {
                update(resource) { it.copy(needsYou = need) }
                onState(resource, NEEDS_USER, need)
            }
        }
    }

    /**
     * End of an agent's turn: [who] gives control back; the machine closes unless the user holds it
     * (the v0.1.65 rule "no sandbox outlives a turn", kept for agents).
     */
    suspend fun endTurn(resource: String, who: String) {
        control.holder(resource)?.takeIf { it.holder == who && it.kind == CloudControl.Kind.AGENT }?.let { control.release(it) }
        val h = control.holder(resource)
        if (h == null && synchronized(lock) { resource !in jobs }) close(resource, "turn ended") else refresh(resource)
    }

    /** Closes machines idle for longer than their idle limit (five minutes by default), the user's too. */
    suspend fun sweepIdle() {
        val idle = synchronized(lock) { workspaces.filter { (r, w) -> r !in jobs && w.idleExpired() }.keys.toList() }
        idle.forEach { close(it, "idle") }
    }

    suspend fun close(resource: String, why: String) {
        val ws = synchronized(lock) { workspaces.remove(resource) } ?: return
        runCatching { ws.close() }
        control.revoke(resource, why)
        update(resource) { View(resource, Status.CLOSED, lastResult = it.lastResult) }
        onState(resource, "closed", why)
    }

    companion object {
        const val LIVE_CAP = 4_000
        const val RESULT_CAP = 1_500
        const val LABEL_CAP = 160
        const val USER = "user"
        const val NEEDS_USER = "needs_user"
        const val PUSH_MS = 300L
        const val STOPPED_NOTE = "Stopped by the user. The command was cancelled on the cloud computer."
        const val PREEMPTED_NOTE = "Note: the user has taken control of the cloud computer. Stop using cloud tools now; report where you stopped."
    }
}
