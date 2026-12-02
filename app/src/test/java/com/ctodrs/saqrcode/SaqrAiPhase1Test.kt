package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.AgentRuns
import com.ctodrs.saqrcode.core.agent.RunActivity
import com.ctodrs.saqrcode.core.agent.RunEffect
import com.ctodrs.saqrcode.core.agent.RunInfo
import com.ctodrs.saqrcode.core.agent.RunOutcome
import com.ctodrs.saqrcode.core.agent.RunWait
import com.ctodrs.saqrcode.core.agent.Subtask
import com.ctodrs.saqrcode.core.agent.SubtaskStatus
import com.ctodrs.saqrcode.core.agent.TaskGraph
import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.core.agent.orchestra.AgentBoard
import com.ctodrs.saqrcode.core.agent.orchestra.AgentState
import com.ctodrs.saqrcode.core.agent.orchestra.AgentStates
import com.ctodrs.saqrcode.core.agent.orchestra.Board
import com.ctodrs.saqrcode.core.agent.orchestra.SaqrEvent
import com.ctodrs.saqrcode.core.agent.orchestra.SaqrEventLog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** SAQR AI phase 1 «الرؤية والمتابعة»: states, events, board and RunInfo — and no change to how a run executes. */
class SaqrAiPhase1Test {

    private fun events(fx: List<RunEffect>) = fx.filterIsInstance<RunEffect.Emit>().map { it.event }

    // ---------------------------------------------------------------- states

    @Test fun `live state is derived from activity and wait`() {
        assertEquals(AgentState.THINKING, AgentStates.of(RunActivity.THINKING, null))
        assertEquals(AgentState.WORKING, AgentStates.of(RunActivity.forTool(Tools.WRITE, "a.kt"), null))
        assertEquals(AgentState.PLANNING, AgentStates.of(RunActivity.forTool("planner", ""), null))
        assertEquals(AgentState.PLANNING, AgentStates.of(RunActivity.forTool("chief", ""), null))
        assertEquals(AgentState.PLANNING, AgentStates.of(RunActivity(RunActivity.Kind.PLAN), null))
        assertEquals(AgentState.WAITING_APPROVAL, AgentStates.of(RunActivity.THINKING, RunWait(RunWait.Kind.PUSH, "git push")))
        assertEquals(AgentState.RECOVERING, AgentStates.of(RunActivity.THINKING, null, recovering = true))
    }

    @Test fun `subtask and outcome states`() {
        assertEquals(AgentState.WAITING_AGENT, AgentStates.of(SubtaskStatus.PENDING, depsDone = false))
        assertEquals(AgentState.IDLE, AgentStates.of(SubtaskStatus.PENDING, depsDone = true))
        assertEquals(AgentState.WORKING, AgentStates.of(SubtaskStatus.RUNNING, true))
        assertEquals(AgentState.PAUSED, AgentStates.of(SubtaskStatus.BLOCKED, true))
        assertEquals(AgentState.COMPLETED, AgentStates.of(RunOutcome.Kind.DONE))
        assertEquals(AgentState.FAILED, AgentStates.of(RunOutcome.Kind.ERROR))
        // a stop, budget or step limit leaves the task resumable
        listOf(RunOutcome.Kind.STOPPED, RunOutcome.Kind.BUDGET, RunOutcome.Kind.STEP_LIMIT).forEach { assertEquals(AgentState.PAUSED, AgentStates.of(it)) }
        assertEquals(10, AgentState.entries.size)
        AgentState.entries.forEach { assertTrue(it.label(true).isNotBlank()); assertTrue(it.label(false).isNotBlank()); assertEquals(it, AgentState.from(it.id)) }
    }

    @Test fun `agent names fall back to Saqr`() {
        assertEquals("صقر", AgentStates.agentName("", true))
        assertEquals("Saqr", AgentStates.agentName("nope", false))
        assertEquals(AgentRole.DEVELOPER.displayName(true), AgentStates.agentName("developer", true))
    }

    // ---------------------------------------------------------------- RunInfo

    @Test fun `RunInfo old constructor still works and new fields default`() {
        val r = RunInfo("p", 5)
        assertEquals("", r.taskId); assertEquals("", r.agent); assertNull(r.delegationId); assertEquals(-1, r.progress)
        assertEquals("p@5", r.key)
        assertEquals("t1", r.copy(taskId = "t1").key)
        assertFalse(r.awaitingApproval)
        assertEquals(AgentState.THINKING, r.state)
    }

