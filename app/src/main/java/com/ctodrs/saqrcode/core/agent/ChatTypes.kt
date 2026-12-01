package com.ctodrs.saqrcode.core.agent

/** A proposed file change awaiting (or past) approval. */
data class FileChange(val path: String, val before: String?, val after: String?) {
    val isDelete get() = after == null
    val isNew get() = before == null
}

/** Majlis: pure helpers for regenerate / edit-and-resend. */
object Rewind {
    const val NOTE_REGENERATE = "Note: the user asked for this reply to be regenerated. Files changed by the discarded attempt are still on disk. Re-read files before editing them."
    const val NOTE_EDIT = "Note: the user edited their earlier message and the conversation continues from it. Files changed after that message are still on disk. Re-read files before editing them."
    fun lastUserIndex(items: List<ChatItem>): Int = items.indexOfLast { it is ChatItem.User }
    fun indexOfUser(items: List<ChatItem>, target: ChatItem.User): Int = items.indexOfFirst { it === target }
}

/** One entry of the agent's live plan (maintained by the model through `update_plan`). */
data class PlanItem(val title: String, val status: String) {
    val done get() = status == "done"
    val active get() = status == "in_progress"
}
