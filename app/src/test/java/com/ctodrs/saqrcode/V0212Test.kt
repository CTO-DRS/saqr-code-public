package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.AskUserTool
import com.ctodrs.saqrcode.core.agent.Chief
import com.ctodrs.saqrcode.core.agent.EditGuard
import com.ctodrs.saqrcode.core.agent.FileChange
import com.ctodrs.saqrcode.core.agent.RunBrake
import com.ctodrs.saqrcode.core.agent.SystemPrompt
import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.core.agent.UserLanguage
import com.ctodrs.saqrcode.core.agent.routing.Capability
import com.ctodrs.saqrcode.core.agent.routing.CapabilityRouter
import com.ctodrs.saqrcode.core.agent.routing.PhoneIntent
import com.ctodrs.saqrcode.core.agent.routing.RouteContext
import com.ctodrs.saqrcode.core.agent.routing.RouteHint
import com.ctodrs.saqrcode.core.agent.routing.TurnIntent
import com.ctodrs.saqrcode.core.agent.routing.Venue
import java.nio.file.Files
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.2.12 · assistant manners: question vs command, card language, existing-file guards, the escalation brake and the prompt. */
class V0212Test {

    // ---------------------------------------------------------------- 1. question vs command

    @Test fun `capability and information questions are questions`() {
        listOf(
            "هل تستطيع بناء تتطبيق", "هل تستطيع بناء تطبيق؟", "تقدر تسوي تطبيق؟", "ممكن تبني موقع؟", "هل يمكنك كتابة كود بايثون؟",
            "وش رأيك في فلاتر؟", "ما الفرق بين React و Vue؟", "كيف يعمل الـ API؟", "ليش جافا سكربت بطيئة؟", "يا صقر، هل تقدر تبني لعبة؟",
            "هل تستطيع بناء التطبيقات؟", "can you build an app?", "Can you build apps", "could you write Python?", "what do you think about Kotlin?",
            "how does a REST API work?", "what is Compose?", "why is my build slow?", "hi, can you make games?",
        ).forEach { assertEquals(it, TurnIntent.Kind.QUESTION, TurnIntent.classify(it)) }
    }

    @Test fun `real commands and polite requests stay tasks`() {
        listOf(
            "ابني لي تطبيق ويب", "سوّ صفحة دخول", "سو صفحة دخول", "عدّل الألوان", "ممكن تسوي لي صفحة دخول؟", "تقدر تصلح الخطأ؟",
            "هل تستطيع تعديل هذا الملف؟", "تقدر تعدل app.js؟", "ممكن تعدل الألوان", "هل تقدر تغير الثيم؟", "build a todo app",
            "can you build me a todo app?", "can you fix the login bug?", "could you please add dark mode", "can you update this file",
            "can you add a login button?", "how do I fix it? fix it", "what is wrong here, fix it", "وش المشكلة؟ صلحها",
            "@index.html can you check it", "/review", "fix app.js",
        ).forEach { assertEquals(it, TurnIntent.Kind.TASK, TurnIntent.classify(it)) }
    }

    @Test fun `greetings images and long messages`() {
        assertEquals(TurnIntent.Kind.SMALL_TALK, TurnIntent.classify("مرحبا"))
        assertEquals(TurnIntent.Kind.TASK, TurnIntent.classify("can you build an app?", hasImages = true))
        assertEquals(TurnIntent.Kind.TASK, TurnIntent.classify("can you build an app? " + "with a lot of detail ".repeat(10)))
        assertEquals(TurnIntent.Kind.TASK, TurnIntent.classify("هل تستطيع بناء تطبيق\nبهذه المواصفات"))
        assertTrue(TurnIntent.isCapabilityQuestion("هل تستطيع بناء تتطبيق"))
        assertFalse(TurnIntent.isCapabilityQuestion("ما الفرق بين React و Vue؟")) // a question, but not about what Saqr can do
    }

