package com.ctodrs.saqrcode.features.ide.domain

import com.ctodrs.saqrcode.core.agent.SlashCommand
import com.ctodrs.saqrcode.core.agent.SlashCommands
import com.ctodrs.saqrcode.shared.settings.SettingsKeys

/**
 * v0.12 «لوحة الأوامر العربية» · Command palette: one search box from any pane that reaches
 * files, slash commands, settings destinations and the sessions sheet. The matching is
 * Arabic-aware (alef/yaa forms, diacritics, tatweel) through [SlashCommands.normalize].
 */
enum class PaletteKind { COMMAND, SETTING, FILE, SESSION }

data class PaletteItem(val kind: PaletteKind, val title: String, val subtitle: String = "", val key: String = "")

object PaletteLogic {

    /** Settings destinations reachable from the palette (Arabic title + English alias keywords); [PaletteItem.key] is the
     *  feature's [SettingsKeys] page, empty = the global Settings screen (Accounts). */
    val settingsEntries: List<PaletteItem> = listOf(
        PaletteItem(PaletteKind.SETTING, "المزوّدون", "providers api key مزود مزودين", SettingsKeys.AI_MODELS),
        PaletteItem(PaletteKind.SETTING, "اللغة", "language عربي english لغة", SettingsKeys.LANGUAGE),
        PaletteItem(PaletteKind.SETTING, "الثيم والاستوديو", "theme studio ثيم مظهر استوديو", SettingsKeys.APPEARANCE),
        PaletteItem(PaletteKind.SETTING, "فريق الوكلاء", "team agent planner reviewer فريق مراجع مخطط", SettingsKeys.AI_AGENT),
        PaletteItem(PaletteKind.SETTING, "الميزانية والأسعار", "budget prices cost ميزانية اسعار تكلفة", SettingsKeys.AI_MODELS),
        PaletteItem(PaletteKind.SETTING, "أوامر الشرطة المخصصة", "custom slash commands أوامر", SettingsKeys.AI_AGENT),
        PaletteItem(PaletteKind.SETTING, "خوادم MCP", "mcp servers stdio خوادم", SettingsKeys.AI_TOOLS),
        PaletteItem(PaletteKind.SETTING, "البناء على الجهاز", "on-device build aapt2 بناء", SettingsKeys.BUILD),
        PaletteItem(PaletteKind.SETTING, "الاشتراك والترخيص", "billing plan subscription اشتراك ترخيص", SettingsKeys.BILLING),
        PaletteItem(PaletteKind.SETTING, "الحسابات", "accounts github gitlab حسابات"),
        PaletteItem(PaletteKind.SETTING, "إعدادات المحرر", "editor font wrap محرر خط", SettingsKeys.EDITOR),
        PaletteItem(PaletteKind.SETTING, "إعدادات الطرفية", "terminal font طرفية", SettingsKeys.TERMINAL),
        PaletteItem(PaletteKind.SETTING, "إعدادات Git", "git sync مزامنة", SettingsKeys.GIT),
        PaletteItem(PaletteKind.SETTING, "الخصوصية", "privacy crash خصوصية أعطال", SettingsKeys.PRIVACY),
    )

    /** The palette's source items: files, slash commands, settings destinations, sessions entry. */
    fun build(files: List<String>, commands: List<SlashCommand>, sessionsTitle: String = "الجلسات"): List<PaletteItem> =
        settingsEntries +
            commands.map { c ->
                PaletteItem(PaletteKind.COMMAND, "/${c.name}", (c.aliases.joinToString(" ") { "/$it" } + " " + c.template.take(80)).trim(), c.name)
            } +
            files.map { PaletteItem(PaletteKind.FILE, it, "", it) } +
            listOf(PaletteItem(PaletteKind.SESSION, sessionsTitle, "sessions جلسات محادثة"))

    /** Arabic-aware ranked search; empty query returns the default-ordered top [limit]. */
    fun search(query: String, items: List<PaletteItem>, limit: Int = 14): List<PaletteItem> {
        if (query.isBlank()) return items.take(limit)
        val tokens = SlashCommands.normalize(query).trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return items.take(limit)
        return items.mapNotNull { item ->
            val hay = SlashCommands.normalize("${item.title} ${item.subtitle}")
            var score = 0
            for (t in tokens) {
                val i = hay.indexOf(t)
                if (i < 0) return@mapNotNull null
                score -= i
                if (i == 0) score += 8
                if (SlashCommands.normalize(item.title) == t) score += 12
            }
            score -= item.title.length / 8
            score += when (item.kind) { PaletteKind.COMMAND -> 3; PaletteKind.SETTING -> 2; PaletteKind.SESSION -> 1; PaletteKind.FILE -> 0 }
            item to score
        }.sortedByDescending { it.second }.take(limit).map { it.first }
    }
}
