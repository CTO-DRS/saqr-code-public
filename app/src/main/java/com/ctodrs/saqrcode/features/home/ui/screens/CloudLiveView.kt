package com.ctodrs.saqrcode.features.home.ui.screens

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/**
 * v0.2.15 · the cloud computer as live video: the machine's own noVNC page in a WebView, scaled to the box.
 * Touches, the mouse and the keyboard go straight to the machine over its WebSocket (view-only while Saqr drives).
 * Any touch counts as activity, so the idle guard does not pause a window the user is working in.
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
internal fun LiveVideo(feed: WindowFeed, url: String, modifier: Modifier) {
    var ready by remember { mutableStateOf(false) }
    DisposableEffect(feed) { feed.liveViews++; onDispose { feed.liveViews-- } }
    Box(modifier.background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    isFocusable = true; isFocusableInTouchMode = true
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, u: String?) { ready = true }
                    }
                    setOnTouchListener { v, e -> if (e.actionMasked == MotionEvent.ACTION_DOWN) { feed.poke(); v.requestFocus() }; false }
                    tag = url
                    loadUrl(url)
                }
            },
            update = { w -> if (w.tag != url) { w.tag = url; ready = false; w.loadUrl(url) } },
            onRelease = { w -> w.stopLoading(); w.loadUrl("about:blank"); w.destroy() },
        )
        if (!ready) Text(
            stringResource(R.string.cw_live_connecting), style = Saqr.type.caption, color = Saqr.colors.text2,
            modifier = Modifier.align(Alignment.Center).padding(Sp.lg),
        )
    }
}
