package com.grabsterstudios.materialx.network

import okhttp3.Request
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * x.com answered with a page this app can't read. X is moving accounts to a new web client (`x-web`)
 * with no main.js, chunk map or `ondemand.s`. Its page still carries the signing key and frames.
 */
class UnreadableSiteException(
    message: String,
    val verificationKey: String? = null,
    val frames: List<String> = emptyList(),
    /** The new client's key byte positions; they differ from the old client's. */
    val indices: List<Int> = emptyList(),
) : Exception(message)

/**
 * Scrapes x.com's HTML and JS bundles for: bearer token, GraphQL operations (queryId + required
 * features), featureSwitch values, and the transaction-id inputs. See docs/research/x-api-endpoints.md §4.
 */
class WebConfigDiscovery(private val http: OkHttpClient) {

    suspend fun discover(session: XSession?, previous: WebConfig? = null): WebConfig = withContext(Dispatchers.IO) {
        val html = get("$WEB_BASE/home", session, accept = "text/html")
        val doc = Jsoup.parse(html)

        val verificationKey = doc.selectFirst("meta[name=twitter-site-verification]")?.attr("content")
            ?: throw UnreadableSiteException("verification key not found")
        val frames = parseFrames(doc)
        if (frames.isEmpty()) throw UnreadableSiteException("animation frames not found")

        val mainUrl = doc.select("script[src]").map { it.attr("src") }.firstOrNull { "/main." in it }
            ?: throw UnreadableSiteException("main bundle not found", verificationKey, frames, newSiteIndices(doc))
        val chunks = parseChunkMap(html)

        val mainJs = get(mainUrl, null)
        val bearer = BEARER_REGEX.find(mainJs)?.groupValues?.get(1) ?: throw UnreadableSiteException("bearer not found")
        val ops = parseOperations(mainJs)

        val ondemandUrl = chunks["ondemand.s"] ?: throw UnreadableSiteException("ondemand.s chunk not found")
        val indices = parseIndices(get(ondemandUrl, null))
        if (indices.size < 2) throw UnreadableSiteException("key indices not found")
        val generator = TransactionIdGenerator.create(verificationKey, frames, indices)

        // Keep previously discovered lazy ops whose chunk is unchanged (same content hash).
        val kept = previous?.scannedChunks.orEmpty().filterKeys { it in chunks.values }
        val keptOps = previous?.operations.orEmpty().filterKeys { op -> kept.values.any { op in it } }

        WebConfig(
            mainScriptUrl = mainUrl,
            bearer = bearer,
            operations = keptOps + ops,
            featureValues = parseFeatureSwitches(html),
            verificationKey = verificationKey,
            animationKey = generator.animationKey,
            chunks = chunks,
            scannedChunks = kept,
            fetchedAtMs = System.currentTimeMillis(),
        )
    }

    /**
     * The key byte positions of the new web client: page → entry script → `startup-dynamic` → the signing
     * script, one of the few it loads as `import(…).then(e=>e.default())`. Falls back to the last known ones.
     */
    private fun newSiteIndices(doc: Document): List<Int> = runCatching {
        val entry = NEW_ENTRY_REGEX.find(doc.outerHtml())!!.value
        val startup = NEW_STARTUP_REGEX.find(get(entry, null))!!.value
        val assets = entry.substringBeforeLast('/') + "/assets/"
        NEW_SIGNER_REGEX.findAll(get(assets + startup, null)).map { it.groupValues[1] }.distinct().take(8)
            .map { parseIndices(get(assets + it, null)) }.first { it.size >= 2 }
    }.getOrDefault(NEW_SITE_INDICES)

    /** [config] signed with the key of the page that couldn't be read, or as it is if that isn't possible. */
    fun withPageKey(config: WebConfig, page: UnreadableSiteException): WebConfig {
        val key = page.verificationKey ?: return config
        if (page.frames.isEmpty() || page.indices.size < 2) return config
        return runCatching {
            config.copy(verificationKey = key, animationKey = TransactionIdGenerator.create(key, page.frames, page.indices).animationKey)
        }.getOrDefault(config)
    }

