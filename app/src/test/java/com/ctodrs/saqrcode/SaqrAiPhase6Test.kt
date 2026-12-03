package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.AgentRoles
import com.ctodrs.saqrcode.core.agent.MemoryBank
import com.ctodrs.saqrcode.core.agent.delegation.ApprovalRecord
import com.ctodrs.saqrcode.core.agent.delegation.Delegation
import com.ctodrs.saqrcode.core.agent.delegation.DelegationCodec
import com.ctodrs.saqrcode.core.agent.delegation.Mark
import com.ctodrs.saqrcode.core.agent.delegation.TaskLedger
import com.ctodrs.saqrcode.core.agent.delegation.Timeline
import com.ctodrs.saqrcode.core.agent.memory.RoleMemory
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** SAQR AI phase 6: role memory namespaces (isolated, legacy memory.json untouched) and the TaskLedger timeline. */
class SaqrAiPhase6Test {
    @get:Rule val tmp = TemporaryFolder()

    // ---------------------------------------------------------------- role memory

    @Test fun `notes are parsed, capped at two and removed from the report`() {
        val r = RoleMemory.parse("Fixed the crash in Foo.kt.\nROLE_NOTE: gradle cache — run with --offline first\n- ملاحظة الدور: مفتاح: قيمة\nROLE_NOTE: third — dropped")
        assertEquals("Fixed the crash in Foo.kt.", r.report)
        assertEquals(listOf("gradle cache" to "run with --offline first", "مفتاح" to "قيمة"), r.notes)
        assertEquals("plain report", RoleMemory.parse("plain report").report)
        assertTrue(RoleMemory.parse("plain report").notes.isEmpty())
    }

    @Test fun `each role has its own namespace and never sees another's`() {
        val dir = tmp.newFolder("p")
        val dev = RoleMemory.bank(dir, AgentRole.DEVELOPER)!!
        val rev = RoleMemory.bank(dir, AgentRole.REVIEWER)!!
        val (clean, n) = RoleMemory.capture(dev, "Done.\nROLE_NOTE: build — use gradlew assembleDebug")
        assertEquals("Done.", clean); assertEquals(1, n)
        assertTrue(RoleMemory.file(dir, AgentRole.DEVELOPER).isFile)
        assertTrue(RoleMemory.block(AgentRole.DEVELOPER, dev).contains("gradlew assembleDebug"))
        assertEquals("", RoleMemory.block(AgentRole.REVIEWER, rev))
        assertFalse(RoleMemory.file(dir, AgentRole.REVIEWER).exists())
        assertTrue(RoleMemory.canRead(AgentRole.DEVELOPER, AgentRole.DEVELOPER))
        assertFalse(RoleMemory.canRead(AgentRole.REVIEWER, AgentRole.DEVELOPER))
        assertFalse(RoleMemory.canRead(null, AgentRole.DEVELOPER))
        assertNull(RoleMemory.bank(dir, AgentRole.CHIEF)); assertNull(RoleMemory.bank(dir, AgentRole.PLANNER))
        // the shared project memory is not touched by role notes
        assertFalse(File(dir, ".saqr/memory.json").exists())
    }

    @Test fun `secrets never reach a role namespace`() {
        val dir = tmp.newFolder("s")
        val bank = RoleMemory.bank(dir, AgentRole.DEBUGGER)!!
        val (clean, n) = RoleMemory.capture(bank, "ok\nROLE_NOTE: login — token= abcdef123456\nROLE_NOTE: key — Qwerty-Secret-77xx works", "Qwerty-Secret-77xx")
        assertEquals("ok", clean); assertEquals(0, n)
        assertTrue(bank.isEmpty())
    }

    @Test fun `legacy memory json keeps loading and stays byte for byte`() {
        val dir = tmp.newFolder("legacy")
        val saqr = File(dir, ".saqr").apply { mkdirs() }
        val old = JSONObject().put("entries", JSONArray().put(JSONObject().put("key", "stack").put("value", "Kotlin + Compose")
            .put("kind", "decision").put("createdAt", 1L).put("updatedAt", 2L))).toString()
        File(saqr, "memory.json").writeText(old)
        val project = MemoryBank(saqr)
        assertEquals("Kotlin + Compose", project.all.single().value)
        RoleMemory.capture(RoleMemory.bank(dir, AgentRole.TESTER), "r\nROLE_NOTE: tests — ./gradlew test --offline")
        assertEquals(old, File(saqr, "memory.json").readText())
        assertTrue(File(saqr, "roles/tester.json").isFile)
    }

