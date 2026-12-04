package com.ctodrs.saqrcode

import android.content.Intent
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.SaqrTheme
import com.ctodrs.saqrcode.navigation.SaqrNavHost

class MainActivity : AppCompatActivity() {
    /** A project to open (and maybe resume) from a notification: "name" or "name\u0000resume". */
    private val openRequest = mutableStateOf<String?>(null)

    private fun handle(intent: Intent?) {
        // v0.2.10: "Saqr needs you" opens the cloud computer's live window full screen
        intent?.getStringExtra(EXTRA_WINDOW)?.let { w ->
            com.ctodrs.saqrcode.navigation.AppNav.tab = com.ctodrs.saqrcode.navigation.AppNav.TAB_COMPUTER
            com.ctodrs.saqrcode.navigation.AppNav.windowFull = w
            intent.removeExtra(EXTRA_WINDOW)
            return
        }
        val p = intent?.getStringExtra(EXTRA_PROJECT) ?: return
        openRequest.value = p + if (intent.action == ACTION_RESUME) "\u0000resume" else ""
        intent.removeExtra(EXTRA_PROJECT)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /**
     * v0.2.13: leaving the app while the cloud computer's window is on screen (full screen or the popup) keeps the
     * live picture in Android picture-in-picture. Nothing else enters PiP.
     */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (com.ctodrs.saqrcode.features.home.ui.screens.cloudPipResource() == null) return
        if (!packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        runCatching {
            enterPictureInPictureMode(android.app.PictureInPictureParams.Builder().setAspectRatio(android.util.Rational(4, 3)).build())
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        com.ctodrs.saqrcode.navigation.AppNav.pip = isInPictureInPictureMode
    }

    override fun onPause() {
        super.onPause()
        com.ctodrs.saqrcode.features.ide.presentation.Workspace.saveAll()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = (application as SaqrApp).settings
        if (savedInstanceState == null) handle(intent)
        setContent {
            val version by settings.version.collectAsState()
            version
            // v0.12: the active Theme Studio pack (parsed once per settings change).
            val customPack = androidx.compose.runtime.remember(version) {
                runCatching { com.ctodrs.saqrcode.designsystem.theme.ThemePack.fromJson(settings.customThemeJson) }.getOrNull()
            }
            // v0.12.1: the Material You seed (API 31+), resolved once per settings/system change.
            val sysDark = isSystemInDarkTheme()
            val dynAccent = if (settings.themeMode == "dynamic") androidx.compose.runtime.remember(version, sysDark) {
                runCatching {
                    if (android.os.Build.VERSION.SDK_INT >= 31) {
                        val scheme = if (sysDark) androidx.compose.material3.dynamicDarkColorScheme(this@MainActivity)
                        else androidx.compose.material3.dynamicLightColorScheme(this@MainActivity)
                        scheme.primary.toArgb()
                    } else null
                }.getOrNull()
            } else null
            SaqrTheme(themeMode = settings.themeMode, customPack = customPack, dynamicAccent = dynAccent) {
                val c = Saqr.colors
                LaunchedEffect(c.isDark) {
                    val style = if (c.isDark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, c.text1.toArgb())
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                Box(Modifier.fillMaxSize().background(c.bg)) {
                    SaqrNavHost(
                        context = this@MainActivity,
                        settings = settings,
                        openRequest = openRequest.value,
                        onOpenRequestHandled = { openRequest.value = null },
                    )
                    // v0.2.13: in picture-in-picture only the cloud computer's live picture shows (the app stays underneath)
                    if (com.ctodrs.saqrcode.navigation.AppNav.pip) {
                        val r = com.ctodrs.saqrcode.navigation.AppNav.windowFull ?: com.ctodrs.saqrcode.navigation.AppNav.windowFloat
                        if (r != null) com.ctodrs.saqrcode.features.home.ui.screens.CloudPipView(r)
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_PROJECT = "com.ctodrs.saqrcode.extra.PROJECT"
        const val EXTRA_WINDOW = "com.ctodrs.saqrcode.extra.WINDOW"
        const val ACTION_OPEN = "com.ctodrs.saqrcode.action.OPEN_PROJECT"
        const val ACTION_RESUME = "com.ctodrs.saqrcode.action.RESUME_PROJECT"
    }
}
