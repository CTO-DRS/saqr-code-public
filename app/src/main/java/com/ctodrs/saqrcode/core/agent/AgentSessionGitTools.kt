package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.services.git.Redact
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// Git tools that need the user's yes: push, commit, release tag.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

/** `git_push` always needs an explicit yes from the user, whatever the approval mode. */
internal suspend fun AgentSession.gitPush(a: JSONObject): String {
    val summary = withContext(Dispatchers.IO) { GitTools.describePush(a, projectDir, git) }
    val card = ChatItem.Approval(emptyList(), action = summary)
    items += card
    val ok = awaitApproval(card, RunWait.Kind.PUSH, summary.lineSequence().firstOrNull().orEmpty())
    if (!ok) return "The user REJECTED the push. Nothing was pushed."
    return withContext(Dispatchers.IO) { GitTools.push(a, projectDir, git) }
}

/** v0.1.84: release publish step. Check first, then an approval card, then tag and push that one tag. */
internal suspend fun AgentSession.releaseTag(): String {
    val check = withContext(Dispatchers.IO) {
        val gradle = listOf("app/build.gradle.kts", "build.gradle.kts").map { File(projectDir, it) }.firstOrNull { it.isFile }?.readText().orEmpty()
        val log = File(projectDir, "CHANGELOG.md").takeIf { it.isFile }?.readText()
        val secrets = projectDir.walkTopDown().maxDepth(4).filter { it.isFile && ReleaseCheck.looksSecret(it.name) }.map { it.relativeTo(projectDir).path }.take(10).toList()
        ReleaseCheck.check(gradle, log, null, secrets)
    }
    val st = withContext(Dispatchers.IO) { if (git.isRepo(projectDir)) git.status(projectDir, withCounts = false) else null }
        ?: return "Error: not a git repository."
    val tags = withContext(Dispatchers.IO) { git.tagNames(projectDir) }
    val plan = ReleaseCheck.planTag(check, tags, st.hasCommits)
    val tag = plan.tag ?: return "Error: " + plan.error
    val url = git.remoteUrl(projectDir, "origin")?.let { Redact.text(it) } ?: return "Error: no remote 'origin'."
    val card = ChatItem.Approval(emptyList(), action = "git tag $tag + push tag\n$url\n" + ReleaseCheck.describe(check).lineSequence().first(),
        actionKind = ChatItem.Approval.ActionKind.PUSH)
    items += card
    val ok = awaitApproval(card, RunWait.Kind.PUSH, "tag $tag")
    if (!ok) return "The user REJECTED the release tag. Nothing was tagged or pushed."
    return withContext(Dispatchers.IO) {
        val r = git.tagAndPush(projectDir, tag, "Release $tag", settings.gitName, settings.gitEmail)
        (if (r.ok) "Tag $tag pushed to origin.\n" else "Error: tag push rejected.\n") + r.lines.joinToString("\n")
    }
}

/** `git_commit` also waits for an explicit yes, showing the message that will be committed. */
internal suspend fun AgentSession.gitCommit(a: JSONObject): String {
    val msg = a.optString("message").trim()
    if (msg.isEmpty()) return "Error: `message` is required."
    val card = ChatItem.Approval(emptyList(), action = "git commit -m \"" + msg.lineSequence().first() + "\"" +
        msg.lineSequence().drop(1).joinToString("\n").let { if (it.isBlank()) "" else "\n\n" + it.trim() },
        actionKind = ChatItem.Approval.ActionKind.COMMIT)
    items += card
    val ok = awaitApproval(card, RunWait.Kind.COMMIT, msg.lineSequence().first())
    if (!ok) return "The user REJECTED the commit. Nothing was committed. Ask what they would like to change."
    return runTool(Tools.GIT_COMMIT, a)
}
