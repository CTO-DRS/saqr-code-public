package com.ctodrs.saqrcode.core.agent

/**
 * v0.1.83 · A short list of follow-up requests typed while the agent is busy. They run one by one,
 * in order, each after the previous turn finishes cleanly. A stop, an error or a new chat clears the list,
 * so nothing runs that the user no longer expects.
 */
class PromptQueue(val max: Int = 5) {
    private val items = ArrayDeque<String>()
    val size get() = items.size
    fun list(): List<String> = items.toList()

    /** False when the text is blank or the queue is full. */
    fun add(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty() || items.size >= max) return false
        items.addLast(t)
        return true
    }

    fun next(): String? = items.removeFirstOrNull()
    fun clear() = items.clear()
    fun removeAt(i: Int) { if (i in items.indices) items.removeAt(i) }
}
