package com.grabsterstudios.materialx.ui.compose

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** What a highlighted part of a post being written is. */
enum class EntityKind { Mention, Hashtag, Link }

data class Entity(val start: Int, val end: Int, val kind: EntityKind)

/** The @mention or #hashtag the cursor is at the end of: [start] is the sigil, [end] the cursor. */
data class Token(val sigil: Char, val query: String, val start: Int, val end: Int) {
    /** What to ask for suggestions: the token with its sigil. */
    val text get() = "$sigil$query"
}

/**
 * Text logic for the composer: which parts are mentions, hashtags and links (highlighted as you
 * type, as x.com does), which token the cursor is in (for suggestions), and completing it.
 */
object ComposerText {
    private val url = Regex("""https?://[^\s]+""")
    // X's rules, simplified: a mention is up to 15 letters, digits or _ after an @ that doesn't
    // follow a word character; a hashtag needs at least one non-digit.
    private val mention = Regex("""(?<![\p{L}\p{N}_@])@[A-Za-z0-9_]{1,15}(?![A-Za-z0-9_])""")
    private val hashtag = Regex("""(?<![\p{L}\p{N}_&#])#[\p{L}\p{N}_]*[\p{L}_][\p{L}\p{N}_]*""")

    fun entities(text: String): List<Entity> {
        val links = url.findAll(text).map { Entity(it.range.first, it.range.last + 1, EntityKind.Link) }.toList()
        fun outsideLinks(r: IntRange) = links.none { r.first < it.end && r.last + 1 > it.start }
        val mentions = mention.findAll(text).filter { outsideLinks(it.range) }
            .map { Entity(it.range.first, it.range.last + 1, EntityKind.Mention) }
        val tags = hashtag.findAll(text).filter { outsideLinks(it.range) }
            .map { Entity(it.range.first, it.range.last + 1, EntityKind.Hashtag) }
        return (links + mentions + tags).sortedBy { it.start }
    }

    private fun Char.isWord() = isLetterOrDigit() || this == '_'

    /**
     * The mention or hashtag being typed: the cursor (no selection) sits right after at least one
     * character following an @ or #, at the end of that word.
     */
    fun activeToken(value: TextFieldValue): Token? {
        val sel = value.selection
        if (!sel.collapsed) return null
        val text = value.text
        val c = sel.start
        if (c < 2 || c > text.length) return null
        if (c < text.length && text[c].isWord()) return null
        var s = c
        while (s > 0 && text[s - 1].isWord()) s--
        if (s == c || s == 0) return null
        val sigil = text[s - 1]
        if (sigil != '@' && sigil != '#') return null
        if (s - 1 > 0) {
            val before = text[s - 2]
            if (before.isWord() || before == '@' || before == '#' || before == '&') return null
        }
        val query = text.substring(s, c)
        if (sigil == '@' && (query.length > 15 || !query.all { it.isLetterOrDigit() && it.code < 128 || it == '_' })) return null
        return Token(sigil, query, s - 1, c)
    }

    /** Replaces [token] with [insert] (a whole `@handle` or `#tag`) and a space, cursor after it. */
    fun complete(value: TextFieldValue, token: Token, insert: String): TextFieldValue {
        val text = value.text
        val after = text.substring(token.end)
        val spacer = if (after.startsWith(" ")) "" else " "
        val new = text.substring(0, token.start) + insert + spacer + after
        val cursor = token.start + insert.length + 1
        return TextFieldValue(new, TextRange(cursor.coerceAtMost(new.length)))
    }
}