    // ---------------------------------------------------------------- AgentRuns emits events, service effects unchanged

    @Test fun `a classic run emits the expected event sequence`() {
        val m = AgentRuns()
        val start = m.start("p", 100)
        assertTrue(events(start).isEmpty()) // start itself is unchanged; the task id comes next
        var ev = events(m.task("p", "t-1", "build login", resumed = false, now = 101))
        assertEquals(SaqrEvent.TaskStarted("p", "t-1", "build login", false, 101), ev.single())

        ev = events(m.activity("p", 1, RunActivity.forTool(Tools.WRITE, "src/Login.kt"), now = 102))
        val su = ev.single() as SaqrEvent.StepUpdated
        assertEquals("t-1", su.taskId); assertEquals(AgentState.WORKING, su.state); assertEquals(1, su.step); assertTrue("Login.kt" in su.label)

        val w = RunWait(RunWait.Kind.PUSH, "git push origin main")
        ev = events(m.waiting("p", w, now = 103))
        assertEquals("push", (ev.single() as SaqrEvent.ApprovalRequired).kind)
        assertTrue(m.get("p")!!.awaitingApproval)

        ev = events(m.resumed("p", now = 104))
        assertTrue(ev.single() is SaqrEvent.TaskResumed)
        assertTrue(m.resumed("p").isEmpty()) // twice is still a no-op

        val fin = m.finish("p", RunOutcome(RunOutcome.Kind.DONE, "done"), now = 105)
        assertEquals(SaqrEvent.TaskCompleted("p", "t-1", "done", 105), events(fin).single())
        assertTrue(RunEffect.StopService in fin) // the service effects are exactly as before
        assertTrue(m.finish("p", RunOutcome(RunOutcome.Kind.DONE)).isEmpty())
    }

    @Test fun `stop pauses, error fails, and nothing is emitted for unknown projects`() {
        val m = AgentRuns()
        m.start("a", 0); m.task("a", "ta", "g", false, 0)
        assertTrue(events(m.finish("a", RunOutcome(RunOutcome.Kind.STOPPED))).single() is SaqrEvent.TaskPaused)
        m.start("b", 0)
        val failed = events(m.finish("b", RunOutcome(RunOutcome.Kind.ERROR, "boom"))).single() as SaqrEvent.TaskFailed
        assertEquals("b@0", failed.taskId) // no task id named: the run key stands in
        assertTrue(m.task("zzz", "x", "g", false, 0).isEmpty())
        assertTrue(m.agent("zzz", "developer", "s", "t", 0).isEmpty())
        assertTrue(m.graph("zzz", TaskGraph(emptyList()), 0).isEmpty())
    }

    @Test fun `team role and graph flow into RunInfo and events`() {
        val m = AgentRuns()
        m.start("p", 0); m.task("p", "t", "goal", true, 0)
        assertEquals(AgentState.RECOVERING, m.get("p")!!.state)
        val a = events(m.agent("p", "developer", "s2", "Write the screen", 1)).single() as SaqrEvent.AgentAssigned
        assertEquals("developer", a.agent); assertEquals("developer", m.get("p")!!.agent); assertFalse(m.get("p")!!.recovering)
        val g = TaskGraph(listOf(
            Subtask("s1", "Research", AgentRole.RESEARCH, status = SubtaskStatus.DONE),
            Subtask("s2", "Write the screen", AgentRole.DEVELOPER, listOf("s1"), status = SubtaskStatus.RUNNING),
            Subtask("s3", "Review", AgentRole.REVIEWER, listOf("s2")),
        ))
        val p = events(m.graph("p", g, 2)).single() as SaqrEvent.PlanUpdated
        assertEquals(33, p.progress); assertEquals(33, m.get("p")!!.progress)
        assertEquals(listOf(AgentState.COMPLETED, AgentState.WORKING, AgentState.WAITING_AGENT), p.steps.map { it.state })
        // the step event carries the role that holds the run
        val su = events(m.activity("p", 3, RunActivity.THINKING)).single { it is SaqrEvent.StepUpdated } as SaqrEvent.StepUpdated
        assertEquals("developer", su.agent)
    }

    // ---------------------------------------------------------------- the board

