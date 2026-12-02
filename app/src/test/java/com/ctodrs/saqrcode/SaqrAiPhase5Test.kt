package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.cloud.CloudControl
import com.ctodrs.saqrcode.core.agent.cloud.CloudControl.Deny
import com.ctodrs.saqrcode.core.agent.cloud.CloudControl.Grant
import com.ctodrs.saqrcode.core.agent.cloud.CloudControl.Kind
import com.ctodrs.saqrcode.core.agent.cloud.CloudHub
import com.ctodrs.saqrcode.features.chat.ui.components.CloudHubLabels
import com.ctodrs.saqrcode.services.cloud.CloudExecResult
import com.ctodrs.saqrcode.services.cloud.CloudFile
import com.ctodrs.saqrcode.services.cloud.CloudLedger
import com.ctodrs.saqrcode.services.cloud.CloudLimits
import com.ctodrs.saqrcode.services.cloud.CloudSandbox
import com.ctodrs.saqrcode.services.cloud.CloudWorkspace
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** SAQR AI phase 5: CloudHub (one shared machine) and CloudControl (one controller, user first, stale leases dead). */
class SaqrAiPhase5Test {
    @get:Rule val tmp = TemporaryFolder()

    private var now = 1_000_000L
    private fun ctl() = CloudControl(clock = { now }, agentTtlMs = 60_000, userTtlMs = 120_000)
    private fun ok(g: Grant) = (g as Grant.Ok).lease
    private fun denied(g: Grant) = (g as Grant.Denied).reason

    // ---------------------------------------------------------------- control ownership

    @Test fun `one controller at a time and the holder renews its own lease`() {
        val c = ctl()
        val a = ok(c.acquireAgent("p", "p", AgentRole.DEVELOPER))
        assertEquals(Deny.BUSY, denied(c.acquireAgent("p", "other", AgentRole.DEVELOPER)))
        val again = ok(c.acquireAgent("p", "p", null))
        assertEquals(a.epoch, again.epoch)
        assertTrue(c.valid(again))
        // another resource is independent
        assertNotNull(ok(c.acquireAgent("q", "other", AgentRole.DEVELOPER)))
    }

    @Test fun `the user takes control at once and old leases never come back`() {
        val c = ctl()
        val a = ok(c.acquireAgent("p", "p", AgentRole.DEVELOPER))
        val u = c.takeByUser("p")
        assertEquals(Kind.USER, u.kind)
        assertFalse(c.valid(a))
        assertEquals(Deny.USER_HAS_CONTROL, denied(c.acquireAgent("p", "p", AgentRole.DEVELOPER)))
        assertEquals(Deny.STALE, denied(c.renew(a)))
        assertFalse(c.release(a))
        assertTrue(c.release(u))
        val b = ok(c.acquireAgent("p", "p", AgentRole.DEVELOPER))
        assertTrue(b.epoch > u.epoch)
        assertFalse(c.valid(a)); assertFalse(c.valid(u))
        val actions = c.history("p").map { it.action }
        assertTrue(actions.containsAll(listOf(CloudControl.ACQUIRED, CloudControl.PREEMPTED, CloudControl.DENIED, CloudControl.RELEASED)))
    }

    @Test fun `only roles with cloud tools may control`() {
        assertTrue(CloudControl.mayControl(null))
        assertTrue(CloudControl.mayControl(AgentRole.DEVELOPER))
        for (r in listOf(AgentRole.RESEARCH, AgentRole.REVIEWER, AgentRole.SECURITY, AgentRole.ARCHITECT, AgentRole.ANALYST,
            AgentRole.DESIGNER, AgentRole.TESTER, AgentRole.DEPLOYMENT, AgentRole.CHIEF, AgentRole.PLANNER))
            assertFalse(r.id, CloudControl.mayControl(r))
        val c = ctl()
        assertEquals(Deny.ROLE, denied(c.acquireAgent("p", "p", AgentRole.REVIEWER)))
        assertNull(c.holder("p"))
    }

    @Test fun `leases expire, renew extends, and an expired holder cannot act`() {
        val c = ctl()
        val a = ok(c.acquireAgent("p", "p", AgentRole.DEVELOPER))
        now += 50_000
        val r = ok(c.renew(a))
        now += 50_000
        assertTrue(c.valid(r))            // renewed: 100 s after start, still inside 60 s of the renew
        now += 20_000
        assertFalse(c.valid(r))           // expired
        assertNull(c.holder("p"))
        assertTrue(c.history("p").any { it.action == CloudControl.EXPIRED })
        val b = ok(c.acquireAgent("p", "other", AgentRole.DEVELOPER))
        assertFalse(c.valid(r)); assertTrue(c.valid(b))
        assertEquals(Deny.STALE, denied(c.renew(r)))
    }

    @Test fun `hand over, revoke and cancel`() {
        val c = ctl()
        val a = ok(c.acquireAgent("p", "p", AgentRole.DEVELOPER))
        assertEquals(Deny.ROLE, denied(c.handOver(a, "x", Kind.AGENT, AgentRole.REVIEWER)))
        val u = ok(c.handOver(a, CloudControl.USER, Kind.USER))
        assertFalse(c.valid(a)); assertTrue(c.valid(u))
        assertEquals(Deny.STALE, denied(c.handOver(a, "y", Kind.AGENT, AgentRole.DEVELOPER)))
        c.revoke("p", "disconnected")
        assertFalse(c.valid(u)); assertNull(c.holder("p"))
        assertTrue(c.history("p").map { it.action }.containsAll(listOf(CloudControl.HANDED_OVER, CloudControl.REVOKED)))
    }

