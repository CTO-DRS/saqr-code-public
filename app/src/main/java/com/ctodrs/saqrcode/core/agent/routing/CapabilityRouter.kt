package com.ctodrs.saqrcode.core.agent.routing

import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.Chief
import com.ctodrs.saqrcode.core.agent.SmallTalk

/*
 * SAQR AI · phase 2 «التوجيه الذكي» · CapabilityRouter.
 *
 * One pure decision per request in the unified chat: what kind of task it is, which capability
 * answers it, which project, which roles, where it runs, whether the user must approve, and —
 * when the request is genuinely unclear — the one question to ask instead of guessing.
 *
 * It composes, never replaces: [SmallTalk] for chit-chat, [TurnIntent] for questions about what Saqr can do (v0.2.12), [Chief.classify] for the six team
 * intents (unchanged, so every existing routing test still holds) and [Chief.select] for the
 * roles. The capability signals below only add what the parent chat needs on top.
 * No Android, no model call: the session may pass the cheap model's intent in [route].
 */

/** Who answers. */
enum class Capability(val id: String) {
    /** The parent chat answers itself (conversation, general questions). */
    CHAT("chat"),
    /** The app's own settings and screens (app_control, with its APP approval card). */
    APP_CONTROL("app_control"),
    /** Code work in a project session (Saqr Code). */
    CODE("code"),
    /** The shared cloud computer. */
    CLOUD("cloud"),
    DESIGN("design"),
    ANALYSIS("analysis"),
    RESEARCH("research"),
}

/** Where the work runs. */
enum class Venue(val id: String) {
    /** The `.saqr-chat` parent session. */
    PARENT("parent"),
    /** A project's own AgentSession (phase 3 delegates there). */
    PROJECT("project"),
    /** The shared cloud computer (phase 5 CloudHub). */
    CLOUD("cloud"),
}

/** What the user must approve before the work starts (per-action approvals inside a run stay as they are). */
enum class ApprovalNeed(val id: String) {
    /** Nothing up front; the run's existing per-action approvals still apply. */
    NONE("none"),
    /** The existing APP approval card of app_control. */
    APP_CARD("app_card"),
    /** Spends cloud minutes or money: confirm before starting. */
    COST("cost"),
    /** Destructive or outward (delete a project, force-push, publish): always confirm. */
    DESTRUCTIVE("destructive"),
}

/** One question instead of a guess. [options] are (id, label); the first is the recommended one. */
data class Clarification(val reason: Reason, val question: String, val options: List<Pair<String, String>>) {
    enum class Reason { ANSWER_OR_CHANGE, EXPLAIN_OR_FIX, WHICH_PROJECT, NO_SIGNAL }
}

/** What the session knows when a request arrives. */
data class RouteContext(
    val request: String,
    /** True in the parent chat (`.saqr-chat`); false inside a project session. */
    val fromChat: Boolean,
    /** The project session's own project (null in the parent chat). */
    val currentProject: String? = null,
    /** The user's projects (visible names; dot-folders already excluded). */
    val projects: List<String> = emptyList(),
    /** The project the user worked on last (preferred when the chat does not name one). */
    val recentProject: String? = null,
    val enabledRoles: Set<AgentRole> = AgentRole.entries.toSet(),
    val hasImages: Boolean = false,
)

data class Route(
    val intent: Chief.Intent,
    val capability: Capability,
    val venue: Venue,
    /** The target project; null for the parent's own work, a new project, or while [clarify] is pending. */
    val project: String?,
    val roles: List<AgentRole>,
    val approval: ApprovalNeed,
    /** Non-null = ask this before doing anything. */
    val clarify: Clarification?,
    /** 0..100: rules agreed (high), a fallback was used (medium), unclear (low). */
    val confidence: Int,
    /** Why, for the log and the tests (English, never shown raw). */
    val reasons: List<String>,
) {
    val needsApproval get() = approval != ApprovalNeed.NONE
    val needsClarification get() = clarify != null
    /** Phase 3: a delegation to a project session is needed. */
    val delegates get() = venue == Venue.PROJECT && project != null && clarify == null
}

