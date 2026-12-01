package com.ctodrs.saqrcode.features.ide.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ctodrs.saqrcode.core.agent.Budget
import com.ctodrs.saqrcode.core.agent.Checkpoints

/**
 * The IDE screen's UI state (one per open project screen), shared by its sections:
 * the composer text, image attachments mode, open sheets and dialogs, pending gates.
 */
class IdeUiState {
    // ---- sheets and dialogs
    var showCheckpoints by mutableStateOf(false)
    var showUsage by mutableStateOf(false)
    var confirmRestore by mutableStateOf<Pair<Checkpoints.Point, Checkpoints.Plan>?>(null)
    var budgetPending by mutableStateOf<String?>(null)
    var budgetKind by mutableStateOf(Budget.Kind.MONTHLY)
    /** v0.1.14 «قارن»: the question being compared across two models (null = no duel open). */
    var duelQuestion by mutableStateOf<String?>(null)
    var showSessions by mutableStateOf(false)
    var showMemory by mutableStateOf(false)
    /** v0.1.13: the project's AGENTS.md rules editor. */
    var showRules by mutableStateOf(false)
    /** v0.12: command palette. */
    var showPalette by mutableStateOf(false)
    var batteryDialog by mutableStateOf(false)
    var micRationale by mutableStateOf(false)
    var micDenied by mutableStateOf(false)

    // ---- composer
    var input by mutableStateOf("")
    /** v0.13.4: what was typed before «يا صقر» armed a voice command. */
    var typedPrefix by mutableStateOf("")

    // ---- image attachments (v0.5)
    var imageToCode by mutableStateOf(false)
    var visionPending by mutableStateOf<String?>(null)
    var previewWhenDone by mutableStateOf(false)
    var cameraUri by mutableStateOf<android.net.Uri?>(null)
}
