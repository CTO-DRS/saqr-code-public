package com.ctodrs.saqrcode.core.agent

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ctodrs.saqrcode.core.agent.memory.SessionSummary
import com.ctodrs.saqrcode.data.SettingsStore
import com.ctodrs.saqrcode.services.ai.ModelClient
import com.ctodrs.saqrcode.services.ai.ModelFactory
import com.ctodrs.saqrcode.services.ai.Msg
import com.ctodrs.saqrcode.services.ai.ToolSpec
import com.ctodrs.saqrcode.services.git.GitService
import com.ctodrs.saqrcode.services.terminal.LinuxEnv
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The agent loop: stream a model turn, execute its tool calls, feed results back, repeat
 * until the model answers without tools (or limits hit). File changes are gated by
 * approval (always for 2+ files, or for every change when "approve all" is on) and every
 * applied batch gets a restore point first.
 */
class AgentSession(
    val projectName: String,
    internal val projectDir: File,
    checkpointRoot: File,
    internal val settings: SettingsStore,
    internal val linux: LinuxEnv,
    internal val git: GitService = GitService(null, settings.accounts),
    pendingAskFile: File = File(checkpointRoot.parentFile ?: checkpointRoot, "pending_ask/$projectName.json"),
    val ledger: UsageLedger = UsageLedger(File(checkpointRoot.parentFile ?: checkpointRoot, "usage/usage.json")),
    /** v0.13.2 Falcon Router: daily routed-call savings (actual, baseline) next to the usage ledger. */
    val savings: SavingsLedger = SavingsLedger(File(checkpointRoot.parentFile ?: checkpointRoot, "usage/falcon.json")),
    /** v0.6: where this project's chat sessions are saved; null = in-memory only. */
    val store: SessionStore? = null,
    /** v0.6: the background runtime (foreground service, notifications). */
    internal val hooks: RunHooks = RunHooks.NONE,
    /** v0.1.42: how model clients are built; tests pass a fake. */
    internal val modelFactory: ModelFactory = ModelFactory.DEFAULT,
) {
    val items = mutableStateListOf<ChatItem>()
    var running by mutableStateOf(false); internal set
    /** v0.1.83: follow-ups typed while a turn runs; they start one by one after a clean finish. */
    internal val promptQueue = PromptQueue()
    var queuedCount by mutableIntStateOf(0); internal set
    fun enqueue(text: String): Boolean = (running && promptQueue.add(text)).also { queuedCount = promptQueue.size }
    /** Model round-trips used by the current/last turn (bounded by [MAX_STEPS]). */
    var step by mutableIntStateOf(0); internal set
    /** v0.15: the step budget in force (Settings → Autonomous core; default 40 = [MAX_STEPS]). */
    val maxSteps: Int get() = Budgets.clampSteps(settings.maxSteps)
    /** Rough context size in tokens (chars / 3.6) of system prompt + history. */
    var contextTokens by mutableIntStateOf(0); internal set
    val plan = mutableStateListOf<PlanItem>()
    val checkpoints = Checkpoints(projectDir, File(checkpointRoot, projectName))
    internal val cloudUsageFile = File(checkpointRoot.parentFile ?: checkpointRoot, "usage/cloud_usage.json")
    /** v0.13: this project's memory bank — auto-recalled each turn, edited by the model and the user. */
    internal val memory = MemoryBank(File(projectDir, ".saqr"))
    val memoryBank: MemoryBank get() = memory
    /** v0.13: lightweight symbol index feeding project_search (files, classes, functions; <200ms). */
    internal val projectIndex = ProjectIndex(projectDir)
    /** v0.17 long-term layer: app-private, cross-project user preferences (used only while `globalMemory` is on). */
    val globalBank: MemoryBank = MemoryBank.shared(File(checkpointRoot.parentFile ?: checkpointRoot, "memory"), MemoryBank.GLOBAL_FILE, MemoryBank.Layer.GLOBAL)
    /** v0.17 session layer: the rolling summary of this session's old turns (with `sessionSummary` on). */
    var sessionSummary by mutableStateOf<SessionSummary?>(null); internal set
    /** v0.17 smart router: model id → provider id of the targets it picked this run (clients are built on that provider). */
    internal val routeProviders = HashMap<String, String>()
    internal var lastRouteNotice = ""
    /** v0.17 lesson capture: the failing checks (lint, tests) of this run's first failed gate, and the files changed since. */
    internal var gateFail: Pair<String?, String?>? = null
    internal val fixFiles = LinkedHashSet<String>()
    /** v0.17 spend caps: priced spend of today / this month before this run (from the ledger), and which cap stopped it. */
    internal var capDayBase: Double? = null
    internal var capMonthBase: Double? = null
    internal var capHit = SpendCap.Hit.NONE
    /** Tokens used in this chat session, per model. */
    val sessionUsage = mutableStateMapOf<String, Usage>()
    /** Bumps on every recorded model call so the meter can re-read today / this month. */
    var usageVersion by mutableIntStateOf(0); internal set
    /** The user message whose turn is running (checkpoints attach to it). */
    internal var currentUser: ChatItem.User? = null
    /** Told to the model with the next message, e.g. that the user restored a checkpoint. */
    internal var pendingNote: String? = null

    // ---- v0.7 team review / loop guard / compaction
    /** Approved file changes waiting for the reviewer pass (team mode). */
    internal var pendingReview: List<FileChange>? = null
    internal var reviewRounds = 0
    internal val loopPrints = ArrayList<String>()
    internal var loopNudged = false

    // ---- v0.15 autonomous core
    /** Identical failing calls of this run (LoopDetector v2). */
    internal val failPrints = ArrayList<String>()
    /** Per step of this run: did any tool succeed (LoopDetector v2 no-progress). */
    internal val stepOk = ArrayList<Boolean>()
    /** Files changed by this run (the completion gate only checks runs that changed something). */
    internal val turnTouched = LinkedHashSet<String>()
    internal var gateRounds = 0
    internal var verification: CompletionGate.Status? = null
    /** Model usage of this run, for the cost budget and the task file. */
    internal val turnUsage = HashMap<String, Usage>()
    internal var costWarned = false
    internal val tasks = TaskStore(File(projectDir, ".saqr/tasks"))
    internal val auditFile = File(projectDir, ".saqr/audit.jsonl")
    internal var task: TaskState? = null
    /** Wall time this run segment started, time spent waiting on the user, and active time from before a resume. */
    internal var runStartedAt = 0L
    internal var waitMs = 0L
    internal var activeBefore = 0L
    internal var stepBase = 0
    internal var tokensBefore = Usage.ZERO
    internal var costBefore: Double? = null

    // ---- v0.16 agent team (Chief mode)
    /** The role whose loop is running (null = single agent / classic team). */
    internal var currentRole: AgentRole? = null
    /** File changes applied while the current role ran (handed to the Chief). */
    internal var roleChanges: MutableList<FileChange>? = null
    /** Tokens per role and model of this run, for the per-role cost line and [RunOutcome.roles]. */
    internal val roleUsage = HashMap<AgentRole, HashMap<String, Usage>>()
    /** Model steps of the whole run (all roles) — the step budget applies to the team as a whole. */
    internal var runSteps = 0
    internal var runCommands = 0 // v0.1.10: commands this run actually executed (for the completion report)
    /** The team's task graph of this run (persisted in the task file; restored on resume). */
    internal var teamGraph: TaskGraph? = null
    /** Chief mode decided "no team" (a question): the classic single loop answers. */
    internal var chiefSolo = false
    /** v0.18: installed skills attached to this run (null = not chosen yet this run). */
    internal var runSkills: List<com.ctodrs.saqrcode.core.agent.skills.SkillRuntime.Attached>? = null

    // ---- v0.2.12 assistant manners (TurnIntent, EditGuard, RunBrake)
    /** Files the agent read or wrote in this session: only these existing files may be edited (cleared when files may have changed under it). */
    internal val knownFiles: MutableSet<String> = java.util.Collections.synchronizedSet(LinkedHashSet())
    /** What the current user message asks for: a QUESTION turn gets read-only tools, SMALL_TALK none. */
    internal var turnIntent = com.ctodrs.saqrcode.core.agent.routing.TurnIntent.Kind.TASK
    /** Failing run/install commands in a row this run (reset by a successful command or an applied file change). */
    internal var failedRuns = 0
    /** The brake engaged: the next step has no tools and must summarise; [brakeNoted] = that step was asked for. */
    internal var brakeEngaged = false
    internal var brakeNoted = false
    /** The "Linux is not installed" notice was shown this run. */
    internal var linuxNoticeShown = false
    /** An ask_user card was sent back once this run for being in the wrong language. */
    internal var askLangRetried = false

    // ---- v0.8 planner / MCP / review cost
    /** v0.8/v0.11: this turn's MCP connections (HTTP + stdio) and the tools they expose. */
    internal val mcp = McpConnections(settings, linux, projectDir)
    /** MCP tools discovered for the current turn (empty in single mode or when no server). */
    internal val mcpSpecs: List<ToolSpec> get() = mcp.specs
    /** v0.8: the reviewer's own token spend, per model — shown separately in the meter. */
    val reviewUsage = mutableStateMapOf<String, Usage>()
    /** v0.8: the planner's own token spend, per model. */
    val plannerUsage = mutableStateMapOf<String, Usage>()

    // ---- v0.6 sessions
    var sessionId by mutableStateOf(SessionStore.newId()); internal set
    var sessionTitle by mutableStateOf(""); internal set
    internal var titleAuto = true
    internal var sessionCreated = System.currentTimeMillis()
    /** The saved sessions of this project, newest first (refreshed after saves). */
    val sessions = mutableStateListOf<SessionMeta>()
    /** Bytes used by saved sessions + images (for the 50 MB warning). */
    var storageBytes by mutableLongStateOf(0L); private set
    /** The last session ended inside a turn (app killed, phone off): offer to resume it. */
    var interrupted by mutableStateOf(false); internal set

    internal val history = ArrayList<Msg>()
    internal val touched = LinkedHashSet<String>()
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    internal val io = Dispatchers.IO.limitedParallelism(1)
    internal var job: Job? = null
    private var saveJob: Job? = null
    internal val pendingAsk = PendingAskStore(pendingAskFile)
    /** v0.1.65: this chat's cloud workspace (created on first use) and whether the user allowed it. */
    internal var cloud: com.ctodrs.saqrcode.services.cloud.CloudWorkspace? = null
    internal var cloudApproved = false
    /** The client the Chief's roles fall back to (the coder's own), set at the start of a Chief run. */
    internal var chiefCoderLlm: ModelClient? = null
    internal var chiefCoderModel: String = ""

    init {
        // v0.17: whenever the project index is rebuilt (files changed), memories re-check their file refs
        projectIndex.onRebuilt = { memory.refreshStale { File(projectDir, it).exists() } }
        val restored = store?.let { st -> runCatching { st.last()?.let { st.load(it) } }.getOrNull() }
        if (restored != null) applySession(restored)
        else {
            // v0.5 kept only an open question on disk: show it; its answer goes back as a message.
            pendingAsk.load()?.let { items += ChatItem.AskUser(it, "", restored = true) }
        }
        pendingAsk.clear()
        refreshSessions()
    }

    // ------------------------------------------------------------------ sessions

    /** Queue a save ~1 s after the last change. */
    fun markDirty() {
        if (store == null) return
        saveJob?.cancel()
        saveJob = scope.launch { delay(SAVE_DEBOUNCE_MS); saveNow() }
    }

    /** Save now. [blocking] waits for the write (onPause, before the process may die). */
    fun saveNow(blocking: Boolean = false) {
        val st = store ?: return
        saveJob?.cancel(); saveJob = null
        if (items.isEmpty()) return
        val json = runCatching { SessionCodec.encode(snapshot(), st.images) }.getOrNull() ?: return
        if (blocking) runCatching { st.save(json) }
        else scope.launch {
            withContext(io) { runCatching { st.save(json) } }
            refreshSessions()
        }
    }

    fun refreshSessions() {
        val st = store ?: return
        scope.launch {
            val (list, size) = withContext(io) { runCatching { st.list() to st.sizeBytes() }.getOrDefault(emptyList<SessionMeta>() to 0L) }
            sessions.clear(); sessions.addAll(list); storageBytes = size
        }
    }

    /** Start an empty session (the current one stays in the list). */
    fun newSession() {
        if (running) stop()
        saveNow()
        resetState()
        sessionId = SessionStore.newId(); sessionTitle = ""; titleAuto = true; sessionCreated = System.currentTimeMillis()
        scope.launch { withContext(io) { runCatching { store?.setLast(null) } } }
    }

    /** Switch to a saved session. Refused while a turn runs. */
    fun openSession(id: String): Boolean {
        val st = store ?: return false
        if (running) return false
        if (id == sessionId) return true
        saveNow(blocking = true)
        val d = st.load(id) ?: return false
        applySession(d)
        runCatching { st.setLast(id) }
        refreshSessions()
        return true
    }

    fun renameSession(id: String, title: String) {
        val st = store ?: return
        if (id == sessionId) {
            sessionTitle = title.replace(Regex("\\s+"), " ").trim().take(120)
            titleAuto = sessionTitle.isEmpty()
            if (titleAuto) sessionTitle = items.firstOrNull { it is ChatItem.User }?.let { SessionTitles.auto((it as ChatItem.User).text) }.orEmpty()
            saveNow()
        } else scope.launch { withContext(io) { runCatching { st.rename(id, title) } }; refreshSessions() }
    }

    fun deleteSession(id: String) {
        val st = store ?: return
        if (id == sessionId) {
            if (running) return
            saveJob?.cancel()
            resetState()
            sessionId = SessionStore.newId(); sessionTitle = ""; titleAuto = true; sessionCreated = System.currentTimeMillis()
        }
        scope.launch { withContext(io) { runCatching { st.delete(id) } }; refreshSessions() }
    }

    /** Session search runs on disk (titles and message text). */
    suspend fun searchSessions(query: String): List<SessionMeta> =
        store?.let { st -> withContext(io) { runCatching { st.search(query) }.getOrDefault(emptyList()) } } ?: emptyList()

    // ------------------------------------------------------------------ turns

    /** Send [text] to the agent; the chat bubble shows [display] (e.g. the slash command as typed). */
    fun send(text: String, display: String = text, images: List<ImagePart> = emptyList()) {
        if (running || (text.isBlank() && images.isEmpty())) return
        // v0.13.5 desert mode: no cloud turn starts offline — one clear notice instead of a hanging socket error.
        if (DesertState.active) { desertNotice(); return }
        // v0.13.3 Saqr Coach: the first real command completes the «message» step.
        if (settings.coachFirstMessageAt == 0L) settings.coachFirstMessageAt = System.currentTimeMillis()
        // typing instead of answering a card restored after a restart dismisses it
        items.filterIsInstance<ChatItem.AskUser>().filter { it.restored && it.status == ChatItem.AskUser.Status.PENDING }.forEach {
            it.status = ChatItem.AskUser.Status.CANCELLED; pendingAsk.clear()
            HistoryRebuilder.owner(items, it.callId)?.results?.set(it.callId!!, HistoryRebuilder.ASK_DISMISSED)
        }
        items.filterIsInstance<ChatItem.Notice>().filter { it.kind == ChatItem.Notice.Kind.INTERRUPTED }.forEach { items.remove(it) }
        interrupted = false
        // SAQR AI phase 3: the parent chat also hears the router and finished delegations
        val extra = runCatching { hooks.parentNote(projectName, text) }.getOrNull()
        val note = listOfNotNull(pendingNote, extra).joinToString("\n\n").ifEmpty { null }?.let { "[$it]\n\n" }.orEmpty()
        pendingNote = null
        val shown = display.trim().ifEmpty { text.trim() }
        val user = ChatItem.User(shown, images, prompt = note + text.trim())
        if (titleAuto && sessionTitle.isBlank()) sessionTitle = SessionTitles.auto(shown.ifBlank { text })
        // a new request invalidates the previous plan pill (v0.8 planner replaces it)
        plan.clear()
        // the model's view of the conversation always comes from the items (also after a restore)
        history.clear(); history.addAll(rebuildHistory())
        items += user
        currentUser = user
        history += Msg.User(user.prompt, images)
        startTurn()
    }

    /**
     * Majlis: run the last user message again. Everything after it (the reply, tool rows, approvals) is dropped
     * from the conversation; files already changed on disk stay, and the model is told so.
     */
    fun regenerate(): Boolean {
        if (running) return false
        val idx = Rewind.lastUserIndex(items)
        if (idx < 0) return false
        val user = items[idx] as ChatItem.User
        return rewindAndSend(idx, user.prompt, user.text, user.images, Rewind.NOTE_REGENERATE)
    }

    /** Majlis: replace an earlier user message with [newText] and continue from it; the old branch is dropped from the conversation. */
    fun editAndResend(target: ChatItem.User, newText: String): Boolean {
        if (running || newText.isBlank()) return false
        val idx = Rewind.indexOfUser(items, target)
        if (idx < 0) return false
        return rewindAndSend(idx, newText.trim(), newText.trim(), target.images, Rewind.NOTE_EDIT)
    }

    /** Majlis: flip the user message [target] to its next (+1) or previous (-1) branch. */
    fun switchBranch(target: ChatItem.User, delta: Int): Boolean {
        if (running) return false
        val idx = Rewind.indexOfUser(items, target)
        if (idx < 0) return false
        pendingAsk.clear(); plan.clear()
        val ok = BranchOps.switch(items, idx, delta)
        if (ok) { currentUser = items.lastOrNull { it is ChatItem.User } as ChatItem.User?; markDirty() }
        return ok
    }

    /** Continue the turn that a restart cut off (from the saved items). */
    fun resumeInterrupted(): Boolean {
        if (running || !interrupted) return false
        items.filterIsInstance<ChatItem.Notice>().filter { it.kind == ChatItem.Notice.Kind.INTERRUPTED }.forEach { items.remove(it) }
        interrupted = false
        items += ChatItem.Notice("", kind = ChatItem.Notice.Kind.RESUMED)
        currentUser = items.lastOrNull { it is ChatItem.User } as ChatItem.User?
        history.clear(); history.addAll(rebuildHistory())
        if (history.isEmpty()) return false
        startTurn(resume = true)
        return true
    }

    fun stop() { job?.cancel() }

    /** "/clear" and "New chat": keep the old conversation in the Sessions list and start fresh. */
    fun clear() = newSession()

    /** Revert the project to just before [point]'s turn (and drop it and every newer checkpoint). */
    fun restoreCheckpoint(point: Checkpoints.Point): Checkpoints.Plan {
        val plan = checkpoints.restore(point)
        knownFiles.clear() // v0.2.12: restored files must be read again before any edit
        val remaining = checkpoints.list().map { it.id }.toSet()
        items.filterIsInstance<ChatItem.User>().forEach { if (it.checkpointId != null && it.checkpointId !in remaining) it.checkpointId = null }
        items += ChatItem.Notice(point.prompt, kind = ChatItem.Notice.Kind.RESTORED, count = plan.changedCount)
        val files = (plan.restored + plan.deleted).take(30).joinToString(", ")
        pendingNote = "Note: the user restored the project to the checkpoint taken before their message \"${point.prompt}\". " +
            "Files reverted: ${files.ifEmpty { "none" }}. Re-read files before editing them."
        markDirty()
        return plan
    }

    // ------------------------------------------------------------------ run stats & user decisions

    /** v0.1.15: live stats of the current (or last finished) run, for the usage sheet's per-task row. */
    fun currentRunStats(): RunStats = runStats()

    fun decide(item: ChatItem.Approval, approve: Boolean) {
        if (item.decision != null) return
        item.decision = approve
        item.deferred.complete(approve)
        hooks.onResumed(projectName)
        markDirty()
    }

    /** v0.1.9 plan mode: run the (edited) plan, or cancel the turn. */
    fun decidePlan(item: ChatItem.PlanReview, approve: Boolean) {
        if (item.status != ChatItem.PlanReview.Status.PENDING) return
        if (approve && Planner.fromEdited(item.tasks.toList()) == null) return
        item.status = if (approve) ChatItem.PlanReview.Status.APPROVED else ChatItem.PlanReview.Status.CANCELLED
        item.deferred.complete(approve)
        hooks.onResumed(projectName)
        markDirty()
    }

    /** Submit ([skip] = false) or skip an `ask_user` card. */
    fun answer(item: ChatItem.AskUser, skip: Boolean) {
        if (item.status != ChatItem.AskUser.Status.PENDING) return
        if (!skip && !item.canSubmit) return
        item.status = if (skip) ChatItem.AskUser.Status.SKIPPED else ChatItem.AskUser.Status.ANSWERED
        item.durationMs = System.currentTimeMillis() - item.createdAt
        pendingAsk.clear()
        val result = if (skip) AskUserTool.skipped() else AskUserTool.serialize(item.request, item.answers)
        if (item.restored) {
            val owner = HistoryRebuilder.owner(items, item.callId)
            if (owner != null && !running) {
                // v0.6: the conversation is on disk, so the real turn continues with the answer as the tool result
                owner.results[item.callId!!] = result
                currentUser = items.lastOrNull { it is ChatItem.User } as ChatItem.User?
                interrupted = false
                history.clear(); history.addAll(rebuildHistory())
                startTurn()
            } else send(AskUserTool.asUserMessage(item.request, if (skip) null else item.answers))
        } else {
            item.deferred.complete(result)
            hooks.onResumed(projectName)
            markDirty()
        }
    }

    /** Answer the open single-choice question from a notification button. */
    fun answerFromNotification(questionId: String, optionId: String): Boolean {
        val card = SessionRepair.pendingAsk(items) ?: return false
        val q = card.request.questions.firstOrNull { it.id == questionId } ?: return false
        if (q.options.none { it.id == optionId }) return false
        card.update(q, AskUserTool.toggle(q, card.answers[q.id] ?: AskAnswer(), optionId))
        if (!card.canSubmit) return false
        answer(card, skip = false)
        return true
    }

    // ------------------------------------------------------------------ memory & routing

    /** Clears this session's rolling summary (Memory sheet); the next turn sends the full history again. */
    fun clearSessionSummary() { sessionSummary = null; markDirty() }

    /** Flags memories whose files disappeared (the Memory sheet calls this when it opens). */
    fun refreshMemoryStale(): Int = memory.refreshStale { File(projectDir, it).exists() }

    /** Smart router on and a configured vision model exists — an image turn can be routed instead of refused. */
    fun visionRouteAvailable(): Boolean {
        if (!settings.smartRouter) return false
        return SmartRouter.candidates(settings.routableProviders(), settings.prices(), settings.visionOverrides).any { it.second.vision }
    }

    companion object {
        const val MAX_STEPS = 40
        const val MAX_CONTEXT_CHARS = 180_000
        /** v0.7: reviewer passes per turn (team mode). */
        const val MAX_REVIEW_ROUNDS = 2
        /** v0.8: MCP servers contacted per turn (the first ones configured). */
        const val MAX_MCP_SERVERS = 4
        /** v0.17: rough system-prompt size (tokens) the router adds to the history when sizing a turn. */
        const val SYSTEM_PROMPT_TOKENS = 4_000

        /** v0.7: compaction threshold (chars), from [ContextCompactor.THRESHOLD_CHARS]. */
        const val COMPACT_THRESHOLD = ContextCompactor.THRESHOLD_CHARS
        /** Rough context cost of one attached image (~1.5k tokens) for the meter and trimming. */
        const val IMAGE_CHARS = 5_400
        const val SAVE_DEBOUNCE_MS = 1_000L
    }
}
