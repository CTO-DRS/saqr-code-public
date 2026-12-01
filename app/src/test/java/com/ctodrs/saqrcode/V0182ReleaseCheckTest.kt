package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.ReleaseCheck
import org.junit.Assert.*
import org.junit.Test

class V0182ReleaseCheckTest {
    private val g = """versionCode = 12
        versionName = "0.1.9" """
    @Test fun ok() {
        val r = ReleaseCheck.check(g, "## [0.1.9] — x", 11)
        assertTrue(r.problems.toString(), r.ok); assertEquals("0.1.9", r.version); assertEquals(12, r.code)
        assertTrue(ReleaseCheck.describe(r).startsWith("Release check OK"))
    }
    @Test fun problems() {
        assertFalse(ReleaseCheck.check(g, "## [0.1.8]", 11).ok)
        assertFalse(ReleaseCheck.check(g, "## [0.1.9]", 12).ok)
        assertFalse(ReleaseCheck.check(g, null).ok)
        assertFalse(ReleaseCheck.check("nothing", "x").ok)
        assertFalse(ReleaseCheck.check(g, "## [0.1.9]", null, listOf("a.jks")).ok)
    }
    @Test fun secretNames() {
        assertTrue(ReleaseCheck.looksSecret("release.jks")); assertTrue(ReleaseCheck.looksSecret(".env")); assertFalse(ReleaseCheck.looksSecret("Main.kt"))
    }
}
