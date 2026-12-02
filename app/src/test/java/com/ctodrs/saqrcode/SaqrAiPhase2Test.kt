package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.Chief
import com.ctodrs.saqrcode.core.agent.routing.ApprovalNeed
import com.ctodrs.saqrcode.core.agent.routing.Capability
import com.ctodrs.saqrcode.core.agent.routing.CapabilityRouter
import com.ctodrs.saqrcode.core.agent.routing.Clarification
import com.ctodrs.saqrcode.core.agent.routing.RouteContext
import com.ctodrs.saqrcode.core.agent.routing.Venue
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** SAQR AI phase 2 «التوجيه الذكي»: extended intents and the CapabilityRouter, Arabic and English, including ambiguity. */
class SaqrAiPhase2Test {

    private val projects = listOf("saqr-code", "wasl-chat", "tafqit")
    private fun chat(text: String, ps: List<String> = projects) =
        CapabilityRouter.route(RouteContext(text, fromChat = true, projects = ps, recentProject = "wasl-chat"))
    private fun inProject(text: String, p: String = "tafqit") =
        CapabilityRouter.route(RouteContext(text, fromChat = false, currentProject = p, projects = projects))

    // ---------------------------------------------------------------- the old intents are untouched

    @Test fun `classic classification and model parsing unchanged`() {
        assertEquals(Chief.Intent.EDIT, Chief.classify("add a button to the toolbar").intent)
        assertEquals(Chief.Intent.BUG_FIX, Chief.classify("fix the crash on startup").intent)
        assertEquals(Chief.Intent.NEW_PROJECT, Chief.classify("build me an app for notes").intent)
        // the cheap model can only pick the six team intents
        assertNull(Chief.parseIntent("chat"))
        assertNull(Chief.parseIntent("analysis"))
        assertEquals(Chief.Intent.EDIT, Chief.parseIntent("edit"))
        assertEquals(6, Chief.Intent.entries.count { it.modelChoice })
        assertTrue(Chief.CLASSIFY_SYSTEM.contains("multi_stage") && !Chief.CLASSIFY_SYSTEM.contains("app_control"))
        listOf("chat", "app_control", "cloud", "design", "analysis").forEach { assertEquals(it, Chief.Intent.from(it)!!.id) }
    }

    @Test fun `new intents staff the right team`() {
        assertTrue(Chief.select(Chief.Intent.CHAT, "hi").noTeam)
        assertTrue(Chief.select(Chief.Intent.APP_CONTROL, "dark mode").noTeam)
        assertTrue(Chief.select(Chief.Intent.CLOUD, "run it on the cloud").noTeam)
        // phase 4 staffs the specialised roles (were Developer / Research in phase 2)
        assertEquals(listOf(AgentRole.DESIGNER, AgentRole.REVIEWER), Chief.select(Chief.Intent.DESIGN, "new colours").roles)
        assertEquals(listOf(AgentRole.ANALYST), Chief.select(Chief.Intent.ANALYSIS, "the sales numbers").roles)
    }

    // ---------------------------------------------------------------- capabilities

    @Test fun `small talk stays in the parent chat`() {
        listOf("مرحبا", "السلام عليكم", "hello", "thanks!").forEach {
            val r = chat(it)
            assertEquals(it, Capability.CHAT, r.capability); assertEquals(Venue.PARENT, r.venue); assertTrue(r.roles.isEmpty()); assertFalse(r.needsApproval)
        }
    }

    @Test fun `app settings go to app_control with its card, only from the chat`() {
        listOf("غيّر الثيم إلى الداكن", "switch to dark mode", "افتح الإعدادات").forEach {
            val r = chat(it)
            assertEquals(it, Capability.APP_CONTROL, r.capability); assertEquals(ApprovalNeed.APP_CARD, r.approval); assertEquals(Venue.PARENT, r.venue)
        }
        // inside a project the same words are about the project's own code
        val p = inProject("غيّر الثيم إلى الداكن")
        assertEquals(Capability.CODE, p.capability); assertEquals("tafqit", p.project)
        // a settings *screen* in code is code, not the app's settings
        assertEquals(Capability.CODE, chat("add a settings screen", listOf("tafqit")).capability)
    }