object CapabilityRouter {

    // ---- capability signals. English as whole words; Arabic as normalised substrings.
    private fun en(vararg w: String) = Regex("""(?i)\b(${w.joinToString("|")})\b""")
    private fun has(t: String, stems: List<String>) = stems.any { t.contains(norm(it)) }

    private val appEn = en("theme", "dark mode", "light mode", "app icon", "app language", "font size", "settings screen", "open settings",
        "open the settings", "turn on notifications", "change the language", "switch the language")
    private val appAr = listOf("الثيم", "ثيم", "الوضع الليلي", "الوضع الداكن", "الوضع الفاتح", "الوضع النهاري", "أيقونة التطبيق", "ايقونة التطبيق",
        "لغة التطبيق", "غير اللغة", "غيّر اللغة", "افتح الإعدادات", "افتح الاعدادات", "إعدادات التطبيق", "اعدادات التطبيق", "حجم الخط", "مظهر التطبيق")
    private val cloudEn = en("cloud computer", "cloud machine", "cloud desktop", "the cloud box", "remote desktop", "desktop screenshot", "on the vm",
        "virtual machine", "sandbox", "on the server")
    private val cloudAr = listOf("الكمبيوتر السحابي", "كمبيوتر صقر", "الحاسوب السحابي", "الجهاز السحابي", "سطح المكتب", "على السحابة", "على السيرفر",
        "الخادم السحابي", "الآلة الافتراضية")
    private val designEn = en("design", "redesign", "ui", "ux", "user experience", "user interface", "colors", "colours", "color palette", "palette",
        "logo", "icon set", "layout", "mockup", "wireframe", "typography", "look and feel", "dark theme for", "visual")
    private val designAr = listOf("صمم", "صمّم", "تصميم", "التصميم", "واجهة", "الواجهة", "الوان", "ألوان", "الألوان", "لوحة الألوان", "شعار", "تجربة المستخدم",
        "تخطيط الشاشة", "مظهر", "شكل الشاشة", "الخطوط", "ايقونات", "أيقونات")
    private val analysisEn = en("analy[sz]e", "analysis", "report", "reports", "dataset", "data set", "spreadsheet", "excel", "csv", "pdf", "statistics",
        "chart", "charts", "summari[sz]e (this|the) (document|file|pdf|report)", "insights", "kpi", "kpis")
    private val analysisAr = listOf("حلل", "حلّل", "تحليل", "تقرير", "تقارير", "البيانات", "بيانات", "جدول بيانات", "إكسل", "اكسل", "ملف pdf", "pdf",
        "احصائيات", "إحصائيات", "إحصاء", "رسم بياني", "مخطط بياني", "لخص المستند", "لخّص المستند", "لخص الملف", "مؤشرات")
    /** A request that names code (then app/design words are about the project, not the Saqr app). */
    private val codeEn = en("code", "function", "class", "screen", "component", "repo", "repository", "project", "kotlin", "compose",
        "android", "build", "gradle", "test", "tests", "commit", "api", "endpoint", "database", "html", "css", "react", "flutter")
    private val codeAr = listOf("كود", "الكود", "دالة", "كلاس", "شاشة", "الشاشة", "المستودع", "مشروع", "المشروع", "اختبار", "قاعدة البيانات",
        "صفحة", "الصفحة", "كومبوننت", "مكوّن")
    private val destructiveEn = en("delete (the|this|my) (project|repo|repository)", "remove (the|this|my) (project|repo)", "force[- ]push", "push --force",
        "reset --hard", "rm -rf", "wipe", "drop (the )?(database|table)", "publish", "deploy", "release to")
    private val destructiveAr = listOf("احذف المشروع", "حذف المشروع", "امسح المشروع", "احذف المستودع", "دفع إجباري", "دفع اجباري", "امسح كل", "احذف كل",
        "احذف قاعدة البيانات", "انشر", "نشر التطبيق", "ارفع للمتجر")
    private val newProjectWord = Regex("""(?i)\b(new|another)\b""")

