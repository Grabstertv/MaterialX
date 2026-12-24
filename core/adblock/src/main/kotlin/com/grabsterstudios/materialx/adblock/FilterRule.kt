package com.grabsterstudios.materialx.adblock

import com.google.re2j.Pattern
import com.google.re2j.PatternSyntaxException
import kotlinx.serialization.Serializable

/** What a [FilterRule] looks at. */
@Serializable
enum class RuleKind { Word, Pattern, Account, Website }

/** Hide: the post is gone. Collapse: a slim row says why, with a way to show it. */
@Serializable
enum class RuleAction { Hide, Collapse }

/** One of the user's own filters (D76). */
@Serializable
data class FilterRule(
    val id: String,
    val kind: RuleKind,
    val value: String,
    val action: RuleAction = RuleAction.Hide,
    /** Epoch ms when it stops working; null = never. */
    val expiresAt: Long? = null,
    val enabled: Boolean = true,
) {
    fun active(now: Long): Boolean = enabled && (expiresAt == null || expiresAt > now)

    /** Two rules with the same key do the same job. */
    val sameAs: String get() = "$kind:" + if (kind == RuleKind.Pattern) value else value.lowercase()

    companion object {
        const val MAX_LENGTH = 300

        /** [value] the way it's stored: no "@", no "https://www."; null when nothing usable is left. */
        fun clean(kind: RuleKind, value: String): String? {
            val v = value.trim()
            return when (kind) {
                RuleKind.Word -> v
                RuleKind.Pattern -> v
                RuleKind.Account -> v.substringAfterLast('/').removePrefix("@").takeIf { HANDLE.matches(it) }
                RuleKind.Website -> TimelineFilter.cleanDomain(v).takeIf { DOMAIN.matches(it) }
            }?.takeIf { it.isNotEmpty() && it.length <= MAX_LENGTH }
        }

        /** Why [pattern] can't be used, or null when it's fine. */
        fun patternError(pattern: String): String? = try {
            val p = compile(pattern)
            if (p.matcher("").find()) "This matches every post" else null
        } catch (e: PatternSyntaxException) {
            when {
                Regex("""\(\?<?[=!]""").containsMatchIn(pattern) -> "Look-ahead and look-behind aren't supported"
                Regex("""\\[1-9]""").containsMatchIn(pattern) -> "Back-references aren't supported"
                else -> "Not a valid pattern: ${e.description}"
            }
        }

        /** RE2 patterns run in time linear to the text, so no pattern can freeze the app. */
        internal fun compile(pattern: String): Pattern = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE)

        fun matches(pattern: String, text: String): Boolean = runCatching { compile(pattern).matcher(text).find() }.getOrDefault(false)

        private val HANDLE = Regex("[A-Za-z0-9_]{1,15}")
        private val DOMAIN = Regex("""[\p{L}\p{N}-]+(\.[\p{L}\p{N}-]+)+""")
    }
}

/** A blocklist for web pages (D77). Built-in ones have a fixed [id]. */
@Serializable
data class WebList(val id: String, val name: String, val url: String, val enabled: Boolean = false) {
    val builtIn: Boolean get() = BUILT_IN.any { it.id == id }

    companion object {
        val BUILT_IN = listOf(
            WebList("easylist", "EasyList", "https://easylist.to/easylist/easylist.txt"),
            WebList("easyprivacy", "EasyPrivacy", "https://easylist.to/easylist/easyprivacy.txt"),
        )
    }
}
