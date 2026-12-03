package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.services.ai.Msg
import com.ctodrs.saqrcode.services.ai.ToolCall
import com.ctodrs.saqrcode.services.git.Redact
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// Tool dispatch: file-change batches with approval and checkpoints, ordered/parallel execution, result rows.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

internal suspend fun AgentSession.executeTools(calls: List<ToolCall>, bubble: ChatItem.Assistant) {
    // results also land on the bubble right away, so a restart can rebuild what already ran
    val results = object : HashMap<String, String>() {
        override fun put(key: String, value: String): String? { bubble.results[key] = value; return super.put(key, value) }
    }
    // v0.16 Chief mode: a role only runs the tools of its subset; anything else is refused (and audited)
    val role = currentRole
    val refused = if (role == null) emptySet() else calls.filter { !AgentRoles.allows(role, it.name, mcpSpecs) }.map { it.id }.toSet()
    if (role != null) for (c in calls) if (c.id in refused) {
        results[c.id] = AgentRoles.refusal(role, c.name)
        audit(c.name, ToolRegistry.riskOf(c.name, mcpSpecs) ?: Risk.HIGH, AuditEntry.Decision.BLOCKED, false, 0, "not allowed for role ${role.id}")
    }
    fun scoped(c: ToolCall, path: String, why: String): Nothing {
        audit(c.name, ToolRegistry.riskOf(c.name, mcpSpecs) ?: Risk.HIGH, AuditEntry.Decision.BLOCKED, false, 0,
            "outside role ${role?.id} permissions: ${path.take(120)}")
        throw IllegalArgumentException(why)
    }
    // v0.2.12 turn guards: a question changes nothing, the brake stops everything, phone actions only when asked for
    val guarded = HashSet<String>()
    for (c in calls) if (c.id !in refused) guardRefusal(c)?.let { msg ->
        results[c.id] = msg
        guarded += c.id
        audit(c.name, ToolRegistry.riskOf(c.name, mcpSpecs) ?: Risk.HIGH, AuditEntry.Decision.BLOCKED, false, 0, "turn guard")
    }
    val parsed = calls.filter { it.id !in refused && it.id !in guarded }.map { c -> c to (runCatching { JSONObject(c.argsJson) }.getOrNull()) }

    // 1) Prepare all mutating calls of this turn as one batch.
    val changes = LinkedHashMap<String, FileChange>() // path -> cumulative change
    val changeCallIds = HashMap<String, String>()      // callId -> path
    val moveFrom = HashMap<String, String>()           // callId -> source path of a move_file
    withContext(Dispatchers.IO) {
        for ((c, a) in parsed) {
            if (c.name !in Tools.MUTATING) continue
            if (a == null) { results[c.id] = "Error: invalid JSON arguments (output may have been cut off). Split large files into smaller writes."; continue }
            try {
                val f = Tools.resolve(projectDir, a.optString("path"))
                val rel = Tools.rel(projectDir, f)
                // SAQR AI phase 4: a role's write permissions (Designer = interface files, Analyst = none)
                RoleScope.writeRefusal(role, rel)?.let { scoped(c, rel, it) }
                if (c.name == Tools.MOVE) {
                    val dst = Tools.resolve(projectDir, a.optString("to"))
                    val dstRel = Tools.rel(projectDir, dst)
                    RoleScope.writeRefusal(role, dstRel)?.let { scoped(c, dstRel, it) }
                    val srcNow = changes[rel]?.after ?: if (f.isFile && changes[rel] == null) f.readText() else null
                    val dstTaken = changes[dstRel]?.let { it.after != null } ?: dst.exists()
                    Tools.moveProblem(rel, dstRel, srcNow != null, dstTaken)?.let { throw IllegalArgumentException(it) }
                    // v0.1.96 ownership guard: a move is a delete + a write
                    (OwnerGuard.check(projectDir, rel, srcNow, null, settings.githubUser)
                        ?: OwnerGuard.check(projectDir, dstRel, changes[dstRel]?.after ?: (if (dst.isFile) dst.readText() else null), srcNow, settings.githubUser))
                        ?.let { throw IllegalArgumentException(it) }
                    changes[rel] = FileChange(rel, changes[rel]?.before ?: srcNow, null)
                    changes[dstRel] = FileChange(dstRel, changes[dstRel]?.before, srcNow)
                    changeCallIds[c.id] = dstRel
                    moveFrom[c.id] = rel
                    continue
                }
                val prev = changes[rel]
                // v0.2.12: an existing file is read (or written) in this session before it changes
                val unread = if (prev == null) EditGuard.unreadProblem(c.name, rel, f.isFile, rel in knownFiles) else null
                if (unread != null) { results[c.id] = unread; continue }
                val current = if (prev != null) prev.after else if (f.isFile) f.readText() else null
                val after: String? = when (c.name) {
                    Tools.WRITE -> a.optString("content")
                    Tools.EDIT -> {
                        requireNotNull(current) { "File does not exist: $rel" }
                        Tools.applyEdit(current, a.optString("old_string"), a.optString("new_string"), a.optBoolean("replace_all"))
                    }
                    Tools.MULTI_EDIT -> {
                        requireNotNull(current) { "File does not exist: $rel" }
                        Tools.applyEdits(current, a.optJSONArray("edits") ?: JSONArray())
                    }
                    else -> { requireNotNull(current) { "File does not exist: $rel" }; null }
                }
                OwnerGuard.check(projectDir, rel, current, after, settings.githubUser)?.let { throw IllegalArgumentException(it) }
                changes[rel] = FileChange(rel, prev?.before ?: (if (f.isFile) f.readText() else null), after)
                changeCallIds[c.id] = rel
            } catch (e: Exception) {
                results[c.id] = "Error: ${e.message}"
            }
        }
    }

    var fileDecision = AuditEntry.Decision.AUTO
    if (changes.isNotEmpty()) {
        // v0.2.12: rewriting or deleting a large share of an existing file asks first, even for one file
        val needApproval = settings.approveAll || changes.size >= 2 || EditGuard.needsApproval(changes.values)
        if (needApproval) fileDecision = AuditEntry.Decision.APPROVED
        val first = changes.values.first()
        hooks.onActivity(projectName, step, RunActivity(when { first.isDelete -> RunActivity.Kind.DELETE; first.isNew -> RunActivity.Kind.WRITE; else -> RunActivity.Kind.EDIT },
            first.path.substringAfterLast('/')))
        val approved = if (needApproval) {
            val card = ChatItem.Approval(changes.values.toList())
            items += card
            awaitApproval(card, RunWait.Kind.FILES, changes.keys.joinToString(", "))
        } else true
        if (approved) {
            val user = currentUser
            val point = withContext(Dispatchers.IO) {
                val cp = runCatching {
                    checkpoints.record(user?.key?.toString() ?: "turn", user?.text ?: changes.keys.joinToString(", "), changes.keys)
                }.getOrNull()
                for (ch in changes.values) {
                    val f = File(projectDir, ch.path)
                    if (ch.after == null) f.delete() else { f.parentFile?.mkdirs(); f.writeText(ch.after) }
                }
                cp
            }
            if (point != null && user != null) user.checkpointId = point.id
            touched += changes.keys
            noteApplied(changes.values) // v0.2.12: written files are known; the brake's failure count starts over
            turnTouched += changes.keys // v0.15: the completion gate checks runs that changed files
            if (gateFail != null) fixFiles += changes.keys // v0.17: the fix that turns the gate green becomes a lesson
            projectIndex.invalidate() // v0.17: files changed → next index build re-checks memory file refs
            pendingReview = changes.values.toList() // v0.7 team mode: the reviewer sees this batch
            roleChanges?.addAll(changes.values) // v0.16: the Chief hands these to the role's reviewers
            if (!needApproval) {
                val ch = changes.values.first()
                items += ChatItem.Approval(listOf(ch)).also { it.decision = true; it.durationMs = 0; it.deferred.complete(true) }
            }
            changeCallIds.forEach { (id, path) ->
                val ch = changes[path]!!
                results[id] = when {
                    id in moveFrom -> "Moved ${moveFrom[id]} to $path."
                    ch.after == null -> "Deleted $path."
                    else -> "OK: $path saved (${ch.after.lines().size} lines)."
                }
            }
        } else {
            fileDecision = AuditEntry.Decision.REJECTED
            changeCallIds.keys.forEach { results[it] = "The user REJECTED these changes. Nothing was written. Ask what they would like instead." }
        }
    }
    // v0.15 audit: one line per file call
    for ((c, a) in parsed) {
        if (c.name !in Tools.MUTATING) continue
        val r = results[c.id].orEmpty()
        val d = if (r.startsWith("The user REJECTED")) AuditEntry.Decision.REJECTED else fileDecision.takeIf { c.id in changeCallIds } ?: AuditEntry.Decision.AUTO
        audit(c.name, ToolRegistry.riskOf(c.name) ?: Risk.MEDIUM, d, !LoopDetector.isFailure(r) && d != AuditEntry.Decision.REJECTED, 0,
            a?.optString("path").orEmpty())
    }

    // 2) Run the rest in order — v0.15: consecutive read-only SAFE calls run side by side (max 3),
    // each with its own timeout; results always land in the original call order.
    val rest = parsed.filter { it.first.name !in Tools.MUTATING }
    val batches = if (settings.parallelTools) ParallelPlan.batches(rest.map { it.first.name }) { ToolRegistry.isParallelSafe(it) }
        else rest.indices.map { listOf(it) }
    for (batch in batches) {
        if (batch.size == 1) runOne(rest[batch[0]].first, rest[batch[0]].second, results)
        else runParallel(batch.map { rest[it] }, results)
    }

    // v0.15 LoopDetector v2 evidence: did anything work this step, and which calls failed identically
    if (calls.isNotEmpty()) {
        stepOk += calls.any { c -> results[c.id]?.let { !LoopDetector.isFailure(it) } == true }
        while (stepOk.size > LoopDetector.FAILURE_WINDOW) stepOk.removeAt(0)
        for (c in calls) {
            val r = results[c.id] ?: continue
            if (LoopDetector.isFailure(r)) failPrints += LoopDetector.failurePrint(c, r)
        }
        while (failPrints.size > LoopDetector.FAILURE_WINDOW) failPrints.removeAt(0)
    }

    for (c in calls) history += Msg.ToolResult(c.id, c.name, results[c.id] ?: "Error: not executed")
}