    /** Arabic-insensitive normalisation shared by every check (tashkeel, alef forms, taa marbuta). */
    internal fun norm(s: String) = s.lowercase()
        .replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي').replace('ة', 'ه')

    private fun arabic(s: String) = s.any { it in '\u0600'..'\u06FF' }

    /** The user's answer to a [Clarification]: a forced intent and/or the project they picked. */
    data class Pick(val intent: Chief.Intent? = null, val project: String? = null)

    fun route(ctx: RouteContext, modelIntent: Chief.Intent? = null, pick: Pick? = null): Route {
        val raw = ctx.request.trim()
        val t = norm(raw)
        val ar = arabic(raw)
        val why = ArrayList<String>()

        // 1) conversation: no tools, no team, the parent answers
        if (pick == null && (raw.isEmpty() || SmallTalk.isSmallTalk(raw, ctx.hasImages))) {
            why += "small talk"
            return Route(Chief.Intent.CHAT, Capability.CHAT, Venue.PARENT, null, emptyList(), ApprovalNeed.NONE, null, 95, why)
        }

        val mentioned = mentionedProject(raw, ctx.projects)
        val codey = codeEn.containsMatchIn(raw) || has(t, codeAr) || mentioned != null

        // 2) the app itself (only from the parent chat, and only when the request is not about a project's code)
        if (pick == null && ctx.fromChat && !codey && (appEn.containsMatchIn(raw) || has(t, appAr))) {
            why += "asks to change the Saqr app itself"
            return Route(Chief.Intent.APP_CONTROL, Capability.APP_CONTROL, Venue.PARENT, null, emptyList(), ApprovalNeed.APP_CARD, null, 85, why)
        }

        // 2b) v0.2.12: a capability question ("هل تستطيع بناء تطبيق؟", "can you build an app?") is answered, not staffed or delegated
        if (pick == null && TurnIntent.isCapabilityQuestion(raw, ctx.hasImages)) {
            why += "a question about what Saqr can do: answer it"
            return Route(Chief.Intent.QUESTION, if (ctx.fromChat) Capability.CHAT else Capability.CODE, if (ctx.fromChat) Venue.PARENT else Venue.PROJECT,
                if (ctx.fromChat) null else ctx.currentProject, emptyList(), ApprovalNeed.NONE, null, 85, why)
        }

        // 3) the cloud computer
        if (pick?.intent == null && (cloudEn.containsMatchIn(raw) || has(t, cloudAr))) {
            why += "names the cloud computer"
            val project = mentioned ?: ctx.currentProject
            return Route(Chief.Intent.CLOUD, Capability.CLOUD, Venue.CLOUD, project, emptyList(), ApprovalNeed.COST, null, 80, why)
        }

        // 4) the team intents, unchanged (rules first; the cheap model only settles an ambiguous call)
        val cls = Chief.classify(raw)
        val forced = pick?.intent
        val modelUsed = forced == null && cls.ambiguous && modelIntent != null && modelIntent.modelChoice
        var intent = forced ?: if (modelUsed) modelIntent!! else cls.intent
        why += "chief: ${cls.intent.id}" + (if (cls.ambiguous) " (ambiguous: ${cls.reason})" else "") +
            (if (modelUsed) " → model: ${intent.id}" else "") + (if (forced != null) " → user: ${forced.id}" else "")
        val baseIntent = intent

        // 5) capability refinements on top of the team intent; a clear design/analysis signal settles a "no clear signal" call
        val design = designEn.containsMatchIn(raw) || has(t, designAr)
        val analysis = analysisEn.containsMatchIn(raw) || has(t, analysisAr)
        val weak = cls.ambiguous && cls.reason == "no clear signal"
        val ambiguous = cls.ambiguous && !modelUsed && forced == null && !(weak && (design || analysis))
        if (!ambiguous && forced == null && intent in setOf(Chief.Intent.EDIT, Chief.Intent.QUESTION) && design && !analysis) {
            intent = Chief.Intent.DESIGN; why += "design signals"
        } else if (!ambiguous && forced == null && intent in setOf(Chief.Intent.QUESTION, Chief.Intent.RESEARCH, Chief.Intent.EDIT) && analysis && !codey) {
            intent = Chief.Intent.ANALYSIS; why += "analysis signals"
        }

        val capability = when (intent) {
            Chief.Intent.QUESTION -> if (codey || !ctx.fromChat) Capability.CODE else Capability.CHAT
            Chief.Intent.RESEARCH -> Capability.RESEARCH
            Chief.Intent.DESIGN -> Capability.DESIGN
            Chief.Intent.ANALYSIS -> Capability.ANALYSIS
            Chief.Intent.CHAT -> Capability.CHAT
            Chief.Intent.APP_CONTROL -> Capability.APP_CONTROL
            Chief.Intent.CLOUD -> Capability.CLOUD
            else -> Capability.CODE
        }

        // 6) where: project work runs in a project session; the parent keeps chat, research and documents
        val projectWork = capability == Capability.CODE ||
            (capability == Capability.DESIGN && ((baseIntent == Chief.Intent.EDIT && !weak) || codey || !ctx.fromChat)) ||
            ((capability == Capability.RESEARCH || capability == Capability.ANALYSIS) && (mentioned != null || !ctx.fromChat))
        val venue = if (projectWork) Venue.PROJECT else Venue.PARENT

        // 7) which project
        var clarify: Clarification? = null
        var project: String? = null
        var confidence = if (ambiguous) 45 else if (modelUsed) 70 else 85
        val picked = pick?.project?.takeIf { it in ctx.projects }
        if (venue == Venue.PROJECT) {
            when {
                picked != null -> { project = picked; why += "user picked $picked" }
                intent == Chief.Intent.NEW_PROJECT && (mentioned == null || newProjectWord.containsMatchIn(raw) || has(t, listOf("جديد"))) ->
                    why += "a new project: no existing target"
                mentioned != null -> { project = mentioned; why += "names project $mentioned" }
                !ctx.fromChat && ctx.currentProject != null -> { project = ctx.currentProject; why += "inside project ${ctx.currentProject}" }
                ctx.projects.size == 1 -> { project = ctx.projects.first(); why += "the only project" }
                ctx.projects.isEmpty() -> { why += "no projects yet" }
                else -> {
                    clarify = whichProject(ctx, ar)
                    confidence = minOf(confidence, 50)
                    why += "several projects, none named"
                }
            }
        }

        // 8) a genuinely unclear request: one question, recommended answer first
        if (clarify == null && ambiguous) {
            clarify = ambiguity(cls, ar)
            why += "ask: ${clarify.reason}"
        }

        // 9) roles (the Chief's minimum team, honouring the user's role switches)
        val roles = if (venue == Venue.PROJECT || capability == Capability.RESEARCH || capability == Capability.ANALYSIS)
            Chief.select(intent, raw, ctx.enabledRoles).roles else emptyList()

        // 10) approval up front
        val approval = when {
            destructiveEn.containsMatchIn(raw) || has(t, destructiveAr) -> ApprovalNeed.DESTRUCTIVE
            AgentRole.DEPLOYMENT in roles -> ApprovalNeed.DESTRUCTIVE
            else -> ApprovalNeed.NONE
        }
        if (approval != ApprovalNeed.NONE) why += "approval: ${approval.id}"

        return Route(intent, capability, venue, project, roles, approval, clarify, confidence, why)
    }

