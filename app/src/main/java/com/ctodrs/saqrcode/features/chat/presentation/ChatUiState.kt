package com.ctodrs.saqrcode.features.chat.presentation

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.ctodrs.saqrcode.core.agent.Budget
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.core.agent.SlashCommand

/** Everything the chat screen shows. Stateless so it can be previewed and screenshot-tested. */
class ChatUiState(
    val items: List<ChatItem>,
    val running: Boolean,
    val step: Int,
    val maxSteps: Int,
    val contextTokens: Int,
    val contextWindow: Int,
    val providerId: String,
    val model: String,
    val models: List<String>,
    val ready: Boolean,
    val projectFiles: () -> List<String> = { emptyList() },
    val customCommands: List<SlashCommand> = emptyList(),
    /** Tokens used this session (input + output) and their cost in USD (null = no price known). */
    val sessionTokens: Long = 0,
    val sessionCost: Double? = null,
    val usageEstimated: Boolean = false,
    /** v0.8 team mode: the reviewer's own spend, shown separately in the meter. */
    val reviewTokens: Long = 0,
    val reviewCost: Double? = null,
    /** v0.8 team mode: the planner's own spend. */
    val plannerTokens: Long = 0,
    val plannerCost: Double? = null,
    val budget: Double? = null,
    val monthSpent: Double = 0.0,
    /** v0.1.15: today's spend and the optional daily cap. */
    val todaySpent: Double = 0.0,
    val dailyBudget: Double? = null,
    /** Images attached in the composer, not sent yet. */
    val pendingImages: List<com.ctodrs.saqrcode.core.agent.ImagePart> = emptyList(),
    /** The pending images go out as an "Image → Code" request. */
    val imageToCode: Boolean = false,
    /** v0.6: dictation state for the mic button. */
    val voice: VoiceUi = VoiceUi(),
    /** v0.6: key of the assistant message being read aloud, or -1. */
    val speakingKey: Long = -1L,
    /** v0.1.83: follow-ups waiting for the running turn to finish. */
    val queued: Int = 0,
) {
    val budgetLevel get() = Budget.level(monthSpent, budget)
    val dailyBudgetLevel get() = Budget.level(todaySpent, dailyBudget)
}
