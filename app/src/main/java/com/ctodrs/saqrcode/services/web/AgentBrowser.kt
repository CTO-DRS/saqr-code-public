package com.ctodrs.saqrcode.services.web

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * v0.1.92 «المتصفح» · A real browser the agent drives: one headless WebView (JavaScript on, no file
 * or content access) that opens pages, reads them as text with numbered interactive elements, and
 * clicks / types / scrolls / goes back. Private and local addresses stay blocked by [WebGuard], and
 * it never types into password fields. Page logic is in [BrowserPage] (pure, unit-tested).
 */
object AgentBrowser {
    private var view: WebView? = null
    private var loading: CompletableDeferred<Unit>? = null

    @SuppressLint("SetJavaScriptEnabled")
    private fun web(ctx: Context): WebView = view ?: WebView(ctx.applicationContext).also { w ->
        w.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = userAgentString.replace("; wv", "")
        }
        w.layout(0, 0, 1080, 2200)
        w.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean =
                !WebGuard.check(r.url.toString()).allowed
            override fun onPageStarted(v: WebView, url: String?, favicon: Bitmap?) {
                if (loading?.isCompleted != false) loading = CompletableDeferred()
            }
            override fun onPageFinished(v: WebView, url: String?) { loading?.complete(Unit) }
        }
        view = w
    }

    /** Runs one browser action and returns the page as the agent should read it. */
    suspend fun act(ctx: Context, a: JSONObject): String = withContext(Dispatchers.Main) {
        val w = web(ctx)
        when (a.optString("action").lowercase()) {
            "open" -> {
                val url = BrowserPage.normalizeUrl(a.optString("url")) ?: return@withContext "Error: give a full http(s) url."
                val v = WebGuard.check(url)
                if (!v.allowed) return@withContext "Blocked: ${v.reason}."
                loading = CompletableDeferred()
                w.loadUrl(url)
                settle()
            }
            "read" -> Unit
            "click" -> { js(w, BrowserPage.clickJs(a.optInt("index", -1))); settle(quick = true) }
            "type" -> {
                val r = js(w, BrowserPage.typeJs(a.optInt("index", -1), a.optString("text"), a.optBoolean("submit")))
                if (r.contains("password")) return@withContext "Refused: that is a password field. Ask the user to sign in themselves."
                settle(quick = true)
            }
            "scroll" -> { js(w, BrowserPage.scrollJs(a.optString("direction", "down"))); delay(400) }
            "back" -> { if (w.canGoBack()) { loading = CompletableDeferred(); w.goBack(); settle() } }
            "close" -> { w.loadUrl("about:blank"); w.clearHistory(); return@withContext "Browser closed." }
            else -> return@withContext "Error: action must be open, read, click, type, scroll, back or close."
        }
        if (w.url.isNullOrBlank() || w.url == "about:blank") return@withContext "No page is open. Use action=open with a url first."
        BrowserPage.render(js(w, BrowserPage.SNAPSHOT_JS), a.optInt("max_chars", 6_000))
    }

    private suspend fun settle(quick: Boolean = false) {
        if (quick) delay(700)
        withTimeoutOrNull(20_000) { loading?.await() }
        delay(500) // let late scripts paint
    }

    private suspend fun js(w: WebView, code: String): String {
        val d = CompletableDeferred<String>()
        w.evaluateJavascript(code) { d.complete(it ?: "null") }
        return withTimeoutOrNull(8_000) { d.await() } ?: "null"
    }
}
