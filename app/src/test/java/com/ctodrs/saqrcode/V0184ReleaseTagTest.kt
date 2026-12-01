package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.ReleaseCheck
import com.ctodrs.saqrcode.core.agent.ToolRegistry
import com.ctodrs.saqrcode.core.agent.Tools
import org.junit.Assert.*
import org.junit.Test

class V0184ReleaseTagTest {
    private val g = "versionCode = 11\nversionName = \"0.1.9\""
    @Test fun plansTagFromVersion() {
        val p = ReleaseCheck.planTag(ReleaseCheck.check(g, "## [0.1.9] x"), setOf("v0.1.8"))
        assertEquals("v0.1.9", p.tag); assertNull(p.error)
    }
    @Test fun refusesExistingTag() {
        val p = ReleaseCheck.planTag(ReleaseCheck.check(g, "## [0.1.9] x"), setOf("v0.1.9"))
        assertNull(p.tag); assertTrue(p.error!!.contains("already exists"))
    }
    @Test fun refusesFailedCheckAndEmptyRepo() {
        assertNull(ReleaseCheck.planTag(ReleaseCheck.check(g, "## [0.1.8]"), emptySet()).tag)
        assertNull(ReleaseCheck.planTag(ReleaseCheck.check(g, "## [0.1.9] x"), emptySet(), hasCommits = false).tag)
    }
    @Test fun toolIsRegisteredHighRisk() {
        assertEquals(1, Tools.specs.count { it.name == Tools.RELEASE_TAG })
        assertNotNull(ToolRegistry.get(Tools.RELEASE_TAG))
    }
}
