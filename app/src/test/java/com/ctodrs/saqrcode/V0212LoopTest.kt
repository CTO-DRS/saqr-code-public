package com.ctodrs.saqrcode

import android.os.Looper
import com.ctodrs.saqrcode.core.agent.AgentSession
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.core.agent.RunBrake
import com.ctodrs.saqrcode.core.agent.routing.PhoneIntent
import com.ctodrs.saqrcode.core.agent.routing.TurnIntent
import com.ctodrs.saqrcode.data.SecureStore
import com.ctodrs.saqrcode.data.SettingsStore
import com.ctodrs.saqrcode.services.ai.ModelClient
import com.ctodrs.saqrcode.services.ai.ModelFactory
import com.ctodrs.saqrcode.services.ai.Msg
import com.ctodrs.saqrcode.services.ai.Providers
import com.ctodrs.saqrcode.services.ai.StreamListener
import com.ctodrs.saqrcode.services.ai.ToolCall
import com.ctodrs.saqrcode.services.ai.ToolSpec
import com.ctodrs.saqrcode.services.ai.Turn
import com.ctodrs.saqrcode.services.terminal.LinuxEnv
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * v0.2.12 · assistant manners through the whole agent loop (scripted fake model, no network, no Linux):
 * the reported run ("هل تستطيع بناء تتطبيق" → English card, index.html gutted, node on browser JS, installs,
 * phone settings) now ends with an answer, and each guard holds on its own.
 */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], application = android.app.Application::class)
class V0212LoopTest {
    private class Fake(private val script: List<() -> Turn>) : ModelClient {
        val seen = mutableListOf<List<Msg>>()
        val tools = mutableListOf<List<String>>()
        private var i = 0
        override suspend fun complete(system: String, messages: List<Msg>, tools: List<ToolSpec>, l: StreamListener): Turn {
            seen += messages.toList()
            this.tools += tools.map { it.name }
            val t = script[minOf(i++, script.lastIndex)]()
            if (t.text.isNotEmpty()) l.onText(t.text)
            return t
        }
    }

    private val page = (1..20).joinToString("\n") { "<p>section $it</p>" } + "\n<script src=\"script.js\"></script>\n"
    private lateinit var project: File

    private fun session(fake: Fake): AgentSession {
        val app = RuntimeEnvironment.getApplication()
        app.applicationInfo.nativeLibraryDir = app.cacheDir.absolutePath
        val settings = SettingsStore(app, SecureStore(app))
        val id = Providers.all.first().id
        settings.activeProvider = id
        settings.saveProvider(id, Providers.byId(id).defaultBaseUrl, "test-model", "test-key")
        settings.retryLlm = false
        settings.approveAll = false
        settings.planFirst = false
        settings.agentMode = "single"
        val root = File(app.cacheDir, "manners-${System.nanoTime()}").apply { mkdirs() }
        project = File(root, "proj").apply { mkdirs() }
        File(project, "index.html").writeText(page)
        File(project, "script.js").writeText("document.querySelector('#go').addEventListener('click', () => alert('hi'))\n")
        return AgentSession(
            projectName = "proj", projectDir = project, checkpointRoot = File(root, "cp"),
            settings = settings, linux = LinuxEnv(app), modelFactory = ModelFactory { _, _, _, _ -> fake },
        )
    }

    /** Runs the loop to the end; approval cards are approved and counted. */
    private fun AgentSession.run(): Int {
        var approvals = 0
        val end = System.currentTimeMillis() + 30_000
        do {
            shadowOf(Looper.getMainLooper()).idle()
            items.filterIsInstance<ChatItem.Approval>().filter { it.decision == null }.forEach { approvals++; decide(it, true) }
            if (!running) return approvals
            Thread.sleep(20)
        } while (System.currentTimeMillis() < end)
        throw AssertionError("agent loop did not finish")
    }

    private fun Fake.result(step: Int, id: String) = seen[step].filterIsInstance<Msg.ToolResult>().first { it.callId == id }.content

    private fun turn(vararg calls: ToolCall) = { Turn("", calls.toList(), "tool_use") }
    private fun reply(text: String) = { Turn(text, emptyList(), "stop") }

    @Test fun `a capability question gets read-only tools and no file changes`() {
        val gut = ToolCall("w1", "write_file", """{"path":"index.html","content":"<p>app</p>"}""")
        val ask = ToolCall("a1", "ask_user", """{"title":"Let's build","questions":[{"id":"k","prompt":"What kind?","kind":"single","options":[{"id":"web","label":"Web"}]}]}""")
        val fake = Fake(listOf(turn(gut, ask), reply("نعم، أستطيع. هل تريد أن أبدأ بتطبيق ويب؟")))
        val s = session(fake)
        s.send("هل تستطيع بناء تتطبيق")
        s.run()
        // the model was offered no tool that changes anything
        assertTrue(fake.tools[0].isNotEmpty() && "read_file" in fake.tools[0])
        listOf("write_file", "edit_file", "run_command", "ask_user", "phone_do", "app_control").forEach { assertFalse(it, it in fake.tools[0]) }
        // and the calls it made anyway were refused
        assertEquals(TurnIntent.REFUSAL, fake.result(1, "w1"))
        assertEquals(TurnIntent.REFUSAL, fake.result(1, "a1"))
        assertEquals(page, File(project, "index.html").readText())
        assertTrue(s.items.none { it is ChatItem.AskUser || it is ChatItem.Approval })
        assertEquals("نعم، أستطيع. هل تريد أن أبدأ بتطبيق ويب؟", s.items.filterIsInstance<ChatItem.Assistant>().last().text)
    }

