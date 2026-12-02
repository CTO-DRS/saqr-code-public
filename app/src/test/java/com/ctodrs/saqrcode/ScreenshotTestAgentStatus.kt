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
import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.AgentRuns
import com.ctodrs.saqrcode.core.agent.RunActivity
import com.ctodrs.saqrcode.core.agent.RunEffect
import com.ctodrs.saqrcode.core.agent.RunWait
import com.ctodrs.saqrcode.core.agent.Subtask
import com.ctodrs.saqrcode.core.agent.SubtaskStatus
import com.ctodrs.saqrcode.core.agent.TaskGraph
import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.core.agent.orchestra.AgentBoard
import com.ctodrs.saqrcode.core.agent.orchestra.Board
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.SaqrTheme
import com.ctodrs.saqrcode.features.chat.ui.components.AgentStatusCard
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SAQR AI phase 1 visual proof (opt-in): the live agent card — a team run working, and one waiting for approval. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class ScreenshotTestAgentStatus {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val outDir = File(System.getProperty("saqr.screens.dir") ?: "build/screens")
    @Before fun gate() { assumeTrue(System.getProperty("saqr.screens") == "1"); outDir.mkdirs() }

    private fun save(name: String) {
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(700)
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shot(name: String, arabic: Boolean) {
        // the same path the app takes: AgentRuns effects → events → board
        val m = AgentRuns()
        var b = Board()
        fun take(fx: List<RunEffect>) { fx.filterIsInstance<RunEffect.Emit>().forEach { b = AgentBoard.reduce(b, it.event) } }
        take(m.start("app", 0))
        take(m.task("app", "t1", if (arabic) "أضف شاشة تسجيل الدخول" else "Add a login screen", false, 1))
        take(m.agent("app", "developer", "s2", if (arabic) "اكتب شاشة الدخول" else "Write the login screen", 2))
        take(m.graph("app", TaskGraph(listOf(
            Subtask("s1", if (arabic) "ابحث عن أفضل نمط" else "Research the pattern", AgentRole.RESEARCH, status = SubtaskStatus.DONE),
            Subtask("s2", if (arabic) "اكتب شاشة الدخول" else "Write the login screen", AgentRole.DEVELOPER, listOf("s1"), status = SubtaskStatus.RUNNING),
            Subtask("s3", if (arabic) "اختبر التدفق" else "Test the flow", AgentRole.TESTER, listOf("s2")),
            Subtask("s4", if (arabic) "راجع التغييرات" else "Review the changes", AgentRole.REVIEWER, listOf("s3")),
        )), 3))
        take(m.activity("app", 7, RunActivity.forTool(Tools.WRITE, "app/src/LoginScreen.kt")))
        val working = m.get("app")
        val boardWorking = b
        val m2 = AgentRuns(); var b2 = Board()
        fun take2(fx: List<RunEffect>) { fx.filterIsInstance<RunEffect.Emit>().forEach { b2 = AgentBoard.reduce(b2, it.event) } }
        take2(m2.start("app", 0)); take2(m2.task("app", "t2", "push", false, 1))
        take2(m2.waiting("app", RunWait(RunWait.Kind.PUSH, "git push origin main")))
        rule.setContent {
            SaqrTheme("dark") {
                Column(Modifier.fillMaxSize().background(Saqr.colors.bg).padding(top = 48.dp)) {
                    AgentStatusCard(boardWorking.forProject("app"), working)
                    AgentStatusCard(b2.forProject("app"), m2.get("app"))
                }
            }
        }
        save(name)
    }

    @Config(qualifiers = "ar-rSA-ldrtl-w411dp-h891dp-night-xxhdpi")
    @Test fun agentStatusAr() = shot("agent-status-ar", true)

    @Config(qualifiers = "en-rUS-ldltr-w411dp-h891dp-night-xxhdpi")
    @Test fun agentStatusEn() = shot("agent-status-en", false)
}
