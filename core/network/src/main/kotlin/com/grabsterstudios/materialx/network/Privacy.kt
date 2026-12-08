package com.grabsterstudios.materialx.network

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Removes tracking parameters from links before they're copied, shared or opened: X's share
 * tokens (`s`, `t` on x.com links), campaign tags (`utm_*`) and the common click ids.
 */
object LinkCleaner {
    private val exact = setOf(
        "fbclid", "gclid", "gclsrc", "dclid", "msclkid", "twclid", "yclid", "igshid", "igsh", "mc_cid", "mc_eid",
        "ref_src", "ref_url", "_hsenc", "_hsmi", "mkt_tok", "oly_anon_id", "oly_enc_id", "vero_id", "wickedid",
        "si", "feature", "trk", "trkCampaign", "sc_campaign", "sc_channel", "sc_content", "sc_medium", "sc_outcome",
    )
    private val prefixes = listOf("utm_", "pk_", "mtm_", "hsa_", "__hs")
    /** Only meaningful as trackers on X's own links (elsewhere `s`/`t` can be real parameters). */
    private val xOnly = setOf("s", "t", "cn", "refsrc")

    fun clean(url: String): String {
        val parsed = url.toHttpUrlOrNull() ?: return url
        val host = parsed.host.lowercase()
        val isX = host == "x.com" || host.endsWith(".x.com") || host == "twitter.com" || host.endsWith(".twitter.com")
        val names = parsed.queryParameterNames
        val drop = names.filter { n ->
            n in exact || prefixes.any { n.startsWith(it, ignoreCase = true) } || (isX && n in xOnly)
        }
        if (drop.isEmpty()) return url
        val b = parsed.newBuilder()
        drop.forEach { b.removeAllQueryParameters(it) }
        return b.build().toString().removeSuffix("?")
    }
}

/**
 * Requests the X web client makes purely for telemetry and ads. In WebViews they're answered with
 * an empty response instead of reaching the network. The native client never sends any of these.
 */
object TrackerBlocklist {
    private val hosts = listOf(
        "analytics.twitter.com", "ads-twitter.com", "static.ads-twitter.com", "ads-api.twitter.com", "ads-api.x.com",
        "google-analytics.com", "googletagmanager.com", "doubleclick.net", "googlesyndication.com", "scorecardresearch.com",
    )
    private val paths = listOf(
        "/1.1/jot/", "/i/jot", "client_event", "/i/csp_report", "/1.1/promoted_content/log", "/i/adsct", "/i/api/1.1/keyregistry/log",
        "/i/api/graphql/ClientEvent", "/scribe",
    )

    fun isTracker(url: String): Boolean {
        val u = url.toHttpUrlOrNull() ?: return false
        val host = u.host.lowercase()
        if (hosts.any { host == it || host.endsWith(".$it") }) return true
        val path = u.encodedPath
        if (host == "t.co" && path.startsWith("/i/adsct")) return true
        val xHost = host == "x.com" || host.endsWith(".x.com") || host == "twitter.com" || host.endsWith(".twitter.com")
        return xHost && paths.any { path.contains(it) }
    }
}
