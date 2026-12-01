package com.ctodrs.saqrcode

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.SaqrTheme
import com.ctodrs.saqrcode.features.developer.ui.components.DeveloperCard
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Opt-in visual proof of the developer card (dark/light, AR/EN). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class ScreenshotTestDeveloper {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val outDir = File(System.getProperty("saqr.screens.dir") ?: "build/screens")
    @Before fun gate() { assumeTrue(System.getProperty("saqr.screens") == "1"); outDir.mkdirs() }

    private fun shot(name: String, theme: String) {
        rule.setContent {
            SaqrTheme(theme) {
                Column(Modifier.fillMaxSize().background(Saqr.colors.surface1).padding(top = 200.dp, start = 16.dp, end = 16.dp)) {
                    DeveloperCard(versionName = "0.1.5")
                }
            }
        }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(500)
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun fullShot(name: String) {
        val banners = com.ctodrs.saqrcode.features.developer.domain.DeveloperBanners.parse(File("src/main/assets/developer_banners.json").readText())
        rule.setContent {
            SaqrTheme("dark") {
                androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().background(Saqr.colors.surface1).padding(top = 60.dp, start = 16.dp, end = 16.dp)) {
                    com.ctodrs.saqrcode.features.developer.ui.components.DeveloperBannerCarousel(banners, Modifier.padding(bottom = 12.dp), autoAdvance = false) {}
                    DeveloperCard(versionName = "0.1.6", initialUpdate = com.ctodrs.saqrcode.features.developer.domain.UpdateCheck.State.Available("0.1.7", "https://example.com"))
                }
            }
        }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(500)
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Config(qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-night-xxhdpi") @Test fun fullAr() = fullShot("dev-full-ar")
    @Config(qualifiers = "en-rUS-ldltr-w411dp-h891dp-night-xxhdpi") @Test fun fullEn() = fullShot("dev-full-en")

    private fun branchShot(name: String, ar: Boolean) {
        val u = com.ctodrs.saqrcode.core.agent.ChatItem.User(if (ar) "اشرح لي الفرق بين الخيطين والكوروتينات" else "Explain threads vs coroutines")
        u.branches = com.ctodrs.saqrcode.core.agent.Branches().also { it.tails.addAll(listOf(emptyList(), emptyList(), emptyList())); it.count = 3; it.active = 1 }
        val a = com.ctodrs.saqrcode.core.agent.ChatItem.Assistant().apply { text = if (ar) "الكوروتين أخف من الخيط ويعلّق دون حجز خيط النظام." else "A coroutine is lighter than a thread and suspends without blocking one."; streaming = false }
        rule.setContent {
            SaqrTheme("dark") {
                Column(Modifier.fillMaxSize().background(Saqr.colors.surface1).padding(top = 200.dp, start = 16.dp, end = 16.dp)) {
                    com.ctodrs.saqrcode.features.chat.ui.components.ChatRow(u, { _, _ -> }, onEditResend = { _, _ -> }, onSwitchBranch = { _, _ -> })
                    com.ctodrs.saqrcode.features.chat.ui.components.ChatRow(a, { _, _ -> })
                }
            }
        }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(300)
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Config(qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-night-xxhdpi") @Test fun branchAr() = branchShot("branch-ar", true)
    @Config(qualifiers = "en-rUS-ldltr-w411dp-h891dp-night-xxhdpi") @Test fun branchEn() = branchShot("branch-en", false)

    private fun planShot(name: String, ar: Boolean) {
        val item = com.ctodrs.saqrcode.core.agent.ChatItem.PlanReview(if (ar) listOf("استكشاف ملفات المشروع", "إضافة شاشة الإعدادات الجديدة", "ربط الشاشة بالتنقل", "كتابة الاختبارات وتشغيلها") else listOf("Explore the project files", "Add the new settings screen", "Wire it into navigation", "Write and run the tests"))
        rule.setContent {
            SaqrTheme("dark") {
                Column(Modifier.fillMaxSize().background(Saqr.colors.surface1).padding(top = 160.dp, start = 16.dp, end = 16.dp)) {
                    com.ctodrs.saqrcode.features.chat.ui.components.PlanReviewCard(item) { _, _ -> }
                }
            }
        }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(300)
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Config(qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-night-xxhdpi") @Test fun planAr() = planShot("plan-ar", true)
    @Config(qualifiers = "en-rUS-ldltr-w411dp-h891dp-night-xxhdpi") @Test fun planEn() = planShot("plan-en", false)

    private fun sheetShot(name: String) {
        rule.setContent {
            SaqrTheme("dark") {
                Column(Modifier.fillMaxSize().background(Saqr.colors.surface1).padding(top = 360.dp)) {
                    Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xF20B0C24), androidx.compose.foundation.shape.RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).padding(top = 20.dp)) {
                        com.ctodrs.saqrcode.features.developer.ui.sheets.DeveloperLinkSheetContent(com.ctodrs.saqrcode.features.developer.ui.components.DeveloperLinks.all[1], {}, {})
                    }
                }
            }
        }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(300)
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Config(qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-night-xxhdpi") @Test fun sheetAr() = sheetShot("dev-sheet-ar")
    @Config(qualifiers = "en-rUS-ldltr-w411dp-h891dp-night-xxhdpi") @Test fun sheetEn() = sheetShot("dev-sheet-en")
    @Config(qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-night-xxhdpi") @Test fun ar() = shot("dev-ar", "dark")
    @Config(qualifiers = "en-rUS-ldltr-w411dp-h891dp-night-xxhdpi") @Test fun en() = shot("dev-en", "dark")
    @Config(qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-notnight-xxhdpi") @Test fun arLight() = shot("dev-ar-light", "light")
}
