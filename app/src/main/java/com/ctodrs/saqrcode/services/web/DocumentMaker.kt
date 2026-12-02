package com.ctodrs.saqrcode.services.web

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.pdf.PdfDocument
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * v0.1.92 · Prints an HTML page to an A4 PDF on the device: a headless WebView lays the page out at
 * A4 width, then each page-high slice is drawn onto a [PdfDocument] page. No network, no print dialog.
 */
object DocumentMaker {
    private const val A4_W = 595; private const val A4_H = 842          // PostScript points
    private const val PX_W = 1240                                       // A4 at 150 dpi
    private val PX_H = PX_W * A4_H / A4_W

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun pdf(ctx: Context, html: String, out: File): String = withContext(Dispatchers.Main) {
        val w = WebView(ctx.applicationContext)
        try {
            w.settings.javaScriptEnabled = false
            w.settings.allowFileAccess = false
            w.settings.allowContentAccess = false
            w.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            w.setInitialScale(100 * PX_W / 820)
            val done = CompletableDeferred<Unit>()
            w.webViewClient = object : WebViewClient() { override fun onPageFinished(v: WebView, url: String?) { done.complete(Unit) } }
            w.measure(View.MeasureSpec.makeMeasureSpec(PX_W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(PX_H, View.MeasureSpec.EXACTLY))
            w.layout(0, 0, PX_W, PX_H)
            w.loadDataWithBaseURL("https://saqr.local/", html, "text/html", "utf-8", null)
            withTimeoutOrNull(15_000) { done.await() } ?: return@withContext "Error: the page took too long to lay out."
            delay(600)
            @Suppress("DEPRECATION") val scale = w.scale
            val fullH = (w.contentHeight * scale).toInt().coerceAtLeast(PX_H)
            w.measure(View.MeasureSpec.makeMeasureSpec(PX_W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(fullH, View.MeasureSpec.EXACTLY))
            w.layout(0, 0, PX_W, fullH)
            delay(300)
            val pages = ((fullH + PX_H - 1) / PX_H).coerceIn(1, 200)
            val doc = PdfDocument()
            try {
                for (p in 0 until pages) {
                    val page = doc.startPage(PdfDocument.PageInfo.Builder(A4_W, A4_H, p + 1).create())
                    val c = page.canvas
                    c.scale(A4_W.toFloat() / PX_W, A4_H.toFloat() / PX_H)
                    c.translate(0f, -(p * PX_H).toFloat())
                    w.draw(c)
                    doc.finishPage(page)
                }
                withContext(Dispatchers.IO) { out.parentFile?.mkdirs(); out.outputStream().use { doc.writeTo(it) } }
            } finally { doc.close() }
            "Wrote ${out.name}: $pages A4 page(s), ${out.length() / 1024} KB."
        } finally { w.destroy() }
    }
}
