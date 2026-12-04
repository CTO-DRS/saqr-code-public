package com.ctodrs.saqrcode.core.agent

/**
 * v0.2.12 · Which language the user writes in, so the agent's cards follow it (an Arabic chat never gets an
 * English ask_user card). Code, file names and links do not count. Pure; tested in V0212Test.
 */
object UserLanguage {
    enum class Lang { ARABIC, ENGLISH, UNKNOWN }

    private val ARABIC = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF\\uFB50-\\uFDFF\\uFE70-\\uFEFF]")
    private val LATIN = Regex("[A-Za-z]")
    private val CODE = Regex("""```[\s\S]*?```|`[^`]*`|https?://\S+|[\w./-]+\.[A-Za-z]{1,5}\b""")

    fun hasArabic(s: String?): Boolean = s != null && ARABIC.containsMatchIn(s)

    /** Arabic when Arabic letters are at least a third of the letters outside code, file names and links. */
    fun of(text: String): Lang {
        val t = CODE.replace(text, " ")
        val ar = ARABIC.findAll(t).count()
        val la = LATIN.findAll(t).count()
        return when {
            ar == 0 && la == 0 -> Lang.UNKNOWN
            ar >= 2 && ar * 2 >= la -> Lang.ARABIC
            la > 0 -> Lang.ENGLISH
            else -> Lang.UNKNOWN
        }
    }

    /** The language of the newest message that has one ([messages] oldest first). */
    fun latest(messages: List<String>): Lang = messages.asReversed().asSequence().map { of(it) }.firstOrNull { it != Lang.UNKNOWN } ?: Lang.UNKNOWN
}