    @Test fun `role sections teach the note line`() {
        assertTrue(AgentRoles.systemSection(AgentRole.DEVELOPER, false).contains("ROLE_NOTE"))
        assertTrue(AgentRoles.systemSection(AgentRole.ANALYST, true).contains("ROLE_NOTE"))
        assertFalse(RoleMemory.hasNamespace(AgentRole.CHIEF))
    }

    // ---------------------------------------------------------------- the ledger timeline

    private var now = 10_000L
    private fun ledger(f: File) = TaskLedger(f, clock = { now })

    @Test fun `the ledger records a timeline that survives a restart`() {
        val f = File(tmp.root, "ledger.json")
        val l = ledger(f)
        val d = l.open("app", "fix the login", intent = "bug_fix").delegation
        assertEquals(Timeline.CREATED, d.timeline.single().kind)
        now += 1000; l.beginAttempt(d.id)
        now += 1000; l.update(d.id) { it.copy(agent = "debugger", step = "reading LoginScreen.kt") }
        now += 1000; l.update(d.id, Delegation.Status.WAITING_APPROVAL) { it.copy(approvals = it.approvals + ApprovalRecord("approval", "edit LoginScreen.kt", now)) }
        now += 1000; l.update(d.id, Delegation.Status.RUNNING) { it.copy(approvals = it.approvals.map { a -> a.copy(resolvedAt = now) }) }
        val kinds = l.get(d.id)!!.timeline.map { it.kind }
        assertEquals(listOf(Timeline.CREATED, Timeline.ATTEMPT, Timeline.AGENT, Timeline.STEP, Timeline.STATUS, Timeline.APPROVAL_ASKED, Timeline.STATUS, Timeline.APPROVAL_DONE), kinds)
        // a new process reads the same file and keeps the timeline; the restart itself is marked
        now += 1000
        val again = ledger(f)
        again.recoverAfterRestart()
        val back = again.get(d.id)!!
        assertEquals(Delegation.Status.INTERRUPTED, back.status)
        assertEquals(Timeline.INTERRUPTED, back.timeline.last().kind)
        assertEquals(kinds.size + 1, back.timeline.size)
        assertEquals(2, JSONObject(f.readText()).getInt("v"))
        assertTrue(again.needsAttention().any { it.id == d.id })
        assertEquals(d.id, again.history("app").first().id)
        assertTrue(again.history("other").isEmpty())
    }

    @Test fun `a version 1 ledger loads without a timeline and gains one on the next change`() {
        val f = File(tmp.root, "v1.json")
        val item = JSONObject().put("id", "d1").put("project", "app").put("goal", "add dark mode").put("status", "queued")
            .put("createdAt", 5_000L).put("updatedAt", 5_000L).put("dedupe", "app|add dark mode")
        f.writeText(JSONObject().put("v", 1).put("items", JSONArray().put(item)).toString())
        val l = ledger(f)
        val d = l.get("d1")!!
        assertTrue(d.timeline.isEmpty())
        l.beginAttempt("d1")
        assertEquals(listOf(Timeline.ATTEMPT), l.get("d1")!!.timeline.map { it.kind })
        // the same request is still recognised as a duplicate after the upgrade
        assertTrue(l.open("app", "Add  dark mode").duplicate)
    }

    @Test fun `the timeline is capped and round-trips through the codec`() {
        var tl = emptyList<Mark>()
        repeat(60) { tl = Timeline.append(tl, listOf(Mark(it + 1L, Timeline.STEP, "step $it"))) }
        assertEquals(Timeline.MAX, tl.size)
        assertEquals("step 59", tl.last().detail)
        val d = Delegation(id = "x", project = "p", goal = "g", dedupeKey = "p|g", createdAt = 1, timeline = tl)
        assertEquals(d, DelegationCodec.decode(JSONObject(DelegationCodec.encode(d).toString())))
    }

    @Test fun `timeline labels read in both languages`() {
        assertEquals("أُنشئت المهمة", Timeline.label(Mark(1, Timeline.CREATED), true))
        assertEquals("Attempt 2", Timeline.label(Mark(1, Timeline.ATTEMPT, "2"), false))
        assertTrue(Timeline.label(Mark(1, Timeline.ERROR, "boom"), false).endsWith("boom"))
    }
}
