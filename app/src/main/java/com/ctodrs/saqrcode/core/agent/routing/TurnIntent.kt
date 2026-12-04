package com.ctodrs.saqrcode.core.agent.routing

import com.ctodrs.saqrcode.core.agent.SmallTalk

/**
 * v0.2.12 · assistant manners · is the user's message asking a question or asking for work?
 *
 * A capability, information or opinion question ("هل تستطيع بناء تطبيق", "can you build an app?",
 * "how does X work?", "وش رأيك…") is [Kind.QUESTION]: the session answers it with read-only tools only
 * (no file changes, commands or cards), and skips plan-first, the team, the Chief and delegation.
 * [CapabilityRouter] uses the same check so the parent chat answers instead of delegating.
 *
 * Deliberately conservative: a message is a QUESTION only when it opens with a question phrase AND carries
 * none of the marks of a real request — a file, "لي"/"me", "this"/"هذا", a definite thing in the project
 * ("الألوان", "the bug"), a change verb ("can you add…", "تقدر تعدل…") or a second clause that is an order
 * ("…? fix it"). Anything in doubt stays a [Kind.TASK] so real work never stalls. Pure Kotlin; tested in V0212Test.
 */
object TurnIntent {
    enum class Kind { SMALL_TALK, QUESTION, TASK }

    /** What the model gets for a tool call it makes on a question or small-talk turn. */
    const val REFUSAL = "Error: not run. The user asked a question, not for a change. Answer it directly in their language in a few lines, " +
        "ask at most one short clarifying question if you need to (for example whether they want you to do it), and do not change files, " +
        "run commands or open cards until they ask for the work."

    /** Longer messages are treated as tasks: a real question is short. */
    const val MAX_QUESTION_CHARS = 160

    // "Can you / are you able to …" — asking about an ability, not (yet) asking for the work.
    private val CAPABILITY = listOf(
        "هل تستطيع", "هل تقدر", "هل يمكنك", "هل يمكن", "هل بامكانك", "هل باستطاعتك", "هل تعرف", "هل ممكن", "هل يمديك", "هل تقدرين",
        "تستطيع", "تقدر", "تعرف", "يمديك", "ممكن", "بامكانك", "تعرفين", "تقدرين", "تستطيعين",
        "can you", "could you", "can u", "are you able to", "would you be able to", "do you know how to", "is it possible to",
        "is it possible", "do you support", "do you know",
    )
    // "What / why / how does / what do you think …" — asking for information or an opinion.
    private val INFO = listOf(
        "وش رايك", "ايش رايك", "شو رايك", "ما رايك", "وش الفرق", "ما الفرق", "ايش الفرق", "شو الفرق",
        "وش هو", "وش هي", "ما هو", "ما هي", "ايش هو", "ايش هي", "وش يعني", "ايش يعني", "ماذا يعني", "ما معني", "ما معنى",
        "كيف يعمل", "كيف تعمل", "كيف يشتغل", "كيف تشتغل", "ليش", "لماذا", "ليه", "هل الافضل", "ايهما افضل", "وش الافضل", "ايش الافضل",
        "what do you think", "what is your opinion", "whats your opinion", "what is", "what are", "whats", "what does",
        "how does", "how do", "why", "which is better", "is it better",
    )
    // Words that turn "can you …" into a polite request for real work on the user's project.
    private val REQUEST_MARKERS = listOf(
        "لي", "لنا", "عشاني", "علشاني", "me", "us", "please", "pls", "سمحت", "فضلك", "يعافيك",
        "هذا", "هذه", "هذي", "هاذا", "هاذي", "ذا", "ذي", "this", "that", "these", "those", "it", "the", "my", "our",
        "مشروعي", "ملفي", "كودي", "تطبيقي", "موقعي", "صفحتي", "حقي", "حقنا", "عندي", "الحين", "الان",
    )
    // A change to something that exists: "can you add / fix / change …" is a polite order, not a question about ability.
    private val CHANGE_VERBS = listOf(
        "add", "fix", "change", "update", "remove", "delete", "edit", "rename", "refactor", "modify", "replace", "move", "improve",
        "install", "deploy", "publish", "push", "commit", "upgrade", "migrate", "convert", "open", "turn", "switch", "set", "enable", "disable",
        "تضيف", "اضافه", "اضافة", "تعدل", "تعديل", "تغير", "تغيير", "تصلح", "اصلاح", "تحذف", "حذف", "تمسح", "مسح", "تحدث", "تحديث",
        "تستبدل", "استبدال", "تحسن", "تحسين", "تنشر", "نشر", "تثبت", "تثبيت", "تركب", "تركيب", "تحول", "تحويل",
        "تفتح", "فتح", "تفعل", "تفعيل", "تطفي", "تشغل", "تشغيل",
    )
    // An order opening a later clause ("… ؟ صلحه", "…, then fix it") means work was asked for.
    private val IMPERATIVES = listOf(
        "سو", "سوي", "سوه", "سويه", "ابني", "ابن", "انشئ", "اكتب", "عدل", "عدله", "صلح", "صلحه", "اصلح", "اصلحه", "شغل", "شغله",
        "احذف", "اضف", "ضيف", "غير", "حدث", "ركب", "ثبت", "نفذ", "اعمل", "ثم", "بعدين",
        "fix", "build", "create", "make", "write", "add", "change", "update", "delete", "remove", "run", "install",
        "implement", "refactor", "generate", "edit", "rename", "deploy", "then", "now",
    )
    private val LEADING = Regex("^(يا صقر|صقر|hey saqr|hi saqr|saqr|طيب|اوك|ok|okay|so|بس|اقول|hi|hello|hey|مرحبا|هلا|السلام عليكم)\\s+")
    private val FILE_REF = Regex("""(?i)(^|[\s(`'"])[\w./-]+\.(kt|kts|java|js|mjs|cjs|ts|tsx|jsx|py|html?|css|scss|json|md|xml|gradle|ya?ml|sh|txt|sql|go|rs|dart|swift|php|rb|c|cpp|h)\b""")
    private val CLAUSE_BREAK = Regex("""[,.;!?؟،\n]+""")

