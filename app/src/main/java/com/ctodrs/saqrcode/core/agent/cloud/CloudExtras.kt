package com.ctodrs.saqrcode.core.agent.cloud

/**
 * v0.2.10 · the extras around «النافذة» (pure, JVM-tested in CloudExtrasTest):
 * «عين الصقر» circle-to-ask, voice over the screen, "Saqr needs you" detection, the app dock,
 * the machine→phone clipboard command and the machine panel's numbers.
 */
object CloudExtras {

    // ---------------------------------------------------------------- «عين الصقر»

    /** A circled area (desktop pixels, any corner order) + the user's question → the `look` ask (≤ 300 chars). */
    fun regionAsk(x1: Int, y1: Int, x2: Int, y2: Int, question: String): String {
        val l = minOf(x1, x2).coerceIn(0, CloudWindow.W - 1); val r = maxOf(x1, x2).coerceIn(0, CloudWindow.W - 1)
        val t = minOf(y1, y2).coerceIn(0, CloudWindow.H - 1); val b = maxOf(y1, y2).coerceIn(0, CloudWindow.H - 1)
        val q = question.trim().ifBlank { "What is this?" }
        val head = "Look only at the area from ($l,$t) to ($r,$b) of the ${CloudWindow.W}x${CloudWindow.H} screen. Answer briefly in the language of this question: "
        return (head + q).take(300)
    }

    /** A drag that is too small to mean an area (a stray touch). */
    fun tooSmall(x1: Int, y1: Int, x2: Int, y2: Int): Boolean = kotlin.math.abs(x2 - x1) < 12 || kotlin.math.abs(y2 - y1) < 12

    // ---------------------------------------------------------------- voice over the screen

    sealed interface Voice {
        data class Key(val key: String) : Voice
        data class Type(val text: String) : Voice
        /** Anything else is an instruction for Saqr about this machine. */
        data class Ask(val text: String) : Voice
    }

    private val KEY_WORDS: List<Pair<List<String>, String>> = listOf(
        listOf("enter", "إدخال", "انتر", "إنتر", "ادخال") to "Return",
        listOf("escape", "esc", "خروج", "اسكيب", "إلغاء") to "Escape",
        listOf("tab", "تاب") to "Tab",
        listOf("copy", "نسخ", "انسخ") to "ctrl+c",
        listOf("paste", "لصق", "الصق") to "ctrl+v",
        listOf("select all", "حدد الكل", "تحديد الكل") to "ctrl+a",
        listOf("undo", "تراجع") to "ctrl+z",
        listOf("new tab", "تبويب جديد") to "ctrl+t",
        listOf("close tab", "أغلق التبويب", "اغلق التبويب") to "ctrl+w",
        listOf("scroll down", "انزل", "لتحت", "تحت") to "Page_Down",
        listOf("scroll up", "اطلع", "لفوق", "فوق") to "Page_Up",
        listOf("back", "رجوع", "ارجع") to "alt+Left",
    )
    private val TYPE_PREFIX = listOf("type ", "write ", "اكتب ", "أكتب ")

    /** What the user said → a key, text to type, or an instruction for Saqr. */
    fun voice(said: String): Voice? {
        val s = said.trim().trimEnd('.', '،', '!', '؟', '?')
        if (s.isEmpty()) return null
        val low = s.lowercase()
        TYPE_PREFIX.firstOrNull { low.startsWith(it) }?.let { return Voice.Type(s.drop(it.length).trim()) }
        val bare = low.removePrefix("اضغط ").removePrefix("press ").removePrefix("زر ").trim()
        KEY_WORDS.firstOrNull { (words, _) -> bare in words }?.let { return Voice.Key(it.second) }
        return Voice.Ask(s)
    }

    /** The instruction sent to the project's Saqr when voice is not a key or text. */
    fun voicePrompt(text: String): String = "On the cloud computer's desktop (use cloud_desktop, look first): $text"

    // ---------------------------------------------------------------- Saqr needs you

    private val NEED: List<Pair<Regex, String>> = listOf(
        Regex("captcha|i'?m not a robot|لست روبوت", RegexOption.IGNORE_CASE) to "captcha",
        Regex("verification code|one[- ]time code|2fa|two[- ]factor|رمز التحقق|كود التحقق", RegexOption.IGNORE_CASE) to "code",
        Regex("sign[ -]?in|log[ -]?in|password|تسجيل الدخول|كلمة المرور|كلمة السر", RegexOption.IGNORE_CASE) to "login",
        Regex("allow|permission|accept cookies|confirm|are you sure|اسمح|تأكيد|هل أنت متأكد", RegexOption.IGNORE_CASE) to "decision",
    )

