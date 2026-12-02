package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.AgentRuns
import com.ctodrs.saqrcode.core.agent.AppControl
import com.ctodrs.saqrcode.core.agent.RunEffect
import com.ctodrs.saqrcode.core.agent.delegation.Briefs
import com.ctodrs.saqrcode.core.agent.delegation.ChildPort
import com.ctodrs.saqrcode.core.agent.delegation.Delegation
import com.ctodrs.saqrcode.core.agent.delegation.DelegationCodec
import com.ctodrs.saqrcode.core.agent.delegation.DelegationMachine
import com.ctodrs.saqrcode.core.agent.delegation.DelegationView
import com.ctodrs.saqrcode.core.agent.delegation.Delegator
import com.ctodrs.saqrcode.core.agent.delegation.ParentChat
import com.ctodrs.saqrcode.core.agent.delegation.TaskLedger
import com.ctodrs.saqrcode.core.agent.orchestra.SaqrEvent
import com.ctodrs.saqrcode.core.agent.routing.CapabilityRouter
import com.ctodrs.saqrcode.core.agent.routing.RouteContext
import com.ctodrs.saqrcode.core.agent.routing.RouteHint
import java.io.File
import java.nio.file.Files
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SAQR AI phase 3 «الدمج والتفويض»: delegation with a fake child session (the "mock model" of the
 * spec: the child's turns are scripted through the same hooks the real session calls), the durable
 * ledger, restart recovery, de-duplication and the parent's view.
 */
class SaqrAiPhase3Test {

    /** A scripted project session: records what the delegator asked of it. */
    private class FakePort(val projects: Set<String> = setOf("site", "app")) : ChildPort {
        val starts = ArrayList<Pair<String, String>>()
        val resumes = ArrayList<String>()
        val stops = ArrayList<String>()
        val busy = HashSet<String>()
        var startOk = true
        var resumeOk = false
        override fun projectExists(project: String) = project in projects
        override fun busy(project: String) = project in busy
        override fun start(project: String, prompt: String): Boolean { if (startOk) starts += project to prompt; return startOk }
        override fun resume(project: String): Boolean { if (resumeOk) resumes += project; return resumeOk }
        override fun stop(project: String) { stops += project }
    }

    private var clock = 1_000_000L
    private fun tmp(): File = Files.createTempDirectory("ledger").toFile().resolve("agent/ledger.json")
    private fun ledger(f: File) = TaskLedger(f, clock = { clock })
    private fun setup(f: File = tmp(), port: FakePort = FakePort()): Triple<Delegator, FakePort, File> = Triple(Delegator(ledger(f), port), port, f)

    // ---------------------------------------------------------------- the happy path

    @Test fun `delegate starts the child with a focused brief and follows the run to completion`() {
        val (dl, port, _) = setup()
        val out = dl.delegate("site", "أضف تذييلاً للموقع", requirements = listOf("رابط للتواصل"), constraints = listOf("لا مكتبات جديدة"), intent = "edit", roles = listOf("developer"))
        assertTrue(out is Delegator.Outcome.Started)
        val d = out.delegation!!
        assertEquals(Delegation.Status.RUNNING, d.status); assertEquals(1, d.attempts); assertEquals(1, d.epoch)
        assertEquals(1, port.starts.size)
        val prompt = port.starts[0].second
        assertTrue(prompt.startsWith("[SAQR AI · تفويض ${d.id}]"))
        assertTrue(prompt.contains("أضف تذييلاً للموقع") && prompt.contains("- رابط للتواصل") && prompt.contains("- لا مكتبات جديدة"))

        // the child's run, reported through the same hooks the real session calls
        assertEquals(d.id, dl.onTurnStart("site")!!.id)
        dl.onTask("site", "t-42")
        dl.onProgress("site", "developer", "Implement the request", 40)
        dl.onWaiting("site", "approval", "2 files", clock)
        var now = dl.ledger.get(d.id)!!
        assertEquals(Delegation.Status.WAITING_APPROVAL, now.status); assertEquals("t-42", now.childTaskId); assertEquals(40, now.progress)
        assertEquals("2 files", now.pendingApproval!!.detail)
        dl.onResumed("site", clock + 5)
        now = dl.ledger.get(d.id)!!
        assertEquals(Delegation.Status.RUNNING, now.status); assertNull(now.pendingApproval); assertEquals(1, now.approvals.size) // the approval is kept, resolved
        dl.onTurnEnd("site", "DONE", "Footer added.", clock + 9)
        now = dl.ledger.get(d.id)!!
        assertEquals(Delegation.Status.COMPLETED, now.status); assertEquals("Footer added.", now.result); assertEquals(100, now.progress)
    }

    // ---------------------------------------------------------------- never twice

    @Test fun `the same request is not run twice, live or just finished`() {
        val (dl, port, _) = setup()
        val first = dl.delegate("site", "Add a footer").delegation!!
        dl.onTurnStart("site")
        val again = dl.delegate("site", "  add   a FOOTER!! ")
        assertTrue(again is Delegator.Outcome.Duplicate); assertEquals(first.id, again.delegation!!.id)
        assertEquals(1, port.starts.size)
        dl.onTurnEnd("site", "DONE", "ok", clock)
        clock += 60_000
        assertTrue(dl.delegate("site", "Add a footer") is Delegator.Outcome.Duplicate) // finished a minute ago
        clock += TaskLedger.DEDUPE_WINDOW_MS
        assertTrue(dl.delegate("site", "Add a footer") is Delegator.Outcome.Started)   // later it is a new request
        assertEquals(2, port.starts.size)
        // a different project is a different request
        assertTrue(dl.delegate("app", "Add a footer") is Delegator.Outcome.Started)
    }

    @Test fun `an attempt only starts from a non-live state and stale reports are ignored`() {
        val (dl, _, _) = setup()
        val d = dl.delegate("site", "Fix the build").delegation!!
        assertNull(dl.ledger.beginAttempt(d.id))                                  // already live
        assertTrue(dl.resume(d.id) is Delegator.Outcome.Refused)
        assertTrue(dl.retry(d.id) is Delegator.Outcome.Refused)
        assertNull(dl.ledger.update(d.id, Delegation.Status.COMPLETED, epoch = 0)) // an older attempt
        assertEquals(Delegation.Status.RUNNING, dl.ledger.get(d.id)!!.status)
    }

    @Test fun `a user's own turn in the project is never taken for a delegation`() {
        val (dl, port, _) = setup()
        assertNull(dl.onTurnStart("site"))
        dl.onTurnEnd("site", "DONE", "user's answer", clock)
        assertTrue(dl.ledger.all().isEmpty()); assertTrue(port.starts.isEmpty())
    }

    // ---------------------------------------------------------------- one at a time per project

    @Test fun `a busy project queues delegations and starts them in order`() {
        val (dl, port, _) = setup()
        port.busy += "site"
        val a = dl.delegate("site", "Task A"); val b = dl.delegate("site", "Task B")
        assertTrue(a is Delegator.Outcome.Queued && b is Delegator.Outcome.Queued)
        assertTrue(port.starts.isEmpty())
        port.busy -= "site"
        dl.onTurnEnd("site", "DONE", "", clock) // the user's own turn ended
        assertEquals(listOf("site"), port.starts.map { it.first }); assertTrue(port.starts[0].second.contains("Task A"))
        dl.onTurnStart("site"); dl.onTurnEnd("site", "DONE", "A done", clock)
        assertEquals(2, port.starts.size); assertTrue(port.starts[1].second.contains("Task B"))
        assertEquals(Delegation.Status.COMPLETED, dl.ledger.get(a.delegation!!.id)!!.status)
        assertEquals(Delegation.Status.RUNNING, dl.ledger.get(b.delegation!!.id)!!.status)
    }

    // ---------------------------------------------------------------- after the app is killed

    @Test fun `after a restart live work is interrupted, then resumed once with a new attempt`() {
        val f = tmp()
        val (dl, _, _) = setup(f)
        val d = dl.delegate("site", "Long refactor").delegation!!
        dl.onTurnStart("site"); dl.onWaiting("site", "approval", "5 files", clock)

        // a new process: a fresh ledger read from disk
        val port2 = FakePort().apply { resumeOk = true }
        val dl2 = Delegator(ledger(f), port2)
        val recovered = dl2.recover()
        assertEquals(listOf(d.id), recovered.map { it.id })
        val r = dl2.ledger.get(d.id)!!
        assertEquals(Delegation.Status.INTERRUPTED, r.status)
        assertEquals(1, r.approvals.size); assertFalse(r.approvals[0].pending) // kept, not lost; no longer pending
        assertTrue(dl2.recover().isEmpty())                                   // recovering twice changes nothing

        val out = dl2.resume(d.id)
        assertTrue(out is Delegator.Outcome.Started)
        assertEquals(listOf("site"), port2.resumes); assertTrue(port2.starts.isEmpty()) // the child's own resume, not a second run
        assertEquals(2, out.delegation!!.attempts); assertEquals(2, out.delegation!!.epoch)
        assertTrue(dl2.resume(d.id) is Delegator.Outcome.Refused)             // already running again
        assertNull(dl2.ledger.update(d.id, Delegation.Status.COMPLETED, epoch = 1)) // the dead attempt cannot finish it
    }

    @Test fun `resume without a resumable child turn continues with a fresh brief`() {
        val (dl, port, _) = setup()
        val d = dl.delegate("site", "Write tests").delegation!!
        dl.onTurnStart("site")
        assertTrue(dl.pause(d.id)); assertEquals(listOf("site"), port.stops)
        dl.onTurnEnd("site", "STOPPED", "", clock)
        assertEquals(Delegation.Status.PAUSED, dl.ledger.get(d.id)!!.status)
        assertTrue(dl.resume(d.id) is Delegator.Outcome.Started)
        assertTrue(port.starts.last().second.contains("Continue this task"))
    }

    // ---------------------------------------------------------------- failures

    @Test fun `failed work is retried, a refused start fails clearly, cancel stops it for good`() {
        val (dl, port, _) = setup()
        val d = dl.delegate("site", "Deploy preview").delegation!!
        dl.onTurnStart("site"); dl.onTurnEnd("site", "ERROR", "network down", clock)
        assertEquals(Delegation.Status.FAILED, dl.ledger.get(d.id)!!.status); assertEquals("network down", dl.ledger.get(d.id)!!.error)
        assertTrue(dl.retry(d.id) is Delegator.Outcome.Started); assertEquals(2, dl.ledger.get(d.id)!!.attempts)
        dl.onTurnStart("site")
        assertTrue(dl.cancel(d.id)); assertEquals(listOf("site"), port.stops)
        dl.onTurnEnd("site", "STOPPED", "", clock)                       // the stop's own report changes nothing
        assertEquals(Delegation.Status.CANCELLED, dl.ledger.get(d.id)!!.status)
        assertFalse(dl.cancel(d.id))

        port.startOk = false
        val r = dl.delegate("app", "Offline work")
        assertTrue(r is Delegator.Outcome.Refused)
        assertEquals(Delegation.Status.FAILED, dl.ledger.get(r.delegation!!.id)!!.status)
    }

    @Test fun `refuses what is not a project`() {
        val (dl, port, _) = setup()
        assertTrue(dl.delegate("nope", "x") is Delegator.Outcome.Refused)
        assertTrue(dl.delegate(ParentChat.NAME, "x") is Delegator.Outcome.Refused)
        assertTrue(dl.delegate("site", "  ") is Delegator.Outcome.Refused)
        assertTrue(port.starts.isEmpty()); assertTrue(dl.ledger.all().isEmpty())
    }

    // ---------------------------------------------------------------- the ledger itself

    @Test fun `ledger survives a broken file and round-trips every field`() {
        val f = tmp(); f.parentFile.mkdirs(); f.writeText("{ not json")
        val l = ledger(f)
        assertTrue(l.all().isEmpty()); assertTrue(File(f.path + ".bad").isFile)
        val d = l.open("site", "Goal", listOf("r1"), listOf("c1"), "edit", listOf("developer", "reviewer")).delegation
        l.beginAttempt(d.id)
        l.update(d.id, Delegation.Status.WAITING_APPROVAL, 1) { it.copy(agent = "developer", step = "s", progress = 30) }
        val back = ledger(f).get(d.id)!!
        assertEquals(l.get(d.id), back)
        assertEquals(back, DelegationCodec.decode(JSONObject(DelegationCodec.encode(back).toString())))
        assertNull(DelegationCodec.decode(JSONObject().put("id", "x"))) // broken entries are dropped, never guessed
    }

    @Test fun `illegal moves are refused`() {
        assertFalse(DelegationMachine.allowed(Delegation.Status.COMPLETED, Delegation.Status.RUNNING))
        assertFalse(DelegationMachine.allowed(Delegation.Status.CANCELLED, Delegation.Status.QUEUED))
        assertFalse(DelegationMachine.allowed(Delegation.Status.QUEUED, Delegation.Status.COMPLETED))
        assertTrue(DelegationMachine.allowed(Delegation.Status.FAILED, Delegation.Status.QUEUED))
        val l = ledger(tmp())
        val d = l.open("site", "g").delegation
        assertNull(l.update(d.id, Delegation.Status.COMPLETED))
    }

    @Test fun `ledger keeps unfinished work when it prunes`() {
        val l = ledger(tmp())
        val ids = (1..TaskLedger.MAX_ITEMS).map { l.open("site", "goal $it").delegation.id }
        ids.take(5).forEach { l.update(it, Delegation.Status.CANCELLED) }
        clock += 1
        l.open("site", "one more")
        assertEquals(TaskLedger.MAX_ITEMS, l.all().size)
        assertTrue(l.all().count { !it.status.terminal } == TaskLedger.MAX_ITEMS - 4)
    }

    @Test fun `the parent is told about finished work exactly once`() {
        val (dl, _, f) = setup()
        val d = dl.delegate("site", "Add a page").delegation!!
        dl.onTurnStart("site"); dl.onTurnEnd("site", "DONE", "Page added at /about.", clock)
        val told = dl.ledger.takeUnreported()
        assertEquals(listOf(d.id), told.map { it.id })
        val text = Briefs.report(told)!!
        assertTrue(text.contains(d.id) && text.contains("'site'") && text.contains("Page added at /about."))
        assertTrue(dl.ledger.takeUnreported().isEmpty())
        assertTrue(ledger(f).takeUnreported().isEmpty()) // durable
    }

    // ---------------------------------------------------------------- the parent's view and the router hint

    @Test fun `cards offer what the state allows`() {
        fun d(s: Delegation.Status) = Delegation(id = "d1", project = "site", goal = "g", status = s, dedupeKey = "k", createdAt = 1)
        assertEquals(listOf(DelegationView.Action.APPROVE, DelegationView.Action.REJECT, DelegationView.Action.OPEN),
            DelegationView.actions(d(Delegation.Status.WAITING_APPROVAL), inlineApproval = true))
        assertEquals(listOf(DelegationView.Action.OPEN), DelegationView.actions(d(Delegation.Status.WAITING_APPROVAL), inlineApproval = false))
        assertEquals(listOf(DelegationView.Action.RESUME, DelegationView.Action.CANCEL), DelegationView.actions(d(Delegation.Status.INTERRUPTED), false))
        assertEquals(listOf(DelegationView.Action.RETRY, DelegationView.Action.OPEN), DelegationView.actions(d(Delegation.Status.FAILED), false))
        val old = d(Delegation.Status.COMPLETED).copy(id = "old", updatedAt = 0)
        val live = d(Delegation.Status.RUNNING).copy(id = "live", updatedAt = 0)
        assertEquals(listOf("live"), DelegationView.visible(listOf(old, live), DelegationView.RECENT_MS + 10).map { it.id })
        Delegation.Status.entries.forEach { assertTrue(DelegationView.statusLabel(it, true).isNotBlank()) }
    }

    @Test fun `router hint tells the parent model to delegate or to ask`() {
        val projects = listOf("site", "app")
        val del = RouteHint.forParent(CapabilityRouter.route(RouteContext("Fix the crash in site login", true, projects = projects)))!!
        assertTrue(del.contains("handoff") && del.contains("'site'"))
        val ask = RouteHint.forParent(CapabilityRouter.route(RouteContext("أصلح الخطأ في تسجيل الدخول", true, projects = projects)))!!
        assertTrue(ask.contains("على أي مشروع أعمل؟"))
        assertNull(RouteHint.forParent(CapabilityRouter.route(RouteContext("مرحبا", true, projects = projects))))
        assertTrue(RouteHint.forParent(CapabilityRouter.route(RouteContext("delete the project site", true, projects = projects)))!!.contains("confirm"))
    }

    // ---------------------------------------------------------------- wiring

    @Test fun `a delegated run carries its delegation id into the events`() {
        val m = AgentRuns()
        m.start("site", 10)
        m.bind("site", "dX")
        val fx = m.task("site", "t1", "goal", false, 11)
        val ev = fx.filterIsInstance<RunEffect.Emit>().map { it.event }.filterIsInstance<SaqrEvent.TaskStarted>().single()
        assertEquals("dX", ev.delegationId)
        assertEquals("dX", m.get("site")!!.delegationId)
    }

    @Test fun `app_control handoff delegates when the app can, and falls back otherwise`() {
        var asked: List<Any>? = null
        val t = object : AppControl.Target {
            override fun get(key: String): String? = null
            override fun set(key: String, value: String) {}
            override fun open(screen: String) = true
            override fun projects() = listOf("site")
            override fun delegate(project: String, request: String, requirements: List<String>, constraints: List<String>): String? {
                asked = listOf(project, request, requirements, constraints); return "Delegated as d1"
            }
        }
        val a = JSONObject().put("action", "handoff").put("project", "site").put("request", "add a footer")
            .put("requirements", org.json.JSONArray(listOf("a link"))).put("constraints", "- no new libraries\n- keep the colours")
        assertEquals("Delegated as d1", AppControl.handle(a, t))
        assertEquals(listOf("site", "add a footer", listOf("a link"), listOf("no new libraries", "keep the colours")), asked)
    }
}
