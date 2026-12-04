package com.ctodrs.saqrcode.core.agent

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ctodrs.saqrcode.services.ai.ToolCall
import kotlinx.coroutines.CompletableDeferred

sealed class ChatItem {
    val key: Long = nextKey++
    /** When the item was created; restored sessions keep their original time. */
    var createdAt: Long = System.currentTimeMillis()

    /**
     * [text] is what the bubble shows (e.g. "/fix"); [prompt] is what the model received (the
     * expanded command, plus any note such as a checkpoint restore).
     */
    class User(val text: String, val images: List<ImagePart> = emptyList(), val prompt: String = text) : ChatItem() {
        /** Checkpoint recorded before this message's turn changed files; null when none (or restored). */
        var checkpointId by mutableStateOf<String?>(null)
        /** Majlis: shared by every branch of this message (edit / regenerate keep the old answer). */
        var branches: Branches? = null
    }
    /** One model turn: its text, plus the tool calls it made and their results (so history can be rebuilt from items). */
    class Assistant : ChatItem() {
        var text by mutableStateOf("")
        var streaming by mutableStateOf(true)
        /** Majlis: 0 none, 1 good, -1 bad. In memory for this session. */
        var feedback by mutableIntStateOf(0)
        var calls: List<ToolCall> = emptyList()
        val results = LinkedHashMap<String, String>()
        /** v0.1.45: tokens and cost of the model call behind this reply (in memory; null until the call ends). */
        var usage by mutableStateOf<Usage?>(null)
        var costUsd by mutableStateOf<Double?>(null)
        /** Shown in the chat: blank turns that only called tools are hidden. */
        val visible get() = streaming || text.isNotBlank()
    }
    class Tool(val name: String, val summary: String, val callId: String = "") : ChatItem() {
        var result by mutableStateOf<String?>(null)
        var ok by mutableStateOf(true)
        var durationMs by mutableLongStateOf(-1L)
    }
    /** File changes to approve, or (when [action] is set) a non-file action such as `git push`. */
    class Approval(val changes: List<FileChange>, val action: String? = null, val actionKind: ActionKind = ActionKind.PUSH) : ChatItem() {
        /** v0.15: COMMAND = a HIGH-risk terminal command (CommandPolicy). v0.2.12: PHONE (phone_do), DEVICE (device_run) and CLOUD (first cloud use) get their own localized titles. */
        enum class ActionKind { PUSH, COMMIT, COMMAND, APP, PHONE, DEVICE, CLOUD }
        var decision by mutableStateOf<Boolean?>(null)
        var durationMs by mutableLongStateOf(-1L)
        val deferred = CompletableDeferred<Boolean>()
    }
    /**
     * An `ask_user` card. While [status] is PENDING the agent loop waits on [deferred]. A [restored]
     * card (from a saved session) resumes the real turn through [callId] when answered.
     */
    class AskUser(val request: AskRequest, val argsJson: String, val restored: Boolean = false, val callId: String? = null) : ChatItem() {
        enum class Status { PENDING, ANSWERED, SKIPPED, CANCELLED }
        var answers by mutableStateOf(AskUserTool.initialAnswers(request))
        var status by mutableStateOf(Status.PENDING)
        var durationMs by mutableLongStateOf(-1L)
        val deferred = CompletableDeferred<String>()
        val canSubmit get() = AskUserTool.canSubmit(request, answers)
        fun update(q: AskQuestion, a: AskAnswer) { if (status == Status.PENDING) answers = answers + (q.id to a) }
    }
    /** v0.1.9 plan mode: the agent's plan, shown for the user to edit before any work starts. The loop waits on [deferred] (true = run the edited plan). */
    class PlanReview(initial: List<String>) : ChatItem() {
        enum class Status { PENDING, APPROVED, CANCELLED }
        val tasks = mutableStateListOf<String>().also { it.addAll(initial) }
        var status by mutableStateOf(Status.PENDING)
        val deferred = CompletableDeferred<Boolean>()
    }
    class Notice(val text: String, val isError: Boolean = false, val kind: Kind = if (isError) Kind.ERROR else Kind.INFO, val count: Int = -1) : ChatItem() {
        /** INTERRUPTED: a turn was cut off (app killed / phone off) and can be resumed; RESUMED: it was. COMPACTED: v0.7 context compaction; LOOP: v0.7 loop detector stopped the turn. PLANNED: v0.8 planner produced a task plan; MCP: v0.8 MCP server connection problem; DESERT: v0.13.5 offline gate refused a send. */
        /** v0.15: VERIFY = completion gate verdict ([count] = CompletionGate.Status ordinal, or [VERIFY_RETRY]); BUDGET = a run budget stopped the turn ([text] = time/cost); FALLBACK = a step moved to the fallback model ([text] = its label). */
        /** v0.16: TEAM = a Chief-mode event; [count] is one of the TEAM_* subtypes and [text] its data (rendered localized by the chat). */
        /** v0.17: ROUTER = a smart-router decision ([text] = "label|provider · model|reason"); LESSON = a lesson was captured ([text] = its error signature, [count] 0 new / 1 updated). BUDGET [text] may also be "daily_cap" / "monthly_cap". */
        /** v0.18: SKILL = an installed skill was attached to the run ([text] = "name|version|reason", [count] 1 = named by the user, 0 = auto-attached). */
        /** v0.2.12: GUARD = the escalation brake ([count] GUARD_LINUX: [text] = the program that needs Linux; GUARD_BRAKE: repeated failures stopped the run). */
        enum class Kind { INFO, WARNING, ERROR, STOPPED, STEP_LIMIT, RESTORED, INTERRUPTED, RESUMED, COMPACTED, LOOP, PLANNED, MCP, DESERT, VERIFY, BUDGET, FALLBACK, TEAM, ROUTER, LESSON, SKILL, GUARD }
        companion object {
            const val VERIFY_RETRY = 9
            /** TEAM subtypes. SELECTED: text = role ids joined by ',' (empty = answered without a team). */
            const val TEAM_SELECTED = 0
            /** text = estimated USD ("" = the price of a role's model is unknown). */
            const val TEAM_ESTIMATE = 1
            /** text = [TeamCost.encode]. */
            const val TEAM_COST = 2
            /** text = "role|title". */
            const val TEAM_REASSIGNED = 3
            /** text = the conflict detail. */
            const val TEAM_CONFLICT = 4
            /** text = "role|title|reason". */
            const val TEAM_FAILED = 5
            /** The planner's graph was unusable (cycle / no worker): the Chief's default graph runs instead. */
            const val TEAM_GRAPH_FALLBACK = 6
            /** text = "role|title". */
            const val TEAM_STARTED = 7
            /** text = "role|title" — the author reworks after a rejected review. */
            const val TEAM_REWORK = 8
            /** v0.2.12 GUARD subtypes. */
            const val GUARD_LINUX = 0
            const val GUARD_BRAKE = 1
        }
    }

    /** v0.7 team mode: the reviewer's verdict on an applied batch (running → ok / issues / failed). */
    class Review(val model: String) : ChatItem() {
        enum class ReviewStatus { RUNNING, OK, ISSUES, FAILED }
        var status by mutableStateOf(ReviewStatus.RUNNING)
        var summary by mutableStateOf("")
        val issues = mutableStateListOf<Reviewer.Issue>()

        fun finish(report: Reviewer.Report?) {
            if (report == null) {
                status = ReviewStatus.FAILED; summary = ""
            } else {
                status = if (report.ok) ReviewStatus.OK else ReviewStatus.ISSUES
                summary = report.summary
                issues.clear(); issues.addAll(report.issues)
            }
        }
    }

    companion object { private var nextKey = 1L }
}
