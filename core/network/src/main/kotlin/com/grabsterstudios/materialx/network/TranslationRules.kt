package com.grabsterstudios.materialx.network

/** When a post is in another language (D67). Pure, so it's tested. */
object TranslationRules {
    /** X's `lang` codes that aren't a language: undetermined, no text, media/hashtag/mention/cashtag only, art. */
    private val NOT_A_LANGUAGE = setOf("und", "zxx", "qme", "qht", "qam", "qst", "qct", "art", "mis", "mul")

    /** "in" → "id", "iw" → "he", "zh-Hant" / "zh-TW" → "zh", "pt-BR" → "pt": one code per language. */
    fun normalize(code: String?): String? {
        val base = code?.trim()?.lowercase()?.replace('_', '-')?.substringBefore('-')?.takeIf { it.isNotEmpty() } ?: return null
        return when (base) {
            "in" -> "id"
            "iw" -> "he"
            "ji" -> "yi"
            "jw" -> "jv"
            "nb", "nn" -> "no"
            "fil" -> "tl"
            else -> base
        }
    }

    /** True when a post in [lang] should be translated for someone reading [target]. */
    /** A "translation" that isn't one: from the target language itself, or the same words back. */
    fun isSameLanguage(source: String?, target: String, translated: String, original: String): Boolean {
        if (normalize(source) == normalize(target)) return true
        // Mostly the same words back (X's `lang` was wrong and the "translation" only reworded it).
        val a = words(translated)
        val b = words(original)
        if (a.isEmpty() || b.isEmpty()) return translated.filter { it.isLetterOrDigit() }.equals(original.filter { it.isLetterOrDigit() }, ignoreCase = true)
        return a.intersect(b).size >= 0.6 * minOf(a.size, b.size)
    }

    private fun words(text: String): Set<String> =
        Regex("\\p{L}{3,}").findAll(text.lowercase()).map { it.value }.toSet()

    fun shouldTranslate(lang: String?, target: String?): Boolean {
        val from = normalize(lang) ?: return false
        if (from in NOT_A_LANGUAGE) return false
        val to = normalize(target) ?: return false
        return from != to
    }
}
