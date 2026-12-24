package com.grabsterstudios.materialx.model

import java.time.LocalDate

/** "Only posts with…" in advanced search. */
enum class SearchMedia(val operator: String) { Photos("filter:images"), Videos("filter:videos"), Links("filter:links") }

/**
 * Advanced search as fields, and as the text X searches for (its search operators). [parse] reads
 * a query back into fields; whatever it doesn't know stays in [words], so nothing is lost.
 */
data class SearchQuery(
    val words: String = "",
    val phrase: String = "",
    /** Words that must not appear. */
    val none: List<String> = emptyList(),
    val from: String = "",
    val to: String = "",
    val since: LocalDate? = null,
    /** The last day included (X's own `until:` leaves its day out). */
    val until: LocalDate? = null,
    val minLikes: Int? = null,
    val minReposts: Int? = null,
    val minReplies: Int? = null,
    val lang: String? = null,
    val media: Set<SearchMedia> = emptySet(),
) {
    fun text(): String = buildList {
        words.trim().takeIf { it.isNotEmpty() }?.let(::add)
        phrase.replace("\"", "").trim().takeIf { it.isNotEmpty() }?.let { add("\"$it\"") }
        none.map { it.trim().trimStart('-') }.filter { it.isNotEmpty() }.forEach { add(if (it.any(Char::isWhitespace)) "-\"$it\"" else "-$it") }
        handle(from)?.let { add("from:$it") }
        handle(to)?.let { add("to:$it") }
        since?.let { add("since:$it") }
        until?.let { add("until:${it.plusDays(1)}") }
        minLikes?.takeIf { it > 0 }?.let { add("min_faves:$it") }
        minReposts?.takeIf { it > 0 }?.let { add("min_retweets:$it") }
        minReplies?.takeIf { it > 0 }?.let { add("min_replies:$it") }
        lang?.takeIf { it.isNotBlank() }?.let { add("lang:$it") }
        SearchMedia.entries.filter { it in media }.forEach { add(it.operator) }
    }.joinToString(" ")

    companion object {
        // A quoted phrase (maybe with an operator or minus in front) or a run without spaces.
        private val TOKEN = Regex("""[^\s"]*"[^"]*"|\S+""")

        private fun handle(s: String): String? = s.trim().trimStart('@').takeWhile { it.isLetterOrDigit() || it == '_' }.takeIf { it.isNotEmpty() }

        fun parse(text: String): SearchQuery {
            var q = SearchQuery()
            val rest = mutableListOf<String>()
            // Groups like (from:a OR from:b) have no field of their own: left whole.
            if (text.contains('(') || Regex("""\bOR\b""").containsMatchIn(text)) return SearchQuery(words = text.trim())
            for (token in TOKEN.findAll(text).map { it.value }) {
                val value = token.substringAfter(':', "")
                fun date() = runCatching { LocalDate.parse(value) }.getOrNull()
                val next = when (token.substringBefore(':', "").lowercase()) {
                    "from" -> if (q.from.isEmpty()) handle(value)?.let { q.copy(from = it) } else null
                    "to" -> if (q.to.isEmpty()) handle(value)?.let { q.copy(to = it) } else null
                    "since" -> if (q.since == null) date()?.let { q.copy(since = it) } else null
                    "until" -> if (q.until == null) date()?.let { q.copy(until = it.minusDays(1)) } else null
                    "min_faves" -> if (q.minLikes == null) value.toIntOrNull()?.let { q.copy(minLikes = it) } else null
                    "min_retweets" -> if (q.minReposts == null) value.toIntOrNull()?.let { q.copy(minReposts = it) } else null
                    "min_replies" -> if (q.minReplies == null) value.toIntOrNull()?.let { q.copy(minReplies = it) } else null
                    "lang" -> if (q.lang == null && value.isNotEmpty()) q.copy(lang = value) else null
                    "filter" -> SearchMedia.entries.firstOrNull { it.operator == token.lowercase() }?.let { q.copy(media = q.media + it) }
                    "" -> when {
                        token.length > 2 && token.startsWith('"') && token.endsWith('"') && q.phrase.isEmpty() -> q.copy(phrase = token.trim('"'))
                        token.length > 1 && token.startsWith('-') && token[1] != '-' -> q.copy(none = q.none + token.drop(1).trim('"'))
                        else -> null
                    }
                    else -> null
                }
                if (next != null) q = next else rest += token
            }
            return q.copy(words = rest.joinToString(" "))
        }
    }
}

/** The latest searches first, each once (case ignored), at most [max]. */
fun List<String>.withRecent(query: String, max: Int = 20): List<String> {
    val q = query.trim()
    if (q.isEmpty()) return this
    return (listOf(q) + filterNot { it.equals(q, ignoreCase = true) }).take(max)
}