    // ---------------------------------------------------------------- the hub

    private class SlowSandbox(var block: Boolean = false, var out: String = "hello SECRET") : CloudSandbox {
        var closed = 0; var execs = 0
        var during: () -> Unit = {}
        override suspend fun upload(files: List<CloudFile>) {}
        override suspend fun exec(command: String, timeoutSec: Int, onLine: (String) -> Unit): CloudExecResult {
            execs++
            onLine(out)
            during()
            if (block) awaitCancellation()
            return CloudExecResult(0, out, false, 1_000)
        }
        override suspend fun close() { closed++ }
    }

    private fun hub(sb: SlowSandbox): Pair<CloudHub, () -> CloudWorkspace> {
        val dir = tmp.newFolder(); java.io.File(dir, "a.txt").writeText("x")
        val ledger = CloudLedger(java.io.File(tmp.root, "l${System.nanoTime()}.json"))
        val h = CloudHub(ctl(), clock = { now })
        return h to { CloudWorkspace({ sb }, ledger, CloudLimits(), dir, { it.replace("SECRET", "***") }, { now }) }
    }

    @Test fun `one shared machine, live redacted output and a view the UI reads`() = runBlocking {
        val sb = SlowSandbox()
        val (h, make) = hub(sb)
        val w1 = h.attach("p", make); val w2 = h.attach("p", make)
        assertSame(w1, w2)
        val out = h.agentCall("p", "p", AgentRole.DEVELOPER, "cloud_run: echo SECRET") { w, on -> w.run("echo", 30, on) }
        assertTrue(out.contains("hello ***") && !out.contains("SECRET"))
        val v = h.view("p")!!
        assertEquals(CloudHub.Status.IDLE, v.status)
        assertEquals("cloud_run: echo ***", v.command)
        assertTrue(v.output.contains("hello ***") && !v.output.contains("SECRET"))
        assertEquals(Kind.AGENT, v.controllerKind); assertEquals("developer", v.role)
    }

    @Test fun `user take-over reaches the agent at its next safe point`() = runBlocking {
        val sb = SlowSandbox()
        val (h, make) = hub(sb)
        h.attach("p", make)
        sb.during = { h.userTake("p") }
        val out = h.agentCall("p", "p", null, "cloud_run: make") { w, on -> w.run("make", 30, on) }
        assertTrue(out.endsWith(CloudHub.PREEMPTED_NOTE))
        sb.during = {}
        val next = h.agentCall("p", "p", null, "cloud_run: make") { w, on -> w.run("make", 30, on) }
        assertTrue(next.contains("user has taken control"))
        assertEquals(1, sb.execs)                    // the refused call never reached the machine
        assertNotNull(h.deniedFor("p", "p", null))
        assertTrue(h.userHandBack("p"))
        assertNull(h.deniedFor("p", "p", null))
        assertNotNull(h.deniedFor("p", "p", AgentRole.REVIEWER))
        // the user's own command only while holding control
        assertTrue(h.userRun("p", "ls").startsWith("Error: take control"))
        h.userTake("p")
        assertTrue(h.userRun("p", "ls").contains("hello ***"))
    }

    @Test fun `stop cancels the running command`() = runBlocking {
        val sb = SlowSandbox(block = true)
        val (h, make) = hub(sb)
        h.attach("p", make)
        val call = async { h.agentCall("p", "p", null, "cloud_run: sleep 999") { w, on -> w.run("sleep 999", 30, on) } }
        var n = 0
        while (h.view("p")?.running != true && n++ < 200) delay(5)
        assertTrue(h.view("p")!!.running)
        assertTrue(h.stop("p"))
        assertEquals(CloudHub.STOPPED_NOTE, call.await())
        assertFalse(h.view("p")!!.running)
        assertTrue(h.control.history("p").any { it.action == "stopped" })
        assertFalse(h.stop("p"))
    }

    @Test fun `turn end closes the machine unless the user holds it, and idle machines close`() = runBlocking {
        val sb = SlowSandbox()
        val (h, make) = hub(sb)
        h.attach("p", make)
        h.agentCall("p", "p", null, "x") { w, on -> w.run("x", 30, on) }
        h.endTurn("p", "p")
        assertEquals(1, sb.closed); assertEquals(CloudHub.Status.CLOSED, h.view("p")!!.status); assertNull(h.workspace("p"))
        // user holds it: kept open after the agent's turn
        h.attach("p", make)
        h.agentCall("p", "p", null, "x") { w, on -> w.run("x", 30, on) }
        h.userTake("p")
        h.endTurn("p", "p")
        assertNotNull(h.workspace("p"))
        // five idle minutes close it anyway
        now += 301_000
        h.sweepIdle()
        assertNull(h.workspace("p")); assertEquals(2, sb.closed)
        assertNull(h.control.holder("p"))
    }

    @Test fun `labels for the card`() {
        val v = CloudHub.View("p", CloudHub.Status.RUNNING, "p", Kind.AGENT, "developer", "make", 0)
        assertEquals("يعمل", CloudHubLabels.status(v, true))
        assertTrue(CloudHubLabels.controller(v, false).startsWith("In control: "))
        assertEquals("المتحكّم: أنت", CloudHubLabels.controller(v.copy(controllerKind = Kind.USER), true))
        assertEquals("1:05", CloudHubLabels.elapsed(0, 65_000))
        assertEquals("1:00:01", CloudHubLabels.elapsed(0, 3_601_000))
    }
}
