package com.ctodrs.saqrcode.core.agent

// Installed skills attached to a run.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

/**
 * Chooses this run's skills once: the enabled skills the user named as `${'$'}id`, plus — with
 * autoAttachSkills on — the top-N relevant ones. Each attachment is audited with its reason,
 * shown as a quiet pill and counted in the skill's usage. Never throws.
 */
internal fun AgentSession.attachSkills(request: String) {
    if (runSkills != null) return
    val installed = runCatching { settings.installedSkills }.getOrDefault(emptyList())
    val picked = com.ctodrs.saqrcode.core.agent.skills.SkillRuntime.select(installed, request, settings.skillsEnabled, settings.autoAttachSkills, settings.skillsTopN)
    runSkills = picked
    if (picked.isEmpty()) return
    for (a in picked) {
        audit("skills", Risk.SAFE, AuditEntry.Decision.AUTO, true, 0, com.ctodrs.saqrcode.core.agent.skills.SkillRuntime.auditLine(a), null)
        items += ChatItem.Notice("${a.skill.name}|${a.skill.version}|${a.reason}", kind = ChatItem.Notice.Kind.SKILL, count = if (a.explicit) 1 else 0)
    }
    runCatching { settings.installedSkills = com.ctodrs.saqrcode.core.agent.skills.SkillManager.recordUse(installed, picked.map { it.skill.id }) }
    markDirty()
}

/** The installed-skills section for [role] (null = the single agent): enveloped, permission-bounded, empty when none apply. */
internal fun AgentSession.skillSection(role: AgentRole?): String =
    com.ctodrs.saqrcode.core.agent.skills.SkillRuntime.section(runSkills.orEmpty(), role)