/** One non-file tool call, exactly as before plus the v0.15 registry check, risky-command gate, audit and envelope. */
internal suspend fun AgentSession.runOne(c: ToolCall, a: JSONObject?, results: MutableMap<String, String>) {
    if (c.name == Tools.PLAN) {
        results[c.id] = updatePlan(a)
        audit(c.name, Risk.SAFE, AuditEntry.Decision.AUTO, true, 0, "plan")
        return
    }
    if (c.name == Tools.ASK) {
        // v0.2.12: a card in the wrong language goes back to the model once instead of reaching the user
        askLanguageProblem(a)?.let { problem ->
            results[c.id] = problem
            audit(c.name, Risk.SAFE, AuditEntry.Decision.BLOCKED, false, 0, "ask_user language")
            return
        }
        val t0 = System.currentTimeMillis()
        results[c.id] = askUser(a, c.id)
        audit(c.name, Risk.SAFE, AuditEntry.Decision.AUTO, true, System.currentTimeMillis() - t0, "ask_user")
        return
    }
    val args = a ?: JSONObject()
    val item = ChatItem.Tool(c.name, Tools.summarizeArgs(c.name, args), c.id)
    items += item
    hooks.onActivity(projectName, step, RunActivity.forTool(c.name, item.summary))
    val def = ToolRegistry.resolve(c.name, mcpSpecs)
    var decision = AuditEntry.Decision.AUTO
    val out = try {
        when {
            // v0.15: a name outside the registry (and this turn's MCP list) is refused
            def == null -> { decision = AuditEntry.Decision.BLOCKED; ToolRegistry.unknownToolMessage(c.name) }
            c.name == Tools.GIT_PUSH -> gitPush(args).also { decision = approvalDecision(it) }
            c.name == Tools.RELEASE_TAG -> releaseTag().also { decision = if (it.startsWith("The user REJECTED")) AuditEntry.Decision.REJECTED else approvalDecision(it) }
            c.name == Tools.GIT_COMMIT -> gitCommit(args).also { if (!it.startsWith("Error")) decision = approvalDecision(it) }
            c.name == Tools.PHONE_DO -> phoneDo(args).also { decision = if (it.startsWith("The user REJECTED")) AuditEntry.Decision.REJECTED else AuditEntry.Decision.AUTO }
            c.name == Tools.SCREEN_READ -> screenRead().also { decision = if (it.startsWith("The user REJECTED")) AuditEntry.Decision.REJECTED else AuditEntry.Decision.AUTO }
            // v0.2.12: device and cloud commands count toward the escalation brake like run_command
            c.name == Tools.DEVICE_RUN -> runDevice(args).also { decision = if (it.startsWith("The user REJECTED")) AuditEntry.Decision.REJECTED else AuditEntry.Decision.AUTO; countRun(it) }
            c.name in Tools.CLOUD -> runCloud(c.name, args).also {
                decision = if (it.startsWith("The user REJECTED")) AuditEntry.Decision.REJECTED else AuditEntry.Decision.AUTO
                if (c.name == Tools.CLOUD_RUN && decision != AuditEntry.Decision.REJECTED) countRun(it)
            }
            // v0.1.96: app changes wait for the user's tap (reading and in-app navigation do not)
            c.name == Tools.APP -> appControlGated(args).also { decision = if (it.startsWith("The user REJECTED")) AuditEntry.Decision.REJECTED else AuditEntry.Decision.AUTO }
            c.name == Tools.RUN -> {
                val (o, d) = guardedRun(args) // v0.2.12: verifier sanity, Linux check and the failure brake
                if (d != AuditEntry.Decision.REJECTED && d != AuditEntry.Decision.BLOCKED) runCommands++
                decision = d; o
            }
            settings.parallelTools && def.parallelSafe -> timedReadOnly(c.name, args, def)
            else -> runTool(c.name, args)
        }
    } catch (e: CancellationException) { throw e } catch (e: Exception) { item.ok = false; "Error: " + Redact.text(e.message ?: e.toString(), settings.githubToken) }
    finishRow(item, c, args, out, def?.risk ?: Risk.HIGH, decision, results)
}

