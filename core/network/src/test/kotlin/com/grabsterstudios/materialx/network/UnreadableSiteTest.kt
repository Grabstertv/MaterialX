package com.grabsterstudios.materialx.network

import java.io.File
import java.io.IOException
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Accounts on X's new web client get a page with no main.js: the app must fall back to a known setup. */
class UnreadableSiteTest {
    private val pageKey = Base64.getEncoder().encodeToString(ByteArray(48) { (it * 7 + 3).toByte() })
    private val oldKey = Base64.getEncoder().encodeToString(ByteArray(48) { 1 })
    private val row = "C 12,190 122,119 200,30 h 90 s 12,40 50,60"
    private val frame = "M 10,30 " + List(16) { row }.joinToString(" ")
    private val newSite = "<html><head><meta name=\"twitter-site-verification\" content=\"$pageKey\"><style id=\"loading-x-anim-css\">.r-0{}</style></head><body><div id=\"loading-x-anim-svgs\">" +
        (0..3).joinToString("") { "<svg id=\"loading-x-anim-$it\"><g><path d=\"M0\"/><path d=\"$frame\"/></g></svg>" } +
        "</div><script src=\"https://abs.twimg.com/x-web/x-web/entry-client-abc.js\"></script></body></html>"

    private class Store(var saved: WebConfig?, val shipped: WebConfig?) : WebConfigStore {
        override suspend fun load() = saved
        override suspend fun save(config: WebConfig) { saved = config }
        override suspend fun bundled() = shipped
    }

    private object Session : SessionStore {
        override suspend fun load() = XSession("auth_token=a; ct0=b")
        override suspend fun save(session: XSession?) = Unit
    }

    private fun config(at: Long, queryId: String = "q$at") = WebConfig(
        mainScriptUrl = "main", bearer = "b", operations = mapOf("Viewer" to OperationInfo(queryId, "query")),
        featureValues = emptyMap(), verificationKey = oldKey, animationKey = "old", chunks = mapOf("1" to "u"),
        fetchedAtMs = at,
    )

    private fun client(store: Store, answer: (Request) -> Pair<Int, String>): XApiClient {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val (code, body) = answer(chain.request())
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("")
                .body(body.toResponseBody()).build()
        }.build()
        return XApiClient(http, WebConfigDiscovery(http), store, Session)
    }

    @Test fun `a fresh install uses the shipped setup, signed with the page's key`() = runBlocking {
        val store = Store(null, config(5))
        val cfg = client(store) { 200 to newSite }.ensureConfig()
        assertEquals("q5", cfg.operations.getValue("Viewer").queryId)
        assertEquals(pageKey, cfg.verificationKey)
        assertNotEquals("old", cfg.animationKey)
        assertEquals(cfg, store.saved)
    }

    @Test fun `a refresh keeps the newer of the saved and shipped setups`() = runBlocking {
        val page: (Request) -> Pair<Int, String> = { 200 to newSite }
        assertEquals("q9", client(Store(config(9), config(5)), page).ensureConfig(force = true).operations.getValue("Viewer").queryId)
        assertEquals("q5", client(Store(config(2), config(5)), page).ensureConfig(force = true).operations.getValue("Viewer").queryId)
    }

    @Test fun `the byte positions come from the new site's signing script`() = runBlocking {
        fun key(indices: List<Int>) = TransactionIdGenerator.create(pageKey, List(4) { frame }, indices).animationKey
        val found = client(Store(null, config(5))) { r ->
            200 to when (r.url.encodedPath) {
                "/home" -> newSite
                "/x-web/x-web/entry-client-abc.js" -> "import{a}from\"./assets/startup-dynamic-c1.js\""
                "/x-web/x-web/assets/startup-dynamic-c1.js" -> "import(`./c2.js`).then(e=>e.default());import(`./c3.js`).then(e=>e.default())"
                "/x-web/x-web/assets/c3.js" -> "F(e[3],16),F(e[9],16),F(e[11],16)"
                else -> ""
            }
        }.ensureConfig()
        assertEquals(key(listOf(3, 9, 11)), found.animationKey)
        val notFound = client(Store(null, config(5))) { r -> if (r.url.encodedPath == "/home") 200 to newSite else 404 to "" }.ensureConfig()
        assertEquals(key(WebConfigDiscovery.NEW_SITE_INDICES), notFound.animationKey)
    }

    @Test fun `a call refused with old ids is retried with the shipped ones`() = runBlocking {
        val api = client(Store(config(2), config(5))) { r ->
            when {
                r.url.encodedPath == "/home" -> 200 to newSite
                "/q5/" in r.url.encodedPath -> 200 to "{\"data\":{\"ok\":1}}"
                else -> 404 to ""
            }
        }
        assertTrue("ok" in api.query("Viewer", JsonObject(emptyMap())))
    }

    @Test fun `no connection is still reported as such`() {
        val store = Store(null, config(5))
        assertThrows(IOException::class.java) { runBlocking { client(store) { throw IOException("offline") }.ensureConfig() } }
        assertEquals(null, store.saved)
    }

    /**
     * Remakes the shipped copy from X's public files, for an account still on the old web client:
     * `MX_WEBCONFIG=<its files/webconfig.json> MX_FALLBACK_OUT=<asset> ./gradlew :core:network:test --tests '*UnreadableSite*'`.
     * The signing key comes from a signed-out page, never from the account's own.
     */
    @Test fun `remake the shipped setup`() {
        assumeTrue(System.getenv("MX_FALLBACK_OUT") != null)
        val json = Json { ignoreUnknownKeys = true }
        val src = json.decodeFromString<WebConfig>(File(System.getenv("MX_WEBCONFIG")).readText())
        val http = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build()
        fun get(url: String) = http.newCall(Request.Builder().url(url).header("User-Agent", WebConfigDiscovery.USER_AGENT).build())
            .execute().use { check(it.isSuccessful) { "$url ${it.code}" }; it.body.string() }
        val pool = Executors.newFixedThreadPool(12)
        val found = src.chunks.values.distinct().map { url ->
            pool.submit<Pair<String, Map<String, OperationInfo>>> {
                url to (runCatching { get(url) }.recoverCatching { get(url) }.map(WebConfigDiscovery::parseOperations)
                    .onFailure { println("skipped $url: ${it.message}") }.getOrNull() ?: return@submit null)
            }
        }.mapNotNull { it.get() }
        pool.shutdown()
        val indices = WebConfigDiscovery.NEW_SITE_INDICES
        val doc = Jsoup.parse(get("https://x.com/home"))
        val key = doc.selectFirst("meta[name=twitter-site-verification]")!!.attr("content")
        val frames = WebConfigDiscovery.parseFrames(doc)
        val out = src.copy(
            operations = found.flatMap { it.second.entries }.associate { it.key to it.value } + WebConfigDiscovery.parseOperations(get(src.mainScriptUrl)),
            verificationKey = key,
            animationKey = TransactionIdGenerator.create(key, frames, indices).animationKey,
            scannedChunks = found.associate { it.first to it.second.keys.toList() },
        )
        File(System.getenv("MX_FALLBACK_OUT")).writeText(Json.encodeToString(WebConfig.serializer(), out))
        println("chunks ${found.size}/${src.chunks.size}, operations ${out.operations.size}")
    }
}