    @Test fun `a real command still gets every tool`() {
        val fake = Fake(listOf(reply("ok")))
        val s = session(fake)
        s.send("ابني لي تطبيق ويب")
        s.run()
        assertTrue("write_file" in fake.tools[0] && "run_command" in fake.tools[0])
    }

    @Test fun `an existing file is read before it is edited`() {
        val edit = ToolCall("e1", "edit_file", """{"path":"index.html","old_string":"section 7","new_string":"section seven"}""")
        val read = ToolCall("r1", "read_file", """{"path":"index.html"}""")
        val edit2 = ToolCall("e2", "edit_file", """{"path":"index.html","old_string":"section 7","new_string":"section seven"}""")
        val fake = Fake(listOf(turn(edit), turn(read), turn(edit2), reply("done")))
        val s = session(fake)
        s.send("غيّر عنوان القسم السابع في index.html")
        val approvals = s.run()
        assertTrue(fake.result(1, "e1").contains("Read it first"))
        assertTrue(fake.result(3, "e2").startsWith("OK"))
        assertTrue(File(project, "index.html").readText().contains("section seven"))
        assertEquals(0, approvals) // a one-line edit of one file needs no card
    }

    @Test fun `gutting an existing file asks first even for one file`() {
        val read = ToolCall("r1", "read_file", """{"path":"index.html"}""")
        val gut = ToolCall("w1", "write_file", """{"path":"index.html","content":"<p>app</p>\n"}""")
        val fake = Fake(listOf(turn(read), turn(gut), reply("done")))
        val s = session(fake)
        s.send("اكتب صفحة جديدة في index.html")
        val approvals = s.run()
        assertEquals(1, approvals)
    }

    @Test fun `node on browser JavaScript is refused`() {
        val run = ToolCall("n1", "run_command", """{"command":"node script.js"}""")
        val fake = Fake(listOf(turn(run), reply("افتح المعاينة لتجربته.")))
        val s = session(fake)
        s.send("شغّل script.js وتأكد أنه يعمل")
        s.run()
        assertTrue(fake.result(1, "n1").contains("browser JavaScript"))
    }

    @Test fun `without Linux the run stops after two failed commands with one notice and a tool-less summary`() {
        val node = ToolCall("c1", "run_command", """{"command":"npm install"}""")
        val apk = ToolCall("c2", "run_command", """{"command":"apk add nodejs"}""")
        val more = ToolCall("c3", "run_command", """{"command":"apk add python3"}""")
        val fake = Fake(listOf(turn(node), turn(apk), turn(more), reply("لم أستطع التشغيل لأن Linux غير مثبت. الخيارات: …")))
        val s = session(fake)
        s.send("ثبّت الحزم وشغّل المشروع")
        s.run()
        assertTrue(fake.result(1, "c1").contains("Terminal tab"))
        val guards = s.items.filterIsInstance<ChatItem.Notice>().filter { it.kind == ChatItem.Notice.Kind.GUARD }
        assertEquals(1, guards.count { it.count == ChatItem.Notice.GUARD_LINUX })
        assertEquals(1, guards.count { it.count == ChatItem.Notice.GUARD_BRAKE })
        // the step after the brake has no tools and carries the stop note
        assertTrue(fake.tools[2].isEmpty())
        assertTrue(fake.seen[2].filterIsInstance<Msg.User>().any { it.text == RunBrake.STOP_NOTE })
        assertEquals(3, fake.seen.size)
    }

    @Test fun `phone_do is refused unless the user asked for a phone action`() {
        val phone = ToolCall("p1", "phone_do", """{"action":"settings"}""")
        val fake = Fake(listOf(turn(phone), reply("ok")))
        val s = session(fake)
        s.send("ابني لي تطبيق ويب")
        s.run()
        assertEquals(PhoneIntent.REFUSAL, fake.result(1, "p1"))
    }

    @Test fun `an English card in an Arabic chat goes back to the model once`() {
        val ask = ToolCall("a1", "ask_user", """{"title":"Choices","questions":[{"id":"k","prompt":"Which stack?","kind":"single","options":[{"id":"web","label":"Web"}]}]}""")
        val fake = Fake(listOf(turn(ask), reply("سأبدأ بتطبيق ويب.")))
        val s = session(fake)
        s.send("ابني لي تطبيق")
        s.run()
        assertTrue(fake.result(1, "a1").contains("Arabic"))
        assertTrue(s.items.none { it is ChatItem.AskUser })
    }
}
