package com.grabsterstudios.materialx.ui.report

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * Makes report data anonymous (D38). By default every value becomes a placeholder that keeps
 * its shape (`<text 42>`, `<id>`, `<url x.com/…>`), so a report shows how X's data and the screens
 * are built without what's in them. Structural values (`__typename`, entry and item types) stay:
 * they're what a fix needs. With [keepText] the real values stay, but the account's own handle and
 * id, and anything that looks like a session token, are always removed.
 */
class Redactor(
    private val keepText: Boolean,
    ownHandle: String?,
    private val ownId: String?,
) {
    private val handle = ownHandle?.removePrefix("@")?.takeIf { it.isNotBlank() }
    private val handleRegex = handle?.let { Regex("""(?i)(?<![A-Za-z0-9_])@?${Regex.escape(it)}(?![A-Za-z0-9_])""") }

    /** A free-text value: placeholder, or scrubbed real text. */
    fun text(s: String): String = if (keepText) scrub(s) else placeholder(s)

    /** Removes the account's own identity and token-like secrets from [s]. */
    fun scrub(s: String): String {
        var t = s
        TOKENS.forEach { t = t.replace(it, "<secret>") }
        if (handleRegex != null) t = t.replace(handleRegex, "@me")
        if (!ownId.isNullOrBlank()) t = t.replace(ownId, "<me>")
        return t
    }

    /** Why a call failed, in X's words: readable, but the ids X puts in them (accounts, posts) go. */
    fun error(s: String): String = scrub(s).let { if (keepText) it else it.replace(LONG_NUMBER, "<id>") }

    /** JSON with every value reduced to its shape (or scrubbed, with [keepText]). */
    fun json(e: JsonElement, key: String? = null, depth: Int = 0): JsonElement = when {
        depth > 48 -> JsonPrimitive("…")
        e is JsonObject -> JsonObject(e.mapValues { (k, v) -> json(v, k, depth + 1) })
        e is JsonArray -> JsonArray(
            e.take(MAX_ITEMS).map { json(it, key, depth + 1) } +
                (if (e.size > MAX_ITEMS) listOf(JsonPrimitive("… ${e.size - MAX_ITEMS} more")) else emptyList()),
        )
        e is JsonNull -> e
        e is JsonPrimitive && e.isString -> {
            val v = e.content
            if (key != null && key in STRUCTURAL && v.length <= 80) JsonPrimitive(v) else JsonPrimitive(text(v))
        }
        e is JsonPrimitive && e.booleanOrNull != null -> e
        e is JsonPrimitive -> if (keepText && (key == null || key !in ID_KEYS)) e else JsonPrimitive("<num>")
        else -> e
    }

    companion object {
        private const val MAX_ITEMS = 3
        private val LONG_NUMBER = Regex("\\d{6,}")

        /** Values that describe structure, not content. */
        val STRUCTURAL = setOf(
            "__typename", "entryType", "itemType", "type", "displayType", "cursorType", "card_name", "name_type",
            "tweetDisplayType", "userDisplayType", "moduleDisplayType", "clientEventInfo", "component", "element",
            "verified_type", "media_type", "result_type", "reason", "visibility", "status", "kind", "op", "role", "t",
        )
        private val ID_KEYS = setOf("id", "rest_id", "id_str", "user_id", "tweet_id", "conversation_id_str")

        private val TOKENS = listOf(
            Regex("""(?i)\b(auth_token|ct0|twid|kdt|guest_id|personalization_id)=[^;\s&"]+"""),
            Regex("""(?i)bearer\s+[A-Za-z0-9%._-]{16,}"""),
            Regex("""(?i)"(auth_token|ct0|csrf_token|x-csrf-token|authorization)"\s*:\s*"[^"]*""""),
        )
        private val ID = Regex("""^\d{5,}$""")
        private val URL = Regex("""^https?://([^/\s?#]+)(/[^\s?#]*)?""")

        /** `<id>`, `<url host/pattern>` or `<text n>` for [s]. */
        fun placeholder(s: String): String {
            if (s.isEmpty()) return ""
            if (ID.matches(s)) return "<id>"
            URL.find(s)?.let { m ->
                val path = m.groupValues[2].replace(Regex("""\d{3,}"""), "#").replace(Regex("""[A-Za-z0-9_-]{12,}"""), "*")
                return "<url ${m.groupValues[1]}${path.take(60)}>"
            }
            return "<text ${s.length}>"
        }

        /** A screen key with its values hidden: `ProfileKey(handle=<value>)`. */
        fun key(k: Any, keepText: Boolean, r: Redactor): String {
            val s = k.toString()
            return if (keepText) r.scrub(s) else s.replace(Regex("""=([^,()]+)"""), "=<value>")
        }
    }
}
