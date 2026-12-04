package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.services.cloud.CloudLive
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.2.15 · live video for the cloud computer (noVNC through the proxy's "live" route). */
class V0215Test {
    private val routes = setOf("stop", "start", "live")

    @Test fun supportedOnlyWithLiveRoute() {
        assertTrue(CloudLive.supported(routes))
        assertFalse(CloudLive.supported(setOf("stop", "start")))
        assertFalse(CloudLive.supported(emptySet()))
    }

    @Test fun parsesOnlyHttpsVncLinks() {
        assertEquals("https://6080-x.daytonaproxy01.eu/vnc.html?autoconnect=true",
            CloudLive.parseUrl(JSONObject().put("url", "https://6080-x.daytonaproxy01.eu/vnc.html?autoconnect=true")))
        assertNull(CloudLive.parseUrl(JSONObject().put("url", "http://6080-x.daytonaproxy01.eu/vnc.html")))
        assertNull(CloudLive.parseUrl(JSONObject().put("url", "https://evil.example/page")))
        assertNull(CloudLive.parseUrl(JSONObject().put("error", "live 502")))
        assertNull(CloudLive.parseUrl(null))
    }

    @Test fun wantedNeedsEverything() {
        assertTrue(CloudLive.wanted(true, routes, desktopUp = true, paused = false, rewinding = false))
        assertFalse(CloudLive.wanted(false, routes, true, false, false))
        assertFalse(CloudLive.wanted(true, setOf("stop"), true, false, false))
        assertFalse(CloudLive.wanted(true, routes, false, false, false))
        assertFalse(CloudLive.wanted(true, routes, true, true, false))
        assertFalse(CloudLive.wanted(true, routes, true, false, true))
    }

    @Test fun linkRefreshRules() {
        val now = 10_000_000L
        assertTrue(CloudLive.needsLink(null, 0, now, false, false))
        assertFalse(CloudLive.needsLink("u", now - 60_000, now, false, false))
        assertTrue(CloudLive.needsLink("u", now - CloudLive.TTL_MS - 1, now, false, false))
        assertTrue(CloudLive.needsLink("u", now, now, true, false))
    }

    private val main = listOf("src/main", "app/src/main").map(::File).first { it.exists() }
    private fun src(path: String) = File(main, "java/com/ctodrs/saqrcode/$path").readText()

    @Test fun wiredThroughProviderWorkspaceAndWindow() {
        assertTrue(src("services/cloud/ProxyCloudProvider.kt").contains("/s/\$id/live"))
        assertTrue(src("services/cloud/CloudWorkspace.kt").contains("suspend fun liveUrl(control: Boolean)"))
        assertTrue(src("core/agent/cloud/CloudHub.kt").contains("suspend fun liveUrl(resource: String, control: Boolean)"))
        val view = src("features/home/ui/screens/CloudDesktopView.kt")
        assertTrue(view.contains("LiveVideo(feed, liveUrl, modifier)"))
        val live = src("features/home/ui/screens/CloudLiveView.kt")
        assertTrue(live.contains("onRelease") && live.contains("feed.poke()"))
        assertFalse("no gold in new UI", live.contains("GOLD"))
    }

    @Test fun stringsInBothLanguages() {
        listOf("res/values/strings.xml", "res/values-ar/strings.xml").forEach { f ->
            val s = File(main, f.removePrefix("")).readText()
            listOf("cw_live_title", "cw_live_on", "cw_live_off", "cw_live_connecting").forEach { assertTrue("$f $it", s.contains("name=\"$it\"")) }
        }
    }
}