    /**
     * Finds [operation] in the lazy chunks, scanning the most likely ones first.
     * Returns the updated config (with every op found in the scanned chunks), or null if not found.
     */
    suspend fun findOperation(config: WebConfig, operation: String): WebConfig? = withContext(Dispatchers.IO) {
        val keywords = keywordsFor(operation)
        val named = config.chunks.entries
            .filter { (name, url) -> url !in config.scannedChunks && isCandidate(name) && !name.all(Char::isDigit) }
            .sortedByDescending { (name, _) -> score(name, keywords) }
        // Unnamed chunks carry no hint, but the bundles that match the keywords lazy-load them
        // (`n.e(30518)`), so follow those references first and leave the rest for last.
        val referenced = coroutineScope {
            config.chunks.entries.filter { (name, _) -> !name.all(Char::isDigit) && score(name, keywords) >= 10 }
                .sortedByDescending { (name, _) -> score(name, keywords) }.take(6)
                .map { (_, url) -> async { runCatching { CHUNK_REF_REGEX.findAll(get(url, null)).map { it.groupValues[1] }.toList() }.getOrDefault(emptyList()) } }
                .awaitAll().flatten()
        }.groupingBy { it }.eachCount()
        val unnamed = config.chunks.entries
            .filter { (name, url) -> url !in config.scannedChunks && name.all(Char::isDigit) }
            .sortedByDescending { (name, _) -> referenced[name] ?: 0 }
        // Keyword bundles, then the chunks they load, then everything else.
        val (namedHits, namedRest) = named.partition { (name, _) -> score(name, keywords) >= 10 }
        val (unnamedHits, unnamedRest) = unnamed.partition { (name, _) -> name in referenced }
        val candidates = namedHits + unnamedHits + namedRest + unnamedRest

        var cfg = config
        for (batch in candidates.chunked(8)) {
            val results = coroutineScope {
                batch.map { (_, url) ->
                    async { url to runCatching { parseOperations(get(url, null)) }.getOrDefault(emptyMap()) }
                }.awaitAll()
            }
            cfg = cfg.copy(
                operations = cfg.operations + results.flatMap { it.second.entries }.associate { it.key to it.value },
                scannedChunks = cfg.scannedChunks + results.associate { it.first to it.second.keys.toList() },
            )
            if (operation in cfg.operations) return@withContext cfg
        }
        null
    }

    private fun get(url: String, session: XSession?, accept: String = "*/*"): String {
        val req = Request.Builder().url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", accept)
            .header("Accept-Language", "en-US,en;q=0.9")
            .apply { if (session != null) header("Cookie", session.cookies) }
            .build()
        http.newCall(req).execute().use { res ->
            check(res.isSuccessful) { "GET $url → ${res.code}" }
            return res.body.string()
        }
    }