    /**
     * The project a request names: a whole-token match of a project name (case, spaces, dashes and
     * underscores ignored; ≥ 3 characters; a name of 7+ characters may also span words). Several matches → the longest; an exact tie → null (ask).
     */
    /**
     * SAQR AI phase 4: the intent a project's team runs with. The Chief's rules never return DESIGN or
     * ANALYSIS, so a clear (non-ambiguous) change with design signals and no analysis signals becomes
     * DESIGN (the Designer), and a clear question or research request with analysis signals becomes
     * ANALYSIS (the read-only Analyst). Everything else keeps the Chief's own intent. Pure.
     */
    fun teamIntent(cls: Chief.Classification, request: String): Chief.Intent {
        if (cls.ambiguous) return cls.intent
        val t = norm(request)
        val design = designEn.containsMatchIn(request) || has(t, designAr)
        val analysis = analysisEn.containsMatchIn(request) || has(t, analysisAr)
        return when {
            cls.intent == Chief.Intent.EDIT && design && !analysis -> Chief.Intent.DESIGN
            cls.intent in setOf(Chief.Intent.QUESTION, Chief.Intent.RESEARCH) && analysis && !design -> Chief.Intent.ANALYSIS
            else -> cls.intent
        }
    }

    fun mentionedProject(request: String, projects: List<String>): String? {
        fun squash(s: String) = norm(s).replace(Regex("[\\s_\\-.]+"), "")
        val words = norm(request).split(Regex("[^\\p{L}\\p{N}_\\-.]+")).filter { it.isNotBlank() }
        val joined = squash(request)
        val hits = projects.filter { p ->
            val q = squash(p)
            q.length >= 3 && (words.any { squash(it) == q } || (q.length >= 7 && joined.contains(q)))
        }
        if (hits.isEmpty()) return null
        val best = hits.maxOf { squash(it).length }
        return hits.filter { squash(it).length == best }.singleOrNull()
    }