    @Test fun `the router answers a capability question instead of staffing or delegating it`() {
        val projects = listOf("site", "tafqit")
        val chat = CapabilityRouter.route(RouteContext("هل تستطيع بناء تتطبيق", fromChat = true, projects = projects))
        assertEquals(Chief.Intent.QUESTION, chat.intent)
        assertEquals(Capability.CHAT, chat.capability); assertEquals(Venue.PARENT, chat.venue)
        assertTrue(chat.roles.isEmpty()); assertFalse(chat.delegates); assertNull(chat.clarify)
        assertNull(RouteHint.forParent(chat))
        val en = CapabilityRouter.route(RouteContext("can you build an app?", fromChat = true, projects = projects))
        assertEquals(Chief.Intent.QUESTION, en.intent); assertFalse(en.delegates)
        val inProject = CapabilityRouter.route(RouteContext("can you build an app?", fromChat = false, currentProject = "site", projects = projects))
        assertTrue(inProject.roles.isEmpty()); assertEquals(Chief.Intent.QUESTION, inProject.intent)
        // a real command still becomes work
        assertEquals(Chief.Intent.NEW_PROJECT, CapabilityRouter.route(RouteContext("build me an app for notes", true, projects = projects)).intent)
        assertTrue(CapabilityRouter.route(RouteContext("can you add a login button?", false, "tafqit", projects)).needsClarification)
    }

    // ---------------------------------------------------------------- 2. language

    @Test fun `user language detection`() {
        assertEquals(UserLanguage.Lang.ARABIC, UserLanguage.of("هل تستطيع بناء تتطبيق"))
        assertEquals(UserLanguage.Lang.ARABIC, UserLanguage.of("عدل ملف app.js وشغل npm test"))
        assertEquals(UserLanguage.Lang.ENGLISH, UserLanguage.of("can you build an app?"))
        assertEquals(UserLanguage.Lang.UNKNOWN, UserLanguage.of("1"))
        assertEquals(UserLanguage.Lang.ARABIC, UserLanguage.latest(listOf("hi", "ابني لي موقع", "2")))
    }

    private fun ask(json: String) = AskUserTool.parse(JSONObject(json))!!

    @Test fun `an English card in an Arabic chat is sent back, an Arabic one passes`() {
        val en = ask("""{"title":"Let's build an app","questions":[{"id":"k","prompt":"What kind of app?","kind":"single","options":[{"id":"web","label":"Web app"},{"id":"android","label":"Android"}]}]}""")
        val ar = ask("""{"title":"خيارات قبل البدء","questions":[{"id":"k","prompt":"أي نوع من التطبيقات؟","kind":"single","options":[{"id":"web","label":"تطبيق ويب"},{"id":"r","label":"React"}]}]}""")
        val problem = AskUserTool.languageProblem(en, UserLanguage.Lang.ARABIC)
        assertNotNull(problem)
        assertTrue(problem!!.startsWith("Error") && problem.contains("Arabic"))
        assertNull(AskUserTool.languageProblem(ar, UserLanguage.Lang.ARABIC))
        assertNull(AskUserTool.languageProblem(en, UserLanguage.Lang.ENGLISH))
        // a mixed card (Arabic title, English question) is still sent back
        val mixed = ask("""{"title":"خيارات","questions":[{"id":"k","prompt":"Install Node.js?","kind":"confirm"}]}""")
        assertNotNull(AskUserTool.languageProblem(mixed, UserLanguage.Lang.ARABIC))
    }

    // ---------------------------------------------------------------- 3. existing files

    @Test fun `an unread existing file cannot be edited`() {
        assertNotNull(EditGuard.unreadProblem(Tools.EDIT, "index.html", exists = true, known = false))
        assertNotNull(EditGuard.unreadProblem(Tools.WRITE, "style.css", exists = true, known = false))
        assertNotNull(EditGuard.unreadProblem(Tools.MULTI_EDIT, "app.js", exists = true, known = false))
        assertNull(EditGuard.unreadProblem(Tools.EDIT, "index.html", exists = true, known = true))
        assertNull(EditGuard.unreadProblem(Tools.WRITE, "script.js", exists = false, known = false))
        assertNull(EditGuard.unreadProblem(Tools.DELETE, "old.txt", exists = true, known = false))
    }

    @Test fun `large rewrites and deletes need approval, small edits do not`() {
        val page = (1..20).joinToString("\n") { "<p>line $it</p>" }
        val gutted = "<p>line 1</p>\n<p>line 2</p>"
        val oneLine = page.replace("<p>line 7</p>", "<p>line seven</p>")
        assertTrue(EditGuard.isLarge(page, gutted))            // -18 lines of 20, the reported bug
        assertTrue(EditGuard.isLarge(page, null))              // delete
        assertFalse(EditGuard.isLarge(page, oneLine))          // 1 of 20
        assertFalse(EditGuard.isLarge(null, "new file"))       // new file
        assertFalse(EditGuard.isLarge("a\nb", "c"))            // tiny file
        assertTrue(EditGuard.needsApproval(listOf(FileChange("index.html", page, gutted))))
        assertFalse(EditGuard.needsApproval(listOf(FileChange("index.html", page, oneLine), FileChange("new.js", null, "x"))))
    }