    @Test fun `board folds a team task`() {
        val t = "t"
        val b = AgentBoard.fold(listOf(
            SaqrEvent.TaskStarted("p", t, "goal", false, 1),
            SaqrEvent.AgentAssigned("p", t, "research", "s1", "Look up", 2),
            SaqrEvent.PlanUpdated("p", t, listOf(
                com.ctodrs.saqrcode.core.agent.orchestra.PlanStep("s1", "Look up", "research", AgentState.WORKING),
                com.ctodrs.saqrcode.core.agent.orchestra.PlanStep("s2", "Build", "developer", AgentState.WAITING_AGENT, listOf("s1")),
            ), 0, 3),
            SaqrEvent.ApprovalRequired("p", t, "push", "git push", 4),
        ))
        val v = b.forProject("p")!!
        assertEquals(AgentState.WAITING_APPROVAL, v.state); assertEquals("git push", v.approval)
        assertEquals(AgentState.WAITING_APPROVAL, v.agents["research"]!!.state)
        assertEquals(AgentState.WAITING_AGENT, v.agents["developer"]!!.state)
        assertEquals("research", v.current!!.agent)
        val done = AgentBoard.fold(listOf(SaqrEvent.TaskResumed("p", t, 5), SaqrEvent.TaskCompleted("p", t, "ok", 6)), b).forProject("p")!!
        assertEquals(AgentState.COMPLETED, done.state); assertNull(done.approval); assertFalse(done.active)
        assertTrue(done.agents.values.all { it.state.finished })
    }

    @Test fun `board keeps live tasks and prunes old finished ones`() {
        var b = Board()
        b = AgentBoard.reduce(b, SaqrEvent.TaskStarted("live", "L", "g", false, 0))
        repeat(AgentBoard.KEEP_FINISHED + 5) { i ->
            b = AgentBoard.reduce(b, SaqrEvent.TaskStarted("p", "t$i", "g", false, i.toLong()))
            b = AgentBoard.reduce(b, SaqrEvent.TaskCompleted("p", "t$i", "", i.toLong()))
        }
        assertTrue("L" in b.tasks)
        assertEquals(AgentBoard.KEEP_FINISHED, b.tasks.values.count { !it.active })
        assertEquals("t${AgentBoard.KEEP_FINISHED + 4}", b.forProject("p")!!.taskId)
    }

    @Test fun `delegation id is kept once known`() {
        val b = AgentBoard.fold(listOf(
            SaqrEvent.TaskStarted("p", "t", "g", false, 0, delegationId = "d-1"),
            SaqrEvent.StepUpdated("p", "t", "", 1, "x", AgentState.WORKING, 1),
        ))
        assertEquals("d-1", b.tasks["t"]!!.delegationId)
    }

    // ---------------------------------------------------------------- the log

    @Test fun `event log is ordered, bounded and isolates listeners`() {
        val log = SaqrEventLog(capacity = 3)
        val seen = ArrayList<Long>()
        val off = log.subscribe { seen += it.seq }
        log.subscribe { error("broken listener") } // must not break append
        repeat(5) { log.append(SaqrEvent.TaskResumed("p", "t", it.toLong())) }
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), seen)
        assertEquals(listOf(3L, 4L, 5L), log.snapshot().map { it.seq })
        assertEquals(listOf(5L), log.since(4).map { it.seq })
        off(); log.append(SaqrEvent.TaskResumed("p", "t", 9))
        assertEquals(5, seen.size); assertEquals(6L, log.lastSeq)
    }

    // ---------------------------------------------------------------- wiring (source checks: the engine only reports, never waits on the UI)

    private val src = listOf("src/main/java", "app/src/main/java").map(::File).first { it.exists() }
    private fun read(p: String) = File(src, "com/ctodrs/saqrcode/$p").readText()

    @Test fun `engine reports task, agent and graph through hooks`() {
        assertTrue("hooks.onTask(" in read("core/agent/AgentSessionTurns.kt"))
        val team = read("core/agent/AgentSessionTeam.kt")
        assertTrue("hooks.onAgent(" in team); assertTrue("hooks.onGraph(" in team)
        val rt = read("service/AgentRuntime.kt")
        assertTrue("is RunEffect.Emit" in rt); assertTrue("AgentBoard.reduce" in rt)
    }

    @Test fun `orchestra package stays pure Kotlin`() {
        File(src, "com/ctodrs/saqrcode/core/agent/orchestra").listFiles()!!.filter { it.extension == "kt" }.forEach {
            assertFalse("${it.name} imports android", it.readText().contains("import android"))
        }
    }
}
