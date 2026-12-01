package com.ctodrs.saqrcode

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.designsystem.theme.SaqrTheme
import com.ctodrs.saqrcode.features.chat.presentation.ChatUiState
import com.ctodrs.saqrcode.features.chat.ui.screens.ChatContent
import com.ctodrs.saqrcode.features.ide.presentation.Pane
import com.ctodrs.saqrcode.features.ide.ui.bars.IdeFrame
import com.ctodrs.saqrcode.features.ide.ui.bars.IdeTopBar
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Majlis visual proof (opt-in like ScreenshotTest): chat with sources row, action bar, file card and a bold link, AR (RTL) and EN. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class ScreenshotTestMajlis {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val outDir = File(System.getProperty("saqr.screens.dir") ?: "build/screens")
    @Before fun gate() { assumeTrue(System.getProperty("saqr.screens") == "1"); outDir.mkdirs() }

    private var withEdit = false

    private fun items(ar: Boolean): List<ChatItem> {
        fun tool(n: String, s: String) = ChatItem.Tool(n, s).apply { result = "ok"; ok = true; durationMs = 300 }
        return listOf(
            ChatItem.User(if (ar) "أين الحزمة" else "Where is the package?"),
            tool(Tools.READ, "AGENTS.md"), tool(Tools.RUN, "zip -r android_app_package.zip app"), tool(Tools.WEB_FETCH, "https://developer.android.com"),
            *(if (withEdit) arrayOf(tool(Tools.EDIT, "app/src/Main.kt")) else emptyArray()),
            ChatItem.Assistant().apply {
                streaming = false
                text = if (ar) "تم إنشاء الحزمة بنجاح! يمكنك الآن تحميل **[android_app_package.zip](sandbox:/workspace/android_app_package.zip)** الذي يحتوي على جميع ملفات التطبيق."
                else "The package is ready. Download **[android_app_package.zip](sandbox:/workspace/android_app_package.zip)** with all the app files."
            },
        )
    }

    private fun libShot(name: String, ar: Boolean) {
        rule.setContent {
            SaqrTheme("dark") {
                androidx.compose.foundation.layout.Column(
                    androidx.compose.ui.Modifier.fillMaxSize().background(com.ctodrs.saqrcode.designsystem.theme.Saqr.colors.surface1)
                        .padding(top = 48.dp, start = 16.dp, end = 16.dp),
                ) { com.ctodrs.saqrcode.features.chat.ui.sheets.PromptLibraryContent(listOf(com.ctodrs.saqrcode.core.agent.SlashCommand("ship", if (ar) "انشر التطبيق على المتجر" else "Release the app to the store"))) {} }
            }
        }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(700)
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shot(name: String, ar: Boolean, q: String? = null) {
        val dir = File(outDir, "proj").apply { mkdirs() }
        File(dir, "android_app_package.zip").writeBytes(ByteArray(48_300))
        rule.setContent { SaqrTheme("dark") { Screen(ar, dir) } }
        rule.waitForIdle()
        if (q != null) {
            rule.onNodeWithContentDescription(if (ar) "بحث في المحادثة" else "Search in chat").performClick()
            rule.onNode(hasSetTextAction() and hasText(if (ar) "ابحث في هذه المحادثة…" else "Search this chat…")).performTextInput(q)
        }
        rule.mainClock.advanceTimeBy(700)
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun Screen(ar: Boolean, dir: File) {
        val list = remember { mutableStateListOf<ChatItem>().apply { addAll(items(ar)) } }
        IdeFrame(topBar = { IdeTopBar(Pane.AGENT, {}, {}, center = {}) }) { top ->
            ChatContent(
                ChatUiState(list, false, step = 3, maxSteps = 40, contextTokens = 4_700, contextWindow = 128_000,
                    providerId = "anthropic", model = "claude-opus-4-1", models = listOf("claude-opus-4-1"), ready = true),
                "", {}, {}, {}, { _, _ -> }, {}, {}, topInset = top, autoScroll = false, onSpeak = {}, workspaceDir = dir, onRegenerate = {}, onEditResend = { _, _ -> },
            )
        }
    }

    @Config(qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-night-xxhdpi")
    @Test fun majlisAr() = shot("majlis2-ar", true)

    @Config(qualifiers = "en-rUS-ldltr-w411dp-h891dp-night-xxhdpi")
    @Test fun majlisEn() = shot("majlis2-en", false)

    @Config(qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-night-xxhdpi")
    @Test fun searchAr() = shot("majlis3-ar", true, "الحزمة")

    @Config(qualifiers = "en-rUS-ldltr-w411dp-h891dp-night-xxhdpi")
    @Test fun searchEn() = shot("majlis3-en", false, "package")

    @Config(qualifiers = "ar-rSA-ldrtl-w320dp-h568dp-night-xhdpi")
    @Test fun smallAr() = shot("sizes-small-ar", true)

    @Config(qualifiers = "en-rUS-ldltr-w320dp-h568dp-night-xhdpi")
    @Test fun smallEn() = shot("sizes-small-en", false)

    @Config(qualifiers = "ar-rSA-ldrtl-w800dp-h1280dp-night-xhdpi")
    @Test fun tabletAr() = shot("sizes-tablet-ar", true)

    @Config(qualifiers = "en-rUS-ldltr-w800dp-h1280dp-night-xhdpi")
    @Test fun tabletEn() = shot("sizes-tablet-en", false)

    @Config(qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-night-xxhdpi")
    @Test fun libraryAr() = libShot("majlis4-ar", true)

    @Config(qualifiers = "en-rUS-ldltr-w411dp-h891dp-night-xxhdpi")
    @Test fun libraryEn() = libShot("majlis4-en", false)

    @Config(qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-night-xxhdpi")
    @Test fun chipsAr() { withEdit = true; shot("majlis5-ar", true) }

    @Config(qualifiers = "en-rUS-ldltr-w411dp-h891dp-night-xxhdpi")
    @Test fun chipsEn() { withEdit = true; shot("majlis5-en", false) }
}