    // ---------------------------------------------------------------- 4 + 5. verifier and brake

    @Test fun `node on browser JavaScript is recognised, node --check is not`() {
        assertEquals("script.js", RunBrake.nodeTarget("node script.js"))
        assertEquals("src/app.js", RunBrake.nodeTarget("cd web && node src/app.js"))
        assertNull(RunBrake.nodeTarget("node --check script.js"))
        assertNull(RunBrake.nodeTarget("npm test"))
        assertTrue(RunBrake.isBrowserJs("document.querySelector('#b').addEventListener('click', go)", loadedByHtml = false))
        assertTrue(RunBrake.isBrowserJs("console.log(1)", loadedByHtml = true))
        assertFalse(RunBrake.isBrowserJs("const fs = require('fs'); console.log(process.argv)", loadedByHtml = false))
        assertTrue(RunBrake.loadedBy("script.js", sequenceOf("<body><script src=\"script.js\"></script></body>")))
        assertFalse(RunBrake.loadedBy("script.js", sequenceOf("<body><script src=\"other.js\"></script></body>")))
    }

    @Test fun `Linux-only programs and failed runs are detected`() {
        assertEquals("node", RunBrake.needsLinux("node script.js"))
        assertEquals("apk", RunBrake.needsLinux("apk add nodejs"))
        assertEquals("npm", RunBrake.needsLinux("cd app && npm install"))
        assertEquals("python3", RunBrake.needsLinux("FOO=1 python3 main.py"))
        assertNull(RunBrake.needsLinux("ls -la"))
        assertNull(RunBrake.needsLinux("cat index.html | grep title"))
        assertTrue(RunBrake.linuxMissing("node").contains("Terminal tab"))
        assertTrue(RunBrake.linuxMissing("node", cloudOn = true).contains("cloud_run"))
        assertEquals(2, RunBrake.MAX_FAILED_RUNS)
        assertTrue(RunBrake.isFailedRun("[exit 127]\nnode: not found"))
        assertTrue(RunBrake.isFailedRun("[cloud · exit 1] 3s\nboom"))
        assertTrue(RunBrake.isFailedRun("[shizuku exit 2]\nno"))
        assertTrue(RunBrake.isFailedRun("Error: not run."))
        assertFalse(RunBrake.isFailedRun("[cloud · exit 0] 2s\nok"))
        assertFalse(RunBrake.isFailedRun("[exit 0]\nok"))
    }

    @Test fun `phone actions only for phone requests`() {
        listOf("اضبط منبه الساعة 6", "افتح إعدادات الواي فاي", "set an alarm for 7", "open the app WhatsApp", "اتصل على أحمد", "open battery settings").forEach {
            assertTrue(it, PhoneIntent.userAsked(it))
        }
        listOf("هل تستطيع بناء تتطبيق", "ابني لي تطبيق ويب", "install node", "fix the settings page").forEach {
            assertFalse(it, PhoneIntent.userAsked(it))
        }
    }

    // ---------------------------------------------------------------- 6. the system prompt

    @Test fun `the prompt carries the manners rules and keeps the other sections`() {
        val dir = Files.createTempDirectory("prompt").toFile()
        try {
            val p = SystemPrompt.build(dir, emptyList(), linuxReady = false)
            listOf(
                "Answer first", "Tell a question from a command", "at most one short clarifying question", "no file changes",
                "recommended default", "Never ask what you can look up yourself", "written in the user's language",
                "Read an existing file in this session before you edit it", "never with `node file.js`", "lint_project",
                "Confirm before anything destructive", "Never claim success", "two concrete alternatives", "at most twice",
                "Don't chain installs", "No filler", "Progress messages are one line", "MEMORY", "AGENTS.md",
                "install Linux from the Terminal tab", "never for setting up tools or the environment",
                // sections that must stay
                "# Language", "# Git", "git_push always shows the user an approval card", "# Terminal", "app_control", "schedule_task", "ZERO LAZY CODE",
            ).forEach { assertTrue("prompt lacks: $it", p.contains(it)) }
            assertFalse(p.contains("`node file.js`, `python3 file.py`"))
            assertFalse(p.contains("# MEMORY (remembered"))
        } finally {
            dir.deleteRecursively()
        }
    }
}