/** A batch of parallel-safe calls: rows appear in order, work runs concurrently, results keep the order. */
internal suspend fun AgentSession.runParallel(batch: List<Pair<ToolCall, JSONObject?>>, results: MutableMap<String, String>) {
    val rows = batch.map { (c, a) ->
        ChatItem.Tool(c.name, Tools.summarizeArgs(c.name, a ?: JSONObject()), c.id).also { items += it }
    }
    hooks.onActivity(projectName, step, RunActivity.forTool(batch.first().first.name, rows.first().summary))
    val outs = ParallelPlan.mapBounded(batch) { (c, a) ->
        val def = ToolRegistry.get(c.name)!!
        try { timedReadOnly(c.name, a ?: JSONObject(), def) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { "Error: " + Redact.text(e.message ?: e.toString(), settings.githubToken) }
    }
    batch.forEachIndexed { i, (c, a) ->
        finishRow(rows[i], c, a ?: JSONObject(), outs[i], Risk.SAFE, AuditEntry.Decision.AUTO, results)
    }
}

internal fun AgentSession.approvalDecision(out: String) =
    if (out.startsWith("The user REJECTED")) AuditEntry.Decision.REJECTED else AuditEntry.Decision.APPROVED

/** Shared tail of every non-file call: row state, untrusted envelope, result, audit. */
internal fun AgentSession.finishRow(item: ChatItem.Tool, c: ToolCall, args: JSONObject, out: String, risk: Risk, decision: AuditEntry.Decision, results: MutableMap<String, String>,
                      role: String? = currentRole?.id) {
    val failed = LoopDetector.isFailure(out)
    if (failed) item.ok = false
    item.durationMs = System.currentTimeMillis() - item.createdAt
    item.result = out
    // v0.15: web and MCP output reaches the model inside an UNTRUSTED CONTENT envelope
    results[c.id] = if (settings.untrustedMarking) Untrusted.maybeWrap(c.name, untrustedSource(c.name, args), out) else out
    val d = if (decision == AuditEntry.Decision.AUTO && out.startsWith("Blocked")) AuditEntry.Decision.BLOCKED else decision
    audit(c.name, risk, d, item.ok && !failed && d != AuditEntry.Decision.REJECTED, item.durationMs, item.summary, role)
    markDirty()
}

internal fun AgentSession.untrustedSource(name: String, a: JSONObject): String = when (name) {
    Tools.WEB_FETCH -> a.optString("url")
    Tools.WEB_SEARCH -> "web search \"" + a.optString("query").take(80) + "\""
    else -> "MCP tool $name"
}
