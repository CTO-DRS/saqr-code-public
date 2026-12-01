package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.services.cloud.CloudTests
import org.junit.Assert.*
import org.junit.Test

class V0185CloudFixTest {
    @Test fun jsOnlyProjectGetsSyntaxCheck() {
        assertNull(CloudTests.detect(setOf("app.js", "AGENTS.md")))
        assertTrue(CloudTests.fallback(setOf("app.js", "AGENTS.md"))!!.contains("node --check"))
    }
    @Test fun pythonFallbackAndNothing() {
        assertTrue(CloudTests.fallback(setOf("x.py"))!!.contains("compileall"))
        assertNull(CloudTests.fallback(setOf("notes.md")))
    }
    @Test fun gradleInstallsJdkFirst() {
        assertTrue(CloudTests.detect(setOf("gradlew"))!!.contains("apt-get install"))
    }
    @Test fun toolTextSaysDebianNotAlpine() {
        val d = Tools.specs.first { it.name == Tools.CLOUD_RUN }.description
        assertTrue(d.contains("Debian") && d.contains("apt-get"))
    }
}
