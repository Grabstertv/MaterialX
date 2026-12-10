package com.grabsterstudios.materialx.network

/**
 * Post links that unfurl with the media and text in Discord, Telegram and other chat apps:
 * the same path as x.com on a fix-up host.
 */
object EmbedLinks {
    /** Popular hosts (host to name), the first is the default. */
    val providers: List<Pair<String, String>> = listOf(
        "fixupx.com" to "FxTwitter (fixupx.com)",
        "fxtwitter.com" to "FxTwitter (fxtwitter.com)",
        "fixvx.com" to "vxTwitter (fixvx.com)",
        "vxtwitter.com" to "vxTwitter (vxtwitter.com)",
    )

    const val DEFAULT_HOST = "fixupx.com"

    private val hostPattern = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$")

    /** A bare host from what the user typed ("https://Example.com/x" → "example.com"), or null if it isn't one. */
    fun normalizeHost(input: String): String? {
        val host = input.trim().lowercase()
            .removePrefix("https://").removePrefix("http://")
            .substringBefore('/').substringBefore('?').substringBefore('#')
            .removeSuffix(".")
        return host.takeIf { it.length in 4..253 && hostPattern.matches(it) }
    }

    /** The post's link on [host]. */
    fun link(handle: String, id: String, host: String): String =
        "https://${normalizeHost(host) ?: DEFAULT_HOST}/$handle/status/$id"
}
