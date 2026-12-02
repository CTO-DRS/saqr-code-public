package com.ctodrs.saqrcode.service

import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.delegation.ChildPort
import com.ctodrs.saqrcode.features.ide.presentation.Workspace

/**
 * SAQR AI phase 3 · the real child side of a delegation: the project's own [Workspace] session
 * (created without opening its screen, exactly as the Code tab would), so its chat, approvals,
 * checkpoints and TaskState are the ordinary ones and stay available from the Projects section.
 * Called on the main thread (the sessions' own thread).
 */
internal class DelegationPort(private val app: SaqrApp) : ChildPort {
    override fun projectExists(project: String) = !project.startsWith(".") && app.projects.get(project) != null

    override fun busy(project: String): Boolean {
        val a = Workspace.peek(project)?.agent ?: return false
        return a.running || a.queuedCount > 0
    }

    override fun start(project: String, prompt: String): Boolean {
        val a = Workspace.get(project)?.agent ?: return false
        if (a.running) return false
        a.send(prompt)
        return a.running
    }

    override fun resume(project: String): Boolean = Workspace.get(project)?.agent?.resumeInterrupted() == true

    override fun stop(project: String) { Workspace.peek(project)?.agent?.stop() }
}
