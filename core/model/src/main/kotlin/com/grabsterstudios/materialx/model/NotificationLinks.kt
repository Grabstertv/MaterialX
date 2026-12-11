package com.grabsterstudios.materialx.model

/** Turns the links notifications lead to into one stable form, so the same place always compares equal. */
object NotificationLinks {
    private val STATUS = Regex("""/status(?:es)?/(\d+)""")
    private val TRACKING = setOf("s", "t", "ref_src", "ref_url", "src", "cn", "refsrc", "lang")

    /**
     * `https://twitter.com/NASA/status/1?s=20` and `x.com/i/status/1` → `status/1`; a profile →
     * `user/nasa`; anything else → host-less path plus its meaningful query, lower-cased host
     * dropped. Null for nothing usable.
     */
    fun normalize(link: String?): String? {
        val raw = link?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        STATUS.find(raw)?.let { return "status/${it.groupValues[1]}" }
        val noScheme = raw.substringAfter("://")
        val hasHost = raw.contains("://") || noScheme.substringBefore('/').contains('.')
        val pathAndQuery = if (hasHost) noScheme.substringAfter('/', "") else noScheme.trimStart('/')
        val path = pathAndQuery.substringBefore('?').substringBefore('#').trim('/')
        val query = pathAndQuery.substringAfter('?', "").substringBefore('#')
            .split('&').filter { it.isNotEmpty() }
            .filter { p -> val k = p.substringBefore('=').lowercase(); k !in TRACKING && !k.startsWith("utm_") }
            .sorted()
        if (path.isEmpty() && query.isEmpty()) return null
        if (query.isEmpty() && path.matches(Regex("""[A-Za-z0-9_]{1,15}"""))) return "user/${path.lowercase()}"
        return if (query.isEmpty()) path else "$path?${query.joinToString("&")}"
    }
}
