package com.grabsterstudios.materialx.adblock

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.util.UUID

/** The filters as a file: ad switches, rules and list links. Nothing about accounts or counts. */
@Serializable
data class FilterBackup(
    val app: String = APP,
    val version: Int = VERSION,
    val settings: FilterSettings? = null,
) {
    /** What a file holds. [settings] is null for a plain list of words (it has no switches). */
    data class Import(val settings: FilterSettings?, val rules: List<FilterRule>, val webLists: List<WebList>, val skipped: Int)

    companion object {
        private const val APP = "MaterialX filters"
        private const val VERSION = 1
        const val MAX_BYTES = 2_000_000
        private const val MAX_RULES = 5_000
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true; coerceInputValues = true }

        fun write(settings: FilterSettings): String = json.encodeToString(FilterBackup(settings = settings.migrated()))

        /** Throws [IllegalArgumentException] with words for the user when [text] can't be used. */
        fun read(text: String): Import {
            val t = text.removePrefix("\uFEFF").trim()
            require(t.isNotEmpty()) { "The file is empty" }
            if (!t.startsWith("{")) return words(t)
            val file = runCatching {
                require("settings" in json.parseToJsonElement(t).jsonObject)
                json.decodeFromString<FilterBackup>(t)
            }.getOrNull()
            require(file != null && file.app == APP && file.settings != null) { "This isn't a MaterialX filters file" }
            require(file.version <= VERSION) { "This file is from a newer version of MaterialX" }
            val s = file.settings.migrated()
            val rules = s.rules.mapNotNull(::usable).distinctBy { it.sameAs }.take(MAX_RULES)
            val lists = s.webLists.filter { l -> l.url.startsWith("https://") }.map { l -> WebList.BUILT_IN.firstOrNull { it.id == l.id }?.copy(enabled = l.enabled) ?: l }.distinctBy { it.url }
            return Import(s, rules, lists, s.rules.size - rules.size + s.webLists.size - lists.size)
        }

        private fun words(text: String): Import {
            require('\u0000' !in text && !text.startsWith("<") && !text.startsWith("[")) { "This isn't a filters file or a list of words" }
            val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val rules = lines.mapNotNull { w -> usable(FilterRule(UUID.randomUUID().toString(), RuleKind.Word, w)) }.distinctBy { it.sameAs }.take(MAX_RULES)
            require(rules.isNotEmpty()) { "There are no words in this file" }
            return Import(null, rules, emptyList(), lines.size - rules.size)
        }

        private fun usable(r: FilterRule): FilterRule? {
            val v = FilterRule.clean(r.kind, r.value) ?: return null
            if (r.kind == RuleKind.Pattern && FilterRule.patternError(v) != null) return null
            return r.copy(value = v)
        }

        /** Adds what's new; rules and switches already here stay as they are. */
        fun merge(current: FilterSettings, add: Import): FilterSettings {
            val cur = current.migrated()
            val ids = cur.rules.mapTo(HashSet()) { it.id }
            val fresh = add.rules.filter { a -> cur.rules.none { it.sameAs == a.sameAs } }
                .map { if (ids.add(it.id)) it else it.copy(id = UUID.randomUUID().toString()) }
            val lists = add.webLists.filter { a -> cur.webLists.none { it.url == a.url || it.id == a.id } }
            return cur.copy(rules = cur.rules + fresh, webLists = cur.webLists + lists)
        }

        /** The file's filters instead of the current ones (a list of words only replaces the rules). */
        fun replace(current: FilterSettings, with: Import): FilterSettings {
            val s = with.settings ?: return current.migrated().copy(rules = with.rules)
            val lists = with.webLists + WebList.BUILT_IN.filter { b -> with.webLists.none { it.id == b.id } }
            return s.copy(rules = with.rules, webLists = lists)
        }
    }
}