    @Test fun `cloud computer requests run on the cloud and ask about cost`() {
        listOf("شغّل الاختبارات على الكمبيوتر السحابي", "take a desktop screenshot of the cloud computer").forEach {
            val r = chat(it)
            assertEquals(it, Capability.CLOUD, r.capability); assertEquals(Venue.CLOUD, r.venue); assertEquals(ApprovalNeed.COST, r.approval)
        }
    }

    @Test fun `a named project is delegated with the Chief's team`() {
        val r = chat("Fix the crash in wasl-chat login screen")
        assertEquals(Chief.Intent.BUG_FIX, r.intent); assertEquals(Capability.CODE, r.capability)
        assertEquals(Venue.PROJECT, r.venue); assertEquals("wasl-chat", r.project); assertTrue(r.delegates)
        assertTrue(AgentRole.DEBUGGER in r.roles); assertTrue(AgentRole.SECURITY in r.roles) // "login" brings Security
        assertNull(r.clarify)
    }

    @Test fun `no project named among several - ask which, recent first`() {
        val r = chat("أصلح الخطأ في تسجيل الدخول")
        assertEquals(Venue.PROJECT, r.venue); assertNull(r.project); assertFalse(r.delegates)
        val c = r.clarify!!
        assertEquals(Clarification.Reason.WHICH_PROJECT, c.reason)
        assertEquals("على أي مشروع أعمل؟", c.question)
        assertEquals("project:wasl-chat", c.options.first().first)
        assertEquals("new", c.options.last().first)
        assertTrue(r.confidence <= 50)
        // the user's tap settles it
        val again = CapabilityRouter.route(RouteContext("أصلح الخطأ في تسجيل الدخول", true, projects = projects, recentProject = "wasl-chat"),
            pick = CapabilityRouter.answer(c.options[1].first))
        assertEquals(c.options[1].second, again.project); assertNull(again.clarify); assertTrue(again.delegates)
    }

    @Test fun `one project needs no question, a new project needs no target`() {
        val one = chat("add a settings screen", listOf("tafqit"))
        assertEquals("tafqit", one.project); assertNull(one.clarify)
        val fresh = chat("build me an app for notes")
        assertEquals(Chief.Intent.NEW_PROJECT, fresh.intent); assertNull(fresh.project); assertNull(fresh.clarify)
        assertTrue(AgentRole.PLANNER in fresh.roles && AgentRole.ARCHITECT in fresh.roles)
        assertNull(chat("add a settings screen", emptyList()).clarify) // nothing to choose from
    }

    // ---------------------------------------------------------------- ambiguity

    @Test fun `answer or change - asked, unless the model settled it`() {
        val r = inProject("can you add a login button?")
        assertEquals(Clarification.Reason.ANSWER_OR_CHANGE, r.clarify!!.reason)
        assertEquals("change", r.clarify!!.options.first().first)
        assertTrue(r.confidence < 50)
        val m = CapabilityRouter.route(RouteContext("can you add a login button?", false, "tafqit", projects), modelIntent = Chief.Intent.EDIT)
        assertNull(m.clarify); assertEquals(Chief.Intent.EDIT, m.intent); assertEquals(70, m.confidence)
        // a non-team intent from the model is ignored
        assertTrue(CapabilityRouter.route(RouteContext("can you add a login button?", false, "tafqit", projects), modelIntent = Chief.Intent.CHAT).needsClarification)
    }