    private fun whichProject(ctx: RouteContext, ar: Boolean): Clarification {
        val ordered = (listOfNotNull(ctx.recentProject?.takeIf { it in ctx.projects }) + ctx.projects).distinct().take(3)
        val opts = ordered.map { "project:$it" to it } + ("new" to if (ar) "مشروع جديد" else "A new project")
        return Clarification(Clarification.Reason.WHICH_PROJECT, if (ar) "على أي مشروع أعمل؟" else "Which project should I work on?", opts)
    }

    private fun ambiguity(cls: Chief.Classification, ar: Boolean): Clarification = when (cls.intent) {
        Chief.Intent.BUG_FIX -> Clarification(Clarification.Reason.EXPLAIN_OR_FIX,
            if (ar) "تريد أن أشرح سبب الخطأ أم أصلحه؟" else "Should I explain the error or fix it?",
            listOf("fix" to (if (ar) "أصلحه" else "Fix it"), "explain" to (if (ar) "اشرح فقط" else "Just explain")))
        else -> if (cls.reason.startsWith("question form")) Clarification(Clarification.Reason.ANSWER_OR_CHANGE,
            if (ar) "تريد جواباً فقط أم أنفّذ التغيير؟" else "Do you want an answer, or should I make the change?",
            listOf("change" to (if (ar) "نفّذ التغيير" else "Make the change"), "answer" to (if (ar) "جاوب فقط" else "Just answer")))
        else Clarification(Clarification.Reason.NO_SIGNAL,
            if (ar) "ما المطلوب بالضبط: تعديل في مشروع أم سؤال؟" else "What exactly do you need: a change in a project, or an answer?",
            listOf("change" to (if (ar) "تعديل في مشروع" else "A change"), "answer" to (if (ar) "سؤال" else "An answer")))
    }

    /** The user's tap on a [Clarification] option, as a [Pick] for the next [route] call. */
    fun answer(optionId: String): Pick = when {
        optionId.startsWith("project:") -> Pick(project = optionId.removePrefix("project:"))
        optionId == "new" -> Pick(intent = Chief.Intent.NEW_PROJECT)
        optionId == "fix" -> Pick(intent = Chief.Intent.BUG_FIX)
        optionId == "explain" || optionId == "answer" -> Pick(intent = Chief.Intent.QUESTION)
        optionId == "change" -> Pick(intent = Chief.Intent.EDIT)
        else -> Pick()
    }
}
