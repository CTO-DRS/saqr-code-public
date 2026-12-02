package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.AgentRoles
import com.ctodrs.saqrcode.core.agent.Chief
import com.ctodrs.saqrcode.core.agent.RoleScope
import com.ctodrs.saqrcode.core.agent.ToolRegistry
import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.core.agent.routing.CapabilityRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** SAQR AI phase 4: the DESIGNER and ANALYST roles, and tool / permission isolation per role. */
class SaqrAiPhase4Test {

    private val all = AgentRole.entries.toSet()

    // ---------------------------------------------------------------- the two new roles

    @Test fun `designer is an interface worker without side-effect tools`() {
        val d = AgentRole.DESIGNER
        assertEquals("designer", d.id); assertEquals(AgentRole.Kind.WORKER, d.kind); assertFalse(d.mcp)
        assertTrue(d.tools.containsAll(listOf(Tools.READ, Tools.WRITE, Tools.EDIT, Tools.LINT)))
        for (t in listOf(Tools.RUN, Tools.DELETE, Tools.GIT_COMMIT, Tools.GIT_PUSH, Tools.APP, Tools.BROWSER) + Tools.CLOUD)
            assertFalse(t, AgentRoles.allows(d, t))
        assertTrue(d.tools.all { it in ToolRegistry.names })
        assertTrue(AgentRoles.specs(d, emptyList()).none { it.name == Tools.RUN })
    }

    @Test fun `analyst is strictly read-only`() {
        val a = AgentRole.ANALYST
        assertEquals("analyst", a.id); assertEquals(AgentRole.Kind.READER, a.kind); assertTrue(a.readOnly); assertFalse(a.mcp)
        assertTrue(a.tools.all { it in ToolRegistry.names && ToolRegistry.get(it)!!.readOnly })
        for (t in Tools.MUTATING + setOf(Tools.RUN, Tools.GIT_PUSH, Tools.MEMORY_SAVE)) assertFalse(t, AgentRoles.allows(a, t))
        assertTrue(AgentRoles.readerAllows(a, Tools.READ))
        assertFalse(AgentRoles.readerAllows(a, Tools.WRITE))
    }

    @Test fun `older roles keep their tools`() {
        assertTrue(AgentRoles.allows(AgentRole.DEVELOPER, Tools.RUN))
        assertTrue(AgentRoles.allows(AgentRole.DEVELOPER, Tools.DELETE))
        assertTrue(AgentRoles.allows(AgentRole.DEPLOYMENT, Tools.GIT_PUSH))
        for (r in all - AgentRole.DESIGNER - AgentRole.ANALYST) assertTrue(r.id, RoleScope.forbiddenTools(r).isEmpty())
    }

    @Test fun `both roles can be switched off and show their permissions`() {
        assertTrue(AgentRole.DESIGNER in AgentRoles.toggleable && AgentRole.ANALYST in AgentRoles.toggleable)
        assertFalse(AgentRole.DESIGNER in AgentRoles.enabled(setOf("designer")))
        assertTrue(AgentRoles.systemSection(AgentRole.DESIGNER, true).contains("interface files only"))
        assertTrue(AgentRoles.systemSection(AgentRole.ANALYST, false).contains("strictly read-only"))
        assertFalse(AgentRoles.systemSection(AgentRole.DEVELOPER, false).contains("Permissions:"))
    }

    // ---------------------------------------------------------------- write permissions

    @Test fun `interface paths`() {
        for (p in listOf(
            "app/src/main/java/com/x/features/home/ui/screens/HomeScreen.kt", "app/src/main/java/com/x/designsystem/theme/Color.kt",
            "app/src/main/res/values/colors.xml", "app/src/main/res/values-ar/strings.xml", "app/src/main/res/drawable/ic_logo.xml",
            "web/styles/main.css", "index.html", "assets/logo.svg", "src/components/Button.tsx",
        )) assertTrue(p, RoleScope.isInterfacePath(p))
        for (p in listOf(
            "app/src/main/java/com/x/data/Repository.kt", "app/src/main/java/com/x/viewmodel/HomeVm.kt", "app/build.gradle.kts",
            "app/src/main/AndroidManifest.xml", ".github/workflows/ci.yml", "release/keys.tar.enc", "docs/RELEASE_KEYS.md",
            "app/src/main/java/com/x/core/agent/ui/Card.kt", "app/release.jks", "src/ui/.env", "README.md", "app/src/main/res/raw/data.json", "",
        )) assertFalse(p, RoleScope.isInterfacePath(p))
    }