    @Test fun `explain or fix - in Arabic and English`() {
        val ar = inProject("لماذا يظهر هذا الخطأ؟")
        assertEquals(Clarification.Reason.EXPLAIN_OR_FIX, ar.clarify!!.reason)
        assertEquals("تريد أن أشرح سبب الخطأ أم أصلحه؟", ar.clarify!!.question)
        val en = inProject("why does it crash?")
        assertEquals(Clarification.Reason.EXPLAIN_OR_FIX, en.clarify!!.reason)
        assertEquals("Should I explain the error or fix it?", en.clarify!!.question)
        val explained = CapabilityRouter.route(RouteContext("why does it crash?", false, "tafqit", projects), pick = CapabilityRouter.answer("explain"))
        assertEquals(Chief.Intent.QUESTION, explained.intent); assertNull(explained.clarify); assertTrue(explained.roles.isEmpty())
        val fixed = CapabilityRouter.route(RouteContext("why does it crash?", false, "tafqit", projects), pick = CapabilityRouter.answer("fix"))
        assertEquals(Chief.Intent.BUG_FIX, fixed.intent); assertTrue(AgentRole.DEBUGGER in fixed.roles)
    }

    // ---------------------------------------------------------------- design, analysis, research

    @Test fun `design in a project goes to the project, a design question stays in the chat`() {
        val p = inProject("غيّر ألوان الشاشة الرئيسية")
        assertEquals(Chief.Intent.DESIGN, p.intent); assertEquals(Venue.PROJECT, p.venue)
        assertEquals(listOf(AgentRole.DESIGNER, AgentRole.REVIEWER), p.roles) // phase 4
        val q = chat("what colors go well with gold?")
        assertEquals(Capability.DESIGN, q.capability); assertEquals(Venue.PARENT, q.venue); assertNull(q.clarify)
    }

    @Test fun `analysis of documents stays in the parent with the reader role`() {
        listOf("حلّل ملف PDF المرفق ولخّص أهم النتائج", "analyze this csv and give me a report").forEach {
            val r = chat(it)
            assertEquals(it, Capability.ANALYSIS, r.capability); assertEquals(Venue.PARENT, r.venue); assertNull(r.clarify)
            assertEquals(listOf(AgentRole.ANALYST), r.roles) // phase 4
        }
    }

    @Test fun `research question from the chat`() {
        val r = chat("what's the latest version of Kotlin?")
        assertEquals(Capability.RESEARCH, r.capability); assertEquals(Venue.PARENT, r.venue); assertTrue(AgentRole.RESEARCH in r.roles)
    }

    // ---------------------------------------------------------------- approvals and role switches

    @Test fun `destructive requests always ask`() {
        assertEquals(ApprovalNeed.DESTRUCTIVE, chat("delete the project tafqit").approval)
        assertEquals(ApprovalNeed.DESTRUCTIVE, inProject("انشر الإصدار الجديد").approval)
        assertEquals(ApprovalNeed.NONE, inProject("add a settings screen").approval)
    }

    @Test fun `role switches are honoured`() {
        val r = CapabilityRouter.route(RouteContext("fix the crash on startup", false, "tafqit", projects,
            enabledRoles = AgentRole.entries.toSet() - AgentRole.DEBUGGER))
        assertFalse(AgentRole.DEBUGGER in r.roles); assertTrue(AgentRole.DEVELOPER in r.roles)
    }

    // ---------------------------------------------------------------- project names

    @Test fun `project names are matched loosely but safely`() {
        assertEquals("saqr-code", CapabilityRouter.mentionedProject("work on Saqr Code please", projects))
        assertEquals("notes-app", CapabilityRouter.mentionedProject("fix notes-app now", listOf("notes", "notes-app")))
        assertEquals("تفقيط", CapabilityRouter.mentionedProject("عدّل تفقيط", listOf("تفقيط", "وصل")))
        assertNull(CapabilityRouter.mentionedProject("open ab", listOf("ab")))       // too short to trust
        assertNull(CapabilityRouter.mentionedProject("a tafqitx thing", projects))  // no partial word for short names
    }

    @Test fun `router stays pure Kotlin`() {
        val src = listOf("src/main/java", "app/src/main/java").map(::File).first { it.exists() }
        File(src, "com/ctodrs/saqrcode/core/agent/routing").listFiles()!!.filter { it.extension == "kt" }.forEach {
            assertFalse(it.name, it.readText().contains("import android"))
        }
    }
}
