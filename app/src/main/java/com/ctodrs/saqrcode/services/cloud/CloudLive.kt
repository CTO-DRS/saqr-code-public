package com.ctodrs.saqrcode.services.cloud

import org.json.JSONObject

/**
 * v0.2.15 · live video for the cloud computer. The machine already runs noVNC (port 6080); a proxy that lists the
 * "live" route hands out a signed link valid for 30 minutes. The window then shows real video in a WebView and the
 * user's touches and keys go straight to the machine (no frame or click round trips). Frames stay the fallback.
 */
object CloudLive {
    /** Links are valid 30 minutes; ask again a little before. */
    const val TTL_MS = 25 * 60 * 1000L

    fun supported(proxyRoutes: Set<String>): Boolean = "live" in proxyRoutes

    /** The link from the proxy's answer, only an https noVNC page; null otherwise. */
    fun parseUrl(j: JSONObject?): String? {
        val u = j?.optString("url").orEmpty()
        return u.takeIf { it.startsWith("https://") && "vnc" in u && !j!!.has("error") }
    }

    /** True when the window should show live video rather than frames. */
    fun wanted(pref: Boolean, proxyRoutes: Set<String>, desktopUp: Boolean, paused: Boolean, rewinding: Boolean): Boolean =
        pref && supported(proxyRoutes) && desktopUp && !paused && !rewinding

    /** A new link is needed: none yet, too old, or the control mode changed. */
    fun needsLink(url: String?, gotAt: Long, now: Long, control: Boolean, linkControl: Boolean): Boolean =
        url == null || now - gotAt > TTL_MS || control != linkControl
}