    companion object {
        const val WEB_BASE = "https://x.com"
        const val CHUNK_BASE = "https://abs.twimg.com/responsive-web/client-web/"
        /**
         * Must look like the current mobile Chrome. :app replaces this at startup with the device
         * WebView's own UA minus the WebView markers, so the version always matches the engine.
         */
        @Volatile
        var USER_AGENT =
            "Mozilla/5.0 (Linux; Android 16; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/158.0.0.0 Mobile Safari/537.36"

        private val BEARER_REGEX = Regex("\"(AAAAAAAAAAAAAAAAAAAAA[A-Za-z0-9%]+)\"")
        private val OP_REGEX = Regex(
            "queryId:\"([^\"]+)\",operationName:\"([^\"]+)\",operationType:\"([^\"]+)\"" +
                "(?:,metadata:\\{featureSwitches:\\[([^\\]]*)],fieldToggles:\\[([^\\]]*)])?",
        )
        private val INDICES_REGEX = Regex("\\(\\w\\[(\\d{1,2})],\\s*16\\)")
        private val NEW_ENTRY_REGEX = Regex("https://abs\\.twimg\\.com/x-web/x-web/entry-client[\\w.-]*\\.js")
        private val NEW_STARTUP_REGEX = Regex("startup-dynamic-\\w+\\.js")
        private val NEW_SIGNER_REGEX = Regex("import\\(`\\./([\\w-]+\\.js)`\\)\\.then\\(\\w+=>\\w+\\.default\\(\\)\\)")
        /** Seen 2026-12-24. */
        internal val NEW_SITE_INDICES = listOf(18, 5, 39, 40)
        private val CHUNK_REF_REGEX = Regex("""\.e\((\d+)\)""")
        private val CHUNK_PAIR_REGEX = Regex("(\\d+):\"([^\"]+)\"")
        private val HASH_REGEX = Regex("^[0-9a-f]{16}$")
        private val NAME_REGEX = Regex("^[\\w.~\\-/]+$")
        private val SKIP_CHUNKS = Regex("countries|emoji|i18n|icons|Lottie")

        internal fun parseIndices(js: String): List<Int> = INDICES_REGEX.findAll(js).map { it.groupValues[1].toInt() }.toList()

        /** The `d` of the second path in each loading animation (skipping the wrapper and style on the new site). */
        internal fun parseFrames(doc: Document): List<String> = doc.select("[id^=loading-x-anim]").mapNotNull { svg ->
            svg.children().firstOrNull()?.children()?.getOrNull(1)?.attr("d")
        }

        fun parseOperations(js: String): Map<String, OperationInfo> =
            OP_REGEX.findAll(js).associate { m ->
                fun list(g: String) = g.split(',').map { it.trim().trim('"') }.filter { it.isNotEmpty() }
                m.groupValues[2] to OperationInfo(
                    queryId = m.groupValues[1],
                    type = m.groupValues[3],
                    features = list(m.groupValues[4]),
                    fieldToggles = list(m.groupValues[5]),
                )
            }

        /** The inline webpack runtime maps chunk id → name and chunk id → content hash. */
        fun parseChunkMap(html: String): Map<String, String> {
            val names = HashMap<String, String>()
            val hashes = HashMap<String, String>()
            for (m in CHUNK_PAIR_REGEX.findAll(html)) {
                val (id, v) = m.destructured
                when {
                    HASH_REGEX.matches(v) -> hashes[id] = v
                    NAME_REGEX.matches(v) -> names[id] = v
                }
            }
            // Unnamed chunks are served as "<id>.<hash>a.js"; some lazy ops (e.g. Communities) only live there.
            return hashes.map { (id, hash) -> val name = names[id] ?: id; name to "$CHUNK_BASE$name.${hash}a.js" }.toMap()
        }

        fun parseFeatureSwitches(html: String): Map<String, Boolean> {
            val start = html.indexOf("window.__INITIAL_STATE__=")
            if (start < 0) return emptyMap()
            val jsonStart = html.indexOf('{', start)
            val end = html.indexOf(";window.__META_DATA__", jsonStart).takeIf { it > 0 }
                ?: html.indexOf("</script>", jsonStart)
            return runCatching {
                val root = Json.parseToJsonElement(html.substring(jsonStart, end)).jsonObject
                val fs = root["featureSwitch"]?.jsonObject ?: return emptyMap()
                val out = HashMap<String, Boolean>()
                fun collect(cfg: JsonObject?) {
                    cfg?.forEach { (k, v) ->
                        (v as? JsonObject)?.get("value")?.jsonPrimitive?.booleanOrNull?.let { out[k] = it }
                    }
                }
                collect(fs["defaultConfig"]?.jsonObject)
                collect(fs["user"]?.jsonObject?.get("config")?.jsonObject)
                out
            }.getOrDefault(emptyMap())
        }

        private fun isCandidate(name: String) =
            (name.startsWith("bundle.") || name.startsWith("shared~") || name.startsWith("loader.") ||
                name.startsWith("ondemand.") || name.all(Char::isDigit)) && !SKIP_CHUNKS.containsMatchIn(name)

        /** Words that name a kind of operation, not a feature, so they match half the bundles. */
        private val GENERIC_WORDS = setOf("timeline", "page", "main", "query", "mutation", "slice", "module", "results", "rest")

        /**
         * "HomeLatestTimeline" → [home, latest]; "CommunityTweetsTimeline" → [communi, tweets]. Words are
         * cut to 7 letters so singular and plural forms match ("Community" ↔ "bundle.Communities").
         */
        internal fun keywordsFor(op: String) =
            op.split(Regex("(?<=[a-z])(?=[A-Z])")).map { it.lowercase() }
                .filter { it.length > 3 && it !in GENERIC_WORDS }.map { it.take(7) }

        private fun score(name: String, keywords: List<String>): Int {
            val n = name.lowercase()
            // Unnamed (numeric) chunks carry no hint, so they're scanned after every named one.
            if (name.all(Char::isDigit)) return -1
            return keywords.count { it in n } * 10 + (if (name.startsWith("shared~")) 3 else 0) +
                (if (name.startsWith("bundle.")) 1 else 0)
        }
    }
}