    @Test fun `write refusals per role`() {
        assertNull(RoleScope.writeRefusal(AgentRole.DESIGNER, "app/src/main/res/values/colors.xml"))
        assertNotNull(RoleScope.writeRefusal(AgentRole.DESIGNER, "app/src/main/java/com/x/data/Repository.kt"))
        assertNotNull(RoleScope.writeRefusal(AgentRole.ANALYST, "app/src/main/res/values/colors.xml"))
        // roles without a scope and the classic loop (no role) are unchanged
        assertNull(RoleScope.writeRefusal(AgentRole.DEVELOPER, "app/build.gradle.kts"))
        assertNull(RoleScope.writeRefusal(null, "anything.kt"))
    }

    // ---------------------------------------------------------------- staffing

    @Test fun `design and analysis are staffed with the new roles and fall back when switched off`() {
        assertEquals(listOf(AgentRole.DESIGNER, AgentRole.REVIEWER), Chief.select(Chief.Intent.DESIGN, "new colours").roles)
        assertEquals(listOf(AgentRole.DEVELOPER, AgentRole.REVIEWER), Chief.select(Chief.Intent.DESIGN, "new colours", all - AgentRole.DESIGNER).roles)
        assertEquals(listOf(AgentRole.ANALYST), Chief.select(Chief.Intent.ANALYSIS, "the error log").roles)
        assertEquals(listOf(AgentRole.RESEARCH), Chief.select(Chief.Intent.ANALYSIS, "the error log", all - AgentRole.ANALYST).roles)
        assertTrue(Chief.select(Chief.Intent.ANALYSIS, "the error log", all - AgentRole.ANALYST - AgentRole.RESEARCH).noTeam)
        assertEquals(AgentRole.DESIGNER, Chief.select(Chief.Intent.DESIGN, "x").mainWorker)
    }

    @Test fun `default graphs for the new roles`() {
        val g = Chief.defaultGraph(Chief.select(Chief.Intent.DESIGN, "new colours"), arabic = true)
        assertEquals(listOf(AgentRole.DESIGNER, AgentRole.REVIEWER), g.tasks.map { it.role })
        assertEquals("صمّم الواجهة ونفّذها", g.tasks[0].title)
        assertEquals(listOf(g.tasks[0].id), g.tasks[1].dependsOn)
        val a = Chief.defaultGraph(Chief.select(Chief.Intent.ANALYSIS, "the error log"), arabic = false)
        assertEquals(listOf(AgentRole.ANALYST), a.tasks.map { it.role })
        assertEquals("Analyse the material", a.tasks[0].title)
    }

    @Test fun `team intent refines clear requests only`() {
        fun c(i: Chief.Intent, amb: Boolean = false) = Chief.Classification(i, amb, "t")
        assertEquals(Chief.Intent.DESIGN, CapabilityRouter.teamIntent(c(Chief.Intent.EDIT), "change the colours of the home screen"))
        assertEquals(Chief.Intent.DESIGN, CapabilityRouter.teamIntent(c(Chief.Intent.EDIT), "غيّر ألوان الواجهة الرئيسية"))
        assertEquals(Chief.Intent.EDIT, CapabilityRouter.teamIntent(c(Chief.Intent.EDIT), "fix the login validation logic"))
        assertEquals(Chief.Intent.ANALYSIS, CapabilityRouter.teamIntent(c(Chief.Intent.QUESTION), "حلل سجل الأخطاء"))
        assertEquals(Chief.Intent.ANALYSIS, CapabilityRouter.teamIntent(c(Chief.Intent.QUESTION), "analyze the crash report"))
        // ambiguous stays with the Chief's own path (the model or a question decides)
        assertEquals(Chief.Intent.EDIT, CapabilityRouter.teamIntent(c(Chief.Intent.EDIT, amb = true), "change the colours"))
        // mixed signals and other intents are left alone
        assertEquals(Chief.Intent.EDIT, CapabilityRouter.teamIntent(c(Chief.Intent.EDIT), "design a pdf report"))
        assertEquals(Chief.Intent.BUG_FIX, CapabilityRouter.teamIntent(c(Chief.Intent.BUG_FIX), "the ui crashes"))
    }
}