    private val capability = CAPABILITY.map { norm(it) }.distinct().sortedByDescending { it.length }
    private val info = INFO.map { norm(it) }.distinct().sortedByDescending { it.length }
    private val markers = REQUEST_MARKERS.map { norm(it) }.toSet()
    private val changeVerbs = CHANGE_VERBS.map { norm(it) }.toSet()
    private val imperatives = IMPERATIVES.map { norm(it) }.toSet()

    /** Arabic/English normalisation: no diacritics/tatweel, one alef, ة→ه, ى→ي, apostrophes dropped, punctuation to spaces. */
    internal fun norm(s: String) = s.lowercase()
        .replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
        .replace("'", "").replace("’", "")
        .replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()

    fun classify(text: String, hasImages: Boolean = false): Kind = when {
        SmallTalk.isSmallTalk(text, hasImages) -> Kind.SMALL_TALK
        isQuestion(text, hasImages) -> Kind.QUESTION
        else -> Kind.TASK
    }

    /** True only for a short, self-contained capability/information/opinion question. */
    fun isQuestion(text: String, hasImages: Boolean = false): Boolean {
        val raw = text.trim()
        if (hasImages || raw.isEmpty() || raw.length > MAX_QUESTION_CHARS) return false
        if (raw.startsWith("/") || raw.contains('@') || raw.contains("```") || raw.contains('\n')) return false
        if (FILE_REF.containsMatchIn(raw)) return false
        val clauses = raw.split(CLAUSE_BREAK).map { strip(norm(it)) }.filter { it.isNotEmpty() }
        if (clauses.isEmpty()) return false
        // a later clause that opens with an order ("… ؟ صلحه", "…, then fix it") is a request
        if (clauses.drop(1).any { it.substringBefore(' ') in imperatives }) return false
        val t = strip(norm(raw))
        val cap = capability.firstOrNull { t == it || t.startsWith("$it ") }
        val inf = if (cap == null) info.firstOrNull { t == it || t.startsWith("$it ") } else null
        val opener = cap ?: inf ?: return false
        val rest = t.removePrefix(opener).trim().split(' ').filter { it.isNotEmpty() }
        if (cap == null) return true
        // "can you <verb> <generic thing>": anything specific, personal or a change to what exists is a request
        return rest.none { it in markers || it in changeVerbs || definite(it) } && rest.drop(1).none { it in imperatives }
    }

    /** True when the user asks whether the agent can do something ("هل تستطيع…", "can you…") rather than what something is. */
    fun isCapabilityQuestion(text: String, hasImages: Boolean = false): Boolean {
        if (!isQuestion(text, hasImages)) return false
        val t = strip(norm(text.trim()))
        return capability.any { t == it || t.startsWith("$it ") }
    }

    private fun strip(t: String): String {
        var s = t
        while (true) { val n = s.replaceFirst(LEADING, ""); if (n == s) return s; s = n }
    }

    // an Arabic definite noun ("الالوان", "الخطا") points at something specific in the project; a generic plural ("التطبيقات") does not
    private fun definite(w: String) = w.startsWith("ال") && w.length >= 4 && !w.endsWith("ات")
}

/** v0.2.12 · Did the user ask for something on the phone itself (an app, an alarm, a settings page…)? Pure; tested in V0212Test. */
object PhoneIntent {
    private val WORDS = listOf(
        "جوال", "جوالي", "الجوال", "هاتف", "هاتفي", "الهاتف", "تلفون", "تلفوني", "موبايل", "منبه", "المنبه", "صحيني", "مؤقت", "تايمر",
        "واي فاي", "الواي فاي", "وايفاي", "الوايفاي", "بلوتوث", "البلوتوث", "اتصل", "ارسل رساله", "رساله نصيه", "sms", "الخريطه", "خريطه", "خرائط", "سطوع",
        "البطاريه", "بطاريه", "الاشعارات", "اشعارات", "امكانيه الوصول", "سهوله الاستخدام", "اعدادات الجوال", "اعدادات الهاتف", "اعدادات النظام",
        "افتح تطبيق", "افتح برنامج", "افتح الرابط", "افتح الموقع",
        "phone", "alarm", "timer", "wifi", "wi fi", "bluetooth", "dial", "call", "text message", "maps", "map", "directions",
        "brightness", "battery", "notifications", "accessibility", "android settings", "system settings", "phone settings",
        "open the app", "open app", "open the link", "open link", "airplane", "flashlight", "torch",
    ).map { TurnIntent.norm(it) }

    fun userAsked(text: String): Boolean {
        val t = " " + TurnIntent.norm(text) + " "
        return WORDS.any { w -> t.contains(" $w ") }
    }

    const val REFUSAL = "Error: not run. This is only for a phone or app action the user asked for (open an app, an alarm or timer, a settings page, " +
        "a message, a call, a map or a link). It cannot install anything or set up the development environment. Tell the user what is missing instead."
}
