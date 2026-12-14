package com.grabsterstudios.materialx.model


import java.net.URLDecoder
/** Where an x.com / twitter.com link (opened from another app) should go in MaterialX. */
sealed interface XLink {
    data class Post(val id: String) : XLink
    data class Profile(val handle: String) : XLink
    data class Search(val query: String) : XLink
    data class Community(val id: String) : XLink
    data class XListLink(val id: String) : XLink
    data class SpaceLink(val id: String) : XLink
    data object Notifications : XLink
    data object Home : XLink
    /** Anything else: x.com in the in-app web view. */
    data class Web(val url: String) : XLink
}

object XLinks {
    /** Hosts MaterialX opens: X itself, old Twitter, and the embed fixers that mirror X's paths. */
    val HOSTS = setOf(
        "x.com", "www.x.com", "mobile.x.com",
        "twitter.com", "www.twitter.com", "mobile.twitter.com",
        "fixupx.com", "fxtwitter.com", "vxtwitter.com", "fixvx.com",
    )

    private val STATUS = Regex("""/status(?:es)?/(\d{1,25})""")
    private val HANDLE = Regex("""^[A-Za-z0-9_]{1,15}$""")
    private val COMMUNITY = Regex("""^i/communities/(\d+)""")
    private val LIST = Regex("""^i/lists/(\d+)/?$""")
    private val SPACE = Regex("""^i/spaces/(\w{6,})(?:/peek)?/?$""")

    /** First path segments that are X routes, not handles. */
    private val RESERVED = setOf(
        "home", "explore", "notifications", "messages", "search", "settings", "i", "compose", "hashtag",
        "login", "logout", "signup", "tos", "privacy", "jobs", "premium", "lists", "communities", "bookmarks",
        "share", "intent", "account", "download",
    )

    /** Null when [url] isn't one of [HOSTS]. */
    fun parse(url: String): XLink? {
        val m = Regex("""^(?:https?://)?([^/?#]+)([^?#]*)(?:\?([^#]*))?""", RegexOption.IGNORE_CASE).find(url.trim()) ?: return null
        val host = m.groupValues[1].lowercase().substringBefore(':')
        if (host !in HOSTS) return null
        val path = m.groupValues[2].trim('/')
        val query = m.groupValues[3]
        STATUS.find("/$path")?.let { return XLink.Post(it.groupValues[1]) }
        COMMUNITY.find(path)?.let { return XLink.Community(it.groupValues[1]) }
        LIST.find(path)?.let { return XLink.XListLink(it.groupValues[1]) }
        SPACE.find(path)?.takeIf { it.groupValues[1] != "start" }?.let { return XLink.SpaceLink(it.groupValues[1]) }
        val segments = path.split('/').filter { it.isNotEmpty() }
        val first = segments.firstOrNull()?.lowercase()
        return when {
            first == null || first == "home" -> XLink.Home
            first == "notifications" -> XLink.Notifications
            first == "search" -> param(query, "q")?.takeIf { it.isNotBlank() }?.let { XLink.Search(it) } ?: XLink.Web(xUrl(path, query))
            first == "hashtag" && segments.size > 1 -> XLink.Search("#" + segments[1])
            first !in RESERVED && segments.size == 1 && HANDLE.matches(segments[0]) -> XLink.Profile(segments[0])
            else -> XLink.Web(xUrl(path, query))
        }
    }

    private fun xUrl(path: String, query: String) = "https://x.com/$path" + if (query.isNotEmpty()) "?$query" else ""

    private fun param(query: String, name: String): String? = query.split('&')
        .firstOrNull { it.substringBefore('=') == name }
        ?.substringAfter('=', "")
        ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
}
