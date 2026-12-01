package com.ctodrs.saqrcode.core.agent

/**
 * v0.1.85 · A greeting or thanks is a conversation, not a task. When the whole message is small talk the
 * turn runs with no tools at all, so the agent cannot read, edit or run anything just because someone said hello.
 */
object SmallTalk {
    private val words = listOf(
        "مرحبا", "مرحبا بك", "مرحبتين", "هلا", "هلا والله", "اهلا", "أهلا", "اهلين", "أهلين", "أهلا وسهلا", "السلام عليكم", "سلام", "صباح الخير", "مساء الخير",
        "صباح النور", "مساء النور", "كيف حالك", "كيفك", "شلونك", "شخبارك", "وش اخبارك", "وش أخبارك", "ايش اخبارك", "تمام", "شكرا", "شكرًا", "شكرا لك", "يعطيك العافية",
        "الله يعطيك العافية", "مشكور", "ممتاز", "حلو", "جميل", "تسلم", "تسلم ايدك", "اوك", "حسنا", "طيب", "باي", "مع السلامة", "الحمد لله", "هاي",
        "hi", "hello", "hey", "hey there", "hi there", "yo", "good morning", "good evening", "good night", "thanks", "thank you", "thx", "ty", "ok", "okay",
        "cool", "nice", "great", "how are you", "how are you doing", "whats up", "what's up", "sup", "bye", "goodbye", "salam", "salaam", "marhaba", "ahlan",
    )
    private val set = words.map { norm(it) }.toSet()

    private fun norm(s: String) = s.lowercase()
        .replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
        .replace(Regex("[^\\p{L}\\p{N}' ]"), " ").replace(Regex("\\s+"), " ").trim()

    /** True only when the entire message is a greeting or pleasantry (a trailing emoji or punctuation is fine). */
    fun isSmallTalk(text: String, hasImages: Boolean = false): Boolean {
        if (hasImages) return false
        val t = text.trim()
        if (t.isEmpty() || t.length > 40 || t.startsWith("/") || t.contains("@")) return false
        return norm(t) in set
    }
}
