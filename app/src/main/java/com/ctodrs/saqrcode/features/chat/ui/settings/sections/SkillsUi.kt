package com.ctodrs.saqrcode.features.chat.ui.settings.sections
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ctodrs.saqrcode.core.agent.skills.InstallPlan
import com.ctodrs.saqrcode.core.agent.skills.InstalledSkill
import com.ctodrs.saqrcode.core.agent.skills.SkillIssue
import com.ctodrs.saqrcode.core.agent.skills.SkillManager
import com.ctodrs.saqrcode.core.agent.skills.SkillRuntime
import com.ctodrs.saqrcode.core.agent.skills.SkillSource
import com.ctodrs.saqrcode.data.GalleryEntry
import com.ctodrs.saqrcode.data.GalleryKit
import com.ctodrs.saqrcode.data.SettingsStore

/**
 * v0.18 «المهارات · Skills» — settings switches, the skills manager sheet, and the one install
 * flow every source shares (gallery, file, paste): plan → refusal reasons or an update dialog
 * with the changelog diff → apply. Everything here acts on real installed data; no button is a
 * placeholder.
 */
class SkillsUi(
    val installed: List<InstalledSkill> = emptyList(),
    val skillsEnabled: Boolean = true,
    val onSkillsEnabled: (Boolean) -> Unit = {},
    val autoAttach: Boolean = false,
    val onAutoAttach: (Boolean) -> Unit = {},
    val topN: Int = SkillRuntime.DEFAULT_TOP_N,
    val onTopN: (Int) -> Unit = {},
    /** The cached gallery entries (for «update available») — parsed only when the manager opens. */
    val gallery: () -> List<GalleryEntry> = { emptyList() },
    val plan: (raw: String, source: SkillSource, sha: String?) -> InstallPlan = { _, _, _ -> InstallPlan.Refused(emptyList()) },
    val apply: (InstallPlan.Ready) -> Unit = {},
    val onEnabled: (String, Boolean) -> Unit = { _, _ -> },
    val onPrivate: (String, Boolean) -> Unit = { _, _ -> },
    val onRate: (String, Int) -> Unit = { _, _ -> },
    val onUninstall: (String) -> Unit = {},
    /** (name, instructions, category, tags) → issues (empty = created). */
    val onCreateLocal: (String, String, String, List<String>) -> List<SkillIssue> = { _, _, _, _ -> emptyList() },
) {
    companion object {
        fun from(settings: SettingsStore): SkillsUi = SkillsUi(
            installed = settings.installedSkills,
            skillsEnabled = settings.skillsEnabled, onSkillsEnabled = { settings.skillsEnabled = it },
            autoAttach = settings.autoAttachSkills, onAutoAttach = { settings.autoAttachSkills = it },
            topN = settings.skillsTopN, onTopN = { settings.skillsTopN = it },
            gallery = { GalleryKit.parseIndex(settings.galleryCache)?.entries ?: emptyList() },
            plan = { raw, src, sha -> SkillManager.plan(raw, src, settings.installedSkills, sha) },
            apply = { p -> applyPlan(settings, p) },
            onEnabled = { id, on -> settings.installedSkills = SkillManager.setEnabled(settings.installedSkills, id, on) },
            onPrivate = { id, on -> settings.installedSkills = SkillManager.setPrivate(settings.installedSkills, id, on) },
            onRate = { id, n -> settings.installedSkills = SkillManager.rate(settings.installedSkills, id, n) },
            onUninstall = { id -> settings.installedSkills = SkillManager.uninstall(settings.installedSkills, id) },
            onCreateLocal = { name, text, cat, tags ->
                val (list, issues) = SkillManager.createLocal(settings.installedSkills, name, text, cat, tags, System.currentTimeMillis())
                if (issues.isEmpty()) settings.installedSkills = list
                issues
            },
        )

        /** One install for every source: skills + the v0.14 pack half (template, commands), stored together. */
        fun applyPlan(settings: SettingsStore, p: InstallPlan.Ready) {
            val now = System.currentTimeMillis()
            if (p.pack.skills.isNotEmpty()) settings.installedSkills = SkillManager.apply(p, settings.installedSkills, now)
            val (cmds, packs) = SkillManager.applyPackPart(p, settings.customCommands,
                com.ctodrs.saqrcode.data.SaqrPackCodec.decodePacks(settings.packsJson), now)
            settings.customCommands = cmds
            if (p.hasProjectPart) settings.packsJson = com.ctodrs.saqrcode.data.SaqrPackCodec.encodePacks(packs)
        }
    }
}

/** The shared install flow: a refusal or update dialog when needed, a direct install otherwise. */
@Stable
class SkillInstaller internal constructor(private val uiRef: () -> SkillsUi) {
    private val ui get() = uiRef()
    internal var pending by mutableStateOf<InstallPlan?>(null)
    internal var done: ((Boolean) -> Unit)? = null

    /**
     * [onResult] gets true once installed (now, or after the user confirms an update) and false
     * when refused or cancelled; [onRefused] runs only for a refusal (its reasons are in the dialog).
     */
    fun install(raw: String, source: SkillSource, sha: String? = null, onRefused: () -> Unit = {}, onResult: (Boolean) -> Unit = {}) {
        when (val p = ui.plan(raw, source, sha?.takeIf { it.isNotBlank() })) {
            is InstallPlan.Refused -> { pending = p; onRefused(); onResult(false) }
            is InstallPlan.Ready -> if (p.updates.isNotEmpty()) { pending = p; done = onResult } else { ui.apply(p); onResult(true) }
        }
    }

    internal fun confirm() {
        val p = pending as? InstallPlan.Ready ?: return
        ui.apply(p); pending = null
        done?.invoke(true); done = null
    }

    internal fun dismiss() { pending = null; done?.invoke(false); done = null }
}

@Composable
fun rememberSkillInstaller(ui: SkillsUi): SkillInstaller {
    // the settings screen rebuilds SkillsUi on every change; the installer (and an open dialog) must survive that
    val latest = androidx.compose.runtime.rememberUpdatedState(ui)
    val inst = remember { SkillInstaller { latest.value } }
    SkillInstallDialogs(inst)
    return inst
}
