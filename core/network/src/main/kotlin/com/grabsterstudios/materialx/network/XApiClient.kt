package com.grabsterstudios.materialx.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.util.TimeZone
import java.io.InterruptedIOException
import java.net.SocketException
import java.net.URLDecoder
import java.util.Base64
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.JsonNull

open class XApiException(val code: Int, message: String, val body: String? = null) : Exception(message)

/** X answered, and refused: its GraphQL `errors` with no data. Never retried for a write. [xCode] is X's own error number. */
class XRefusedException(message: String, body: String?, val xCode: Int? = null) : XApiException(400, message, body)
class NotLoggedInException : Exception("Not logged in")
class RateLimitedException(val resetAtEpochSec: Long?) : Exception("Rate limited")

/**
 * Talks to x.com's private web API with the user's own session, exactly like the web client:
 * bearer + csrf + transaction id headers, GraphQL with discovered queryIds and feature flags.
 */
class XApiClient(
    private val http: OkHttpClient,
    private val discovery: WebConfigDiscovery,
    private val configStore: WebConfigStore,
    private val sessionStore: SessionStore,
    private val language: () -> String = { Locale.getDefault().language.ifEmpty { "en" } },
    /** Debug log sink (timings, retries); the app wires it to logcat. */
    private val logger: (String) -> Unit = {},
    /** Every finished request (problem reports keep the recent ones in memory). */
    private val onCall: (ApiCall) -> Unit = {},
) {
    /** One request to X: which endpoint, how it went, and what came back. */
    data class ApiCall(val method: String, val path: String, val code: Int, val ms: Long, val body: String?, val error: String?) {
        /** The GraphQL operation (or REST path) it was for. */
        val op: String get() = path.substringAfterLast('/').ifEmpty { path }
    }

    private val configMutex = Mutex()
    @Volatile private var config: WebConfig? = null
    @Volatile private var generator: TransactionIdGenerator? = null
    @Volatile private var session: XSession? = null

    val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun session(): XSession? = session ?: sessionStore.load().also { session = it }

    suspend fun setSession(newSession: XSession?) {
        session = newSession
        sessionStore.save(newSession)
    }

    /** Another client of the same account got new cookies from X: use them here too. Other accounts' are ignored. */
    fun followSession(newer: XSession) { if (session?.userId == newer.userId) session = newer }

    /** Loads cached config, or discovers it. Forces a fresh discovery when [force]. */
    suspend fun ensureConfig(force: Boolean = false): WebConfig = configMutex.withLock {
        val inMemory = config
        val current = inMemory ?: configStore.load()
        // Configs saved before unnamed chunks were mapped (D22) can't find lazy community ops: refresh
        // them. Only checked for a config read from disk: a fresh discovery that happens to have no
        // numeric chunks must not trigger a full rediscovery on every request.
        val stale = inMemory == null && current != null && current.chunks.keys.none { it.all(Char::isDigit) }
        val cfg = if (current == null || force || stale) {
            discover(current).also { configStore.save(it) }
        } else current
        adopt(cfg)
        cfg
    }

    /**
     * Reads x.com's setup. For accounts on X's new web client, which can't be read yet, uses the newest
     * of the saved setup and the one shipped with the app: X still accepts the old client's calls.
     */
    private suspend fun discover(current: WebConfig?): WebConfig = try {
        discovery.discover(session(), current)
    } catch (e: UnreadableSiteException) {
        val known = listOfNotNull(current, configStore.bundled()).maxByOrNull { it.fetchedAtMs } ?: throw e
        log("x.com not readable (${e.message}): using the setup from ${known.fetchedAtMs}")
        discovery.withPageKey(known, e)
    }

    private fun adopt(cfg: WebConfig) {
        if (cfg !== config) {
            config = cfg
            generator = TransactionIdGenerator(Base64.getDecoder().decode(cfg.verificationKey), cfg.animationKey)
        }
    }

    private suspend fun operation(name: String): Pair<WebConfig, OperationInfo> {
        var cfg = ensureConfig()
        cfg.operations[name]?.let { return cfg to it }
        cfg = configMutex.withLock {
            val current = config!!
            // Not in any known chunk: a config older than a few minutes may predate X's latest
            // bundle (or this app's chunk map), so rediscover once and search the fresh one.
            val found = discovery.findOperation(current, name)
                ?: if (System.currentTimeMillis() - current.fetchedAtMs > 5 * 60_000) {
                    discovery.findOperation(discover(current), name)
                } else null
            if (found == null) throw XApiException(404, "Operation $name not found")
            configStore.save(found)
            adopt(found)
            found
        }
        return cfg to cfg.operations.getValue(name)
    }

    /** GraphQL query (GET). Returns the `data` object. */
    suspend fun query(op: String, variables: JsonObject, fieldToggles: Map<String, Boolean> = emptyMap()): JsonObject =
        graphql(op, variables, fieldToggles, post = false, retry = true)

    /** GraphQL mutation, or a query the web client sends as POST (e.g. HomeTimeline). */
    suspend fun mutate(op: String, variables: JsonObject): JsonObject = graphql(op, variables, emptyMap(), post = true, retry = false)

    suspend fun postQuery(op: String, variables: JsonObject): JsonObject = graphql(op, variables, emptyMap(), post = true, retry = true)

    private suspend fun graphql(
        op: String,
        variables: JsonObject,
        fieldToggles: Map<String, Boolean>,
        post: Boolean,
        retry: Boolean,
        retried: Boolean = false,
    ): JsonObject {
        val (cfg, info) = try { operation(op) } catch (e: Exception) {
            // Nothing was sent, so nothing else would show in a problem report (issue #31).
            if (e !is CancellationException) onCall(ApiCall(if (post) "POST" else "GET", op, 0, 0, null, "Not sent: ${e.message}"))
            throw e
        }
        val features = buildJsonObject { info.features.forEach { put(it, cfg.featureValues[it] ?: true) } }
        val toggles = buildJsonObject {
            info.fieldToggles.forEach { put(it, fieldToggles[it] ?: false) }
            fieldToggles.forEach { (k, v) -> put(k, v) }
        }
        val path = "/i/api/graphql/${info.queryId}/$op"
        // Built fresh per attempt: every request needs its own transaction id.
        suspend fun request() = if (post) {
            val body = buildJsonObject {
                put("variables", variables)
                if (info.features.isNotEmpty()) put("features", features)
                put("queryId", info.queryId)
            }
            baseRequest(path, "POST", cfg).post(body.toString().toRequestBody(JSON_TYPE)).build()
        } else {
            val url = "${WebConfigDiscovery.WEB_BASE}$path".toHttpUrl().newBuilder()
                .addQueryParameter("variables", variables.toString())
                .apply {
                    if (info.features.isNotEmpty()) addQueryParameter("features", features.toString())
                    if (toggles.isNotEmpty()) addQueryParameter("fieldToggles", toggles.toString())
                }.build()
            baseRequest(path, "GET", cfg).url(url).get().build()
        }
        return try {
            // Mutations aren't retried: a timed-out write may have gone through.
            val body = if (retry) withTransientRetry(op) { execute(request()) } else execute(request())
            body.let { json.parseToJsonElement(it).jsonObject }.also { checkGraphqlErrors(it) }["data"]
                ?.jsonObject ?: JsonObject(emptyMap())
        } catch (e: XApiException) {
            // Writes aren't retried, so this is the only record of why X refused one.
            if (!retry) log("$op refused: ${e.code} ${e.message}")
            // X refuses with a plain 200: without this a report shows the call as fine.
            if (e is XRefusedException) onCall(ApiCall(if (post) "POST" else "GET", path, 200, 0, null, "Refused: ${e.message}"))
            // Stale queryId / feature set after a web deploy → rediscover once and retry.
            if (!retried && e.code in setOf(400, 404, 422) && !(e is XRefusedException && !retry)) {
                ensureConfig(force = true)
                graphql(op, variables, fieldToggles, post, retry, retried = true)
            } else throw e
        }
    }

    /**
     * X's edge answers heavy reads (TweetDetail especially) with Cloudflare 52x / 5xx or a stalled
     * connection now and then; a quick retry almost always succeeds. Two retries, jittered backoff.
     */
    private suspend fun <T> withTransientRetry(op: String, retries: Int = MAX_RETRIES, block: suspend () -> T): T {
        var attempt = 0
        while (true) {
            val started = System.nanoTime()
            try {
                return block().also { log("$op ok in ${(System.nanoTime() - started) / 1_000_000} ms (attempt ${attempt + 1})") }
            } catch (e: Exception) {
                val transient = (e is XApiException && isTransient(e.code)) || e is InterruptedIOException || e is SocketException
                log("$op failed in ${(System.nanoTime() - started) / 1_000_000} ms: ${e.message}")
                if (!transient || attempt >= retries) throw e
                kotlinx.coroutines.delay(BACKOFF_MS[minOf(attempt, BACKOFF_MS.lastIndex)] * (1 + attempt / BACKOFF_MS.size) + (0..250).random())
                attempt++
            }
        }
    }

    private fun isTransient(code: Int) = code == 500 || code in 502..504 || code in 520..524

    private fun log(msg: String) = logger(msg)

    /** A line in the API log (debug builds show it), for work outside the request helpers. */
    fun note(msg: String) = logger(msg)

    /** Legacy REST v1.1 form POST (follow, mute, block…). */
    suspend fun restPost(path: String, form: Map<String, String>): JsonElement {
        val cfg = ensureConfig()
        val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
        val req = baseRequest(path, "POST", cfg).post(body).build()
        return json.parseToJsonElement(execute(req))
    }

    /**
     * Form POST to a path that carries its own query (X's feedback links, e.g.
     * `/i/api/2/timeline/feedback.json?feedback_type=…&action_metadata=…`). Signed for the path alone,
     * as the web client does.
     */
    suspend fun restPostWithQuery(pathAndQuery: String, form: Map<String, String>): JsonElement {
        val cfg = ensureConfig()
        val path = pathAndQuery.substringBefore('?')
        val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
        val req = baseRequest(path, "POST", cfg).url(WebConfigDiscovery.WEB_BASE + pathAndQuery).post(body).build()
        val text = execute(req)
        return if (text.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(text)
    }

    /** Form POST to another X host with the same signing (poll cards on `caps.x.com`). */
    suspend fun restPostAt(host: String, path: String, form: Map<String, String>): JsonElement {
        val cfg = ensureConfig()
        val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
        val req = baseRequest(path, "POST", cfg).url("$host$path").post(body).build()
        return json.parseToJsonElement(execute(req))
    }

    /** JSON POST to a REST path (e.g. media alt text). */
    suspend fun restPostJson(path: String, body: JsonObject): JsonElement {
        val cfg = ensureConfig()
        val req = baseRequest(path, "POST", cfg).post(body.toString().toRequestBody(JSON_TYPE)).build()
        val text = execute(req)
        return if (text.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(text)
    }

    /** JSON POST whose answer isn't one JSON document (Grok's streamed NDJSON): the raw text. */
    suspend fun restPostJsonText(path: String, body: JsonObject): String {
        val cfg = ensureConfig()
        return execute(baseRequest(path, "POST", cfg).post(body.toString().toRequestBody(JSON_TYPE)).build())
    }

    /**
     * The media upload endpoint on `upload.x.com` (INIT / APPEND / FINALIZE / STATUS), signed like
     * the web client. [chunk] is sent as multipart `media` for APPEND.
     */
    suspend fun upload(params: Map<String, String>, chunk: ByteArray? = null): JsonObject {
        val cfg = ensureConfig()
        val path = "/i/media/upload.json"
        val status = params["command"] == "STATUS"
        val url = "https://upload.x.com$path".toHttpUrl().newBuilder()
            .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
        // Built fresh per attempt (its own transaction id).
        suspend fun request(): Request {
            val b = baseRequest(path, if (status) "GET" else "POST", cfg).url(url)
            return when {
                status -> b.get()
                chunk != null -> b.post(
                    okhttp3.MultipartBody.Builder().setType(okhttp3.MultipartBody.FORM)
                        .addFormDataPart("media", "blob", chunk.toRequestBody("application/octet-stream".toMediaType()))
                        .build(),
                )
                else -> b.post(ByteArray(0).toRequestBody(null))
            }.build()
        }
        // upload.x.com answers big uploads with Cloudflare 52x now and then. Every step is safe to
        // repeat (a chunk goes to the same segment index), so those are retried instead of
        // failing the whole post.
        val label = "upload " + (params["command"] ?: "") + (params["segment_index"]?.let { " #$it" } ?: "")
        val text = withTransientRetry(label, retries = UPLOAD_RETRIES) { execute(request()) }
        return if (text.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(text).jsonObject
    }

    /**
     * Opens X's live event stream on `api.x.com` with [topic] (see [LivePipeline]). Like x.com's
     * EventSource it carries only the session cookies. The caller reads and closes the response.
     */
    suspend fun openLiveStream(topic: String): Response = withContext(Dispatchers.IO) {
        val s = session() ?: throw NotLoggedInException()
        if (!s.isValid) throw NotLoggedInException()
        val url = "$LIVE_BASE/live_pipeline/events".toHttpUrl().newBuilder().addQueryParameter("topic", topic).build()
        val req = Request.Builder().url(url)
            .header("User-Agent", WebConfigDiscovery.USER_AGENT)
            .header("Cookie", s.cookies)
            .header("Accept", "text/event-stream")
            .header("Referer", "${WebConfigDiscovery.WEB_BASE}/")
            .header("Origin", WebConfigDiscovery.WEB_BASE)
            .get().build()
        // The stream stays open; X sends a heartbeat every ~25 s, so a long silence means it's gone.
        liveHttp.newCall(req).execute().also { log("live stream ${it.code}") }
    }

    /** Adds and drops live topics for the stream session [sessionId] (x.com renews them every ~100 s). */
    suspend fun liveSubscribe(sessionId: String, subscribe: List<String>, unsubscribe: List<String>) {
        val cfg = ensureConfig()
        val path = "/1.1/live_pipeline/update_subscriptions"
        val body = FormBody.Builder()
            .add("sub_topics", subscribe.joinToString(","))
            .add("unsub_topics", unsubscribe.joinToString(","))
            .build()
        val req = baseRequest(path, "POST", cfg).url("$LIVE_BASE$path")
            .header("LivePipeline-Session", sessionId)
            .post(body).build()
        execute(req)
        log("live subscribe +${subscribe.size} -${unsubscribe.size}")
    }

    private val liveHttp by lazy { http.newBuilder().readTimeout(75, TimeUnit.SECONDS).build() }

    suspend fun restGet(path: String, params: Map<String, String> = emptyMap()): JsonElement {
        val cfg = ensureConfig()
        val url = "${WebConfigDiscovery.WEB_BASE}$path".toHttpUrl().newBuilder()
            .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
        return json.parseToJsonElement(execute(baseRequest(path, "GET", cfg).url(url).get().build()))
    }

    private suspend fun baseRequest(path: String, method: String, cfg: WebConfig): Request.Builder {
        val s = session() ?: throw NotLoggedInException()
        if (!s.isValid) throw NotLoggedInException()
        return Request.Builder()
            .url("${WebConfigDiscovery.WEB_BASE}$path")
            .header("User-Agent", WebConfigDiscovery.USER_AGENT)
            .header("Authorization", "Bearer ${URLDecoder.decode(cfg.bearer, "UTF-8")}")
            .header("Cookie", s.cookies)
            .header("x-csrf-token", s.ct0!!)
            .header("x-twitter-auth-type", "OAuth2Session")
            .header("x-twitter-active-user", "yes")
            .header("x-twitter-client-language", language())
            .header("x-client-transaction-id", generator!!.generate(method, path))
            .header("timezone", TimeZone.getDefault().id)
            .header("Referer", "${WebConfigDiscovery.WEB_BASE}/home")
            .header("Origin", WebConfigDiscovery.WEB_BASE)
            .header("Accept", "*/*")
    }

    private suspend fun execute(request: Request): String = withContext(Dispatchers.IO) {
        val started = System.nanoTime()
        fun report(code: Int, body: String?, error: String?) = runCatching {
            onCall(ApiCall(request.method, request.url.encodedPath, code, (System.nanoTime() - started) / 1_000_000, body, error))
        }
        val res = try { http.newCall(request).execute() } catch (e: Exception) { report(0, null, e.javaClass.simpleName + ": " + e.message); throw e }
        res.use { res ->
            updateCookies(res)
            val body = res.body.string()
            report(res.code, body, if (res.isSuccessful) null else "HTTP ${res.code}")
            when {
                res.code == 401 -> throw NotLoggedInException()
                res.code == 429 -> throw RateLimitedException(res.header("x-rate-limit-reset")?.toLongOrNull())
                !res.isSuccessful -> {
                    // X's own reason when it gives one ("You attempted to reply to a post that is deleted…").
                    val said = runCatching {
                        Json.parseToJsonElement(body).jsonObject["errors"]?.jsonArray?.firstOrNull()?.jsonObject?.get("message")?.jsonPrimitive?.content
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                    throw XApiException(res.code, said ?: "HTTP ${res.code} for ${request.url.encodedPath}", body.take(500))
                }
            }
            body
        }
    }

    /** x.com rotates ct0 occasionally; keep the session in step with Set-Cookie. */
    private suspend fun updateCookies(res: Response) {
        val setCookies = res.headers("set-cookie")
        if (setCookies.isEmpty()) return
        var s = session ?: return
        for (c in setCookies) {
            val kv = c.substringBefore(';')
            val name = kv.substringBefore('=')
            val value = kv.substringAfter('=', "")
            if (name in setOf("ct0", "auth_token", "twid") && value.isNotEmpty()) s = s.withCookie(name, value)
        }
        if (s != session) setSession(s)
    }

    private fun checkGraphqlErrors(root: JsonObject) {
        val errors = root["errors"]?.jsonArray ?: return
        // Partial data is fine, but X refuses a write (CreateTweet…) with its errors and an empty
        // `data: {}`: that's a failure, and X's own message is what the person needs to see.
        val data = root["data"]
        val hasData = data != null && data !is JsonNull && (data as? JsonObject)?.values?.any { it !is JsonNull && (it as? JsonObject)?.isEmpty() != true } != false
        if (hasData) return
        val msg = errors.firstOrNull()?.jsonObject?.get("message")?.jsonPrimitive?.content ?: "GraphQL error"
        val code = errors.firstOrNull()?.jsonObject?.get("code")?.jsonPrimitive?.content
        // X often ends its message with the code already; add it only when it doesn't.
        throw XRefusedException(msg + (code?.takeUnless { msg.contains("($it)") }?.let { " ($it)" } ?: ""), root.toString().take(500), code?.toIntOrNull())
    }

    companion object {
        private val JSON_TYPE = "application/json".toMediaType()
        /** Host of the live event stream and its subscriptions. */
        private const val LIVE_BASE = "https://api.x.com"
        private const val MAX_RETRIES = 2
        private const val UPLOAD_RETRIES = 4
        private val BACKOFF_MS = longArrayOf(500, 1500)
    }
}

internal fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString || it.content != "null" }?.content