    /** A desktop description that shows something only the user should do → why ("login", "code", "captcha", "decision"). */
    fun needsYou(description: String): String? {
        if (description.isBlank() || description.startsWith("Error")) return null
        return NEED.firstOrNull { (re, _) -> re.containsMatchIn(description) }?.second
    }

    // ---------------------------------------------------------------- the app dock

    data class DockApp(val id: String, val label: String, val command: String)

    /**
     * Apps known to exist on the machine's image (probed 2026-12-03: chromium, xfce4-terminal, thunar, xdg-open;
     * no xdotool/xclip). Each starts detached on display :0 and returns at once.
     */
    val DOCK: List<DockApp> = listOf(
        DockApp("browser", "Chromium", detach("chromium --no-first-run --no-default-browser-check || x-www-browser")),
        DockApp("terminal", "Terminal", detach("xfce4-terminal --working-directory=\"\$HOME/work\"")),
        DockApp("files", "Files", detach("thunar \"\$HOME\"")),
        DockApp("project", "Project", detach("thunar \"\$HOME/work\"")),
    )

    fun dock(id: String): DockApp? = DOCK.firstOrNull { it.id == id }

    /** Opens [url] in the machine's browser (http/https only). */
    fun openUrl(url: String): String? {
        val u = url.trim()
        if (!Regex("^https?://[^\\s'\"`]+$").matches(u) || u.length > 500) return null
        return detach("chromium --no-first-run '$u' || x-www-browser '$u'")
    }

    /** base64 | bash, so the proxy's command path cannot mangle `$` or quotes. */
    fun detach(cmd: String): String = script("export DISPLAY=:0; ($cmd) >/dev/null 2>&1 & disown; echo started")

    fun script(body: String): String =
        "echo " + java.util.Base64.getEncoder().encodeToString(body.toByteArray()) + " | base64 -d | bash"

    // ---------------------------------------------------------------- shared clipboard (machine → phone)

    /** Prints the machine's clipboard between markers; installs xclip once when missing (not on the image). */
    val CLIP_READ: String = script(
        "export DISPLAY=:0; command -v xclip >/dev/null || (sudo apt-get install -y -qq xclip >/dev/null 2>&1 || (sudo apt-get update -qq >/dev/null 2>&1 && sudo apt-get install -y -qq xclip >/dev/null 2>&1)); " +
            "echo '<<CLIP'; timeout 5 xclip -o -selection clipboard 2>/dev/null | head -c 20000; echo; echo 'CLIP>>'"
    )

    /**
     * v0.2.11: puts [text] in the machine's clipboard (phone → machine), so long or Arabic text pastes with ctrl+v
     * instead of being typed key by key. xclip keeps serving the selection in the background (checked on a live machine).
     */
    fun clipWrite(text: String): String {
        val b64 = java.util.Base64.getEncoder().encodeToString(text.take(20_000).toByteArray())
        return script(
            "export DISPLAY=:0; command -v xclip >/dev/null || (sudo apt-get install -y -qq xclip >/dev/null 2>&1 || (sudo apt-get update -qq >/dev/null 2>&1 && sudo apt-get install -y -qq xclip >/dev/null 2>&1)); " +
                "(echo $b64 | base64 -d | xclip -selection clipboard) >/dev/null 2>&1 </dev/null & disown; sleep 0.5; echo copied"
        )
    }

    /** The clipboard text out of a cloud command's result, or null (none / tool missing). */
    fun clipFrom(result: String): String? {
        val a = result.indexOf("<<CLIP"); val b = result.lastIndexOf("CLIP>>")
        if (a < 0 || b <= a) return null
        return result.substring(a + 6, b).trim('\n').trimEnd().ifEmpty { null }
    }

    // ---------------------------------------------------------------- machine panel

    /** 0..1 of today's cloud minutes used. */
    fun quota(usedSec: Long, dailyMin: Int): Float = if (dailyMin <= 0) 1f else (usedSec / 60f / dailyMin).coerceIn(0f, 1f)

    /** "3 min", "1 h 05 min" style uptime pieces (hours, minutes) since [since]. */
    fun uptime(since: Long, now: Long): Pair<Int, Int> {
        if (since <= 0 || now <= since) return 0 to 0
        val m = ((now - since) / 60_000).toInt()
        return (m / 60) to (m % 60)
    }

    /** Minutes of watching left at the current pace: each frame ≈ 3 cloud seconds at the proxy. */
    fun watchMinutesLeft(usedSec: Long, dailyMin: Int, frameEveryMs: Long): Int {
        val left = (dailyMin * 60L - usedSec).coerceAtLeast(0)
        val perMin = (60_000.0 / frameEveryMs.coerceAtLeast(500)) * 3.0
        return if (perMin <= 0) 0 else (left / perMin).toInt()
    }
}
