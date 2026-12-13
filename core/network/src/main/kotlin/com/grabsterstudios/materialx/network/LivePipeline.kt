package com.grabsterstudios.materialx.network

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * X's live pipeline, as x.com uses it (captured December 2026): one server-sent event stream
 * (`api.x.com/live_pipeline/events`), opened with the first topic. Its first message gives a session
 * id, how long subscriptions last and the heartbeat. More topics are added and renewed with
 * `update_subscriptions` under that session. Posts' numbers then arrive only when they change,
 * so nothing is asked for on a timer.
 */
object LiveEvents {
    sealed interface Event
    data class Config(val sessionId: String, val ttlMs: Long, val heartbeatMs: Long) : Event

    /** New numbers for a post; null fields weren't in the message (unchanged). */
    data class Engagement(
        val postId: String,
        val likes: Long? = null,
        val reposts: Long? = null,
        val replies: Long? = null,
        val quotes: Long? = null,
        val bookmarks: Long? = null,
        val views: Long? = null,
    ) : Event

    const val POST_TOPIC = "/tweet_engagement/"

    private val json = Json { ignoreUnknownKeys = true }

    /** One `data:` payload (without the prefix), or null for anything else (subscription acks…). */
    fun parse(data: String): Event? {
        val root = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: return null
        val topic = root.str("topic") ?: return null
        val payload = root["payload"] as? JsonObject ?: return null
        if (topic == "/system/config") {
            val c = payload["config"] as? JsonObject ?: return null
            return Config(
                sessionId = c.str("session_id") ?: return null,
                ttlMs = c.str("subscription_ttl_millis")?.toLongOrNull() ?: 120_000,
                heartbeatMs = c.str("heartbeat_millis")?.toLongOrNull() ?: 25_000,
            )
        }
        if (!topic.startsWith(POST_TOPIC)) return null
        val e = payload["tweet_engagement"] as? JsonObject ?: return null
        fun n(k: String) = e.str(k)?.toLongOrNull()
        return Engagement(
            postId = topic.removePrefix(POST_TOPIC),
            likes = n("like_count"),
            reposts = n("retweet_count"),
            replies = n("reply_count"),
            quotes = n("quote_count"),
            bookmarks = n("bookmark_count"),
            views = (e["view_count_info"] as? JsonObject)?.str("count")?.toLongOrNull(),
        ).takeIf { listOf(it.likes, it.reposts, it.replies, it.quotes, it.bookmarks, it.views).any { v -> v != null } }
    }
}

/**
 * Keeps one live stream open while [watched] has post ids, subscribed to exactly those (renewed
 * before X lets them lapse), and emits their new numbers. With nothing watched for a little while
 * (nothing on screen, or the app in the background), the stream is closed. Errors close it and it
 * reopens after a pause; [connected] says whether it's up (callers fall back to polling if not).
 */
class LivePipeline(private val api: XApiClient) {

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    fun engagements(watched: StateFlow<Set<String>>): Flow<LiveEvents.Engagement> = channelFlow {
        var backoff = 2_000L
        while (isActive) {
            val first = watched.first { it.isNotEmpty() }.first()
            val response = runCatching { api.openLiveStream(LiveEvents.POST_TOPIC + first) }.getOrNull()
            if (response == null || !response.isSuccessful) {
                response?.close()
                delay(backoff); backoff = (backoff * 2).coerceAtMost(MAX_BACKOFF_MS); continue
            }
            backoff = 2_000L
            _connected.value = true
            try {
                coroutineScope {
                    // The read below blocks: closing the response is what ends it when we stop.
                    val closer = launch { try { awaitCancellation() } finally { response.close() } }
                    val config = CompletableDeferred<LiveEvents.Config>()
                    // Subscriptions: whatever is watched, renewed before the session's lifetime ends.
                    val upkeep = launch {
                        val c = withTimeoutOrNull(15_000) { config.await() } ?: run { response.close(); return@launch }
                        var subscribed = setOf(LiveEvents.POST_TOPIC + first)
                        var renewedAt = System.currentTimeMillis()
                        var idleSince = 0L
                        val renewEvery = (c.ttlMs * 3 / 4).coerceAtLeast(10_000)
                        while (isActive) {
                            val want = watched.value.map { LiveEvents.POST_TOPIC + it }.toSet()
                            if (want.isEmpty()) {
                                if (idleSince == 0L) idleSince = System.currentTimeMillis()
                                if (System.currentTimeMillis() - idleSince >= IDLE_CLOSE_MS) { response.close(); return@launch }
                            } else idleSince = 0L
                            // Like x.com: only what's new, except when renewing (everything, before
                            // X lets them lapse). Dropped ones are unsubscribed.
                            val renew = System.currentTimeMillis() - renewedAt >= renewEvery
                            val add = if (renew) want else want - subscribed
                            val drop = subscribed - want
                            if (add.isNotEmpty() || drop.isNotEmpty()) {
                                runCatching { api.liveSubscribe(c.sessionId, add.toList(), drop.toList()) }
                            }
                            if (renew) renewedAt = System.currentTimeMillis()
                            subscribed = want
                            // Wait for a change to what's watched (or the next renewal), then let
                            // scrolling settle so a fling sends one update, not dozens.
                            val wait = if (want.isEmpty()) IDLE_CLOSE_MS else (renewEvery - (System.currentTimeMillis() - renewedAt)).coerceAtLeast(1_000)
                            val changed = withTimeoutOrNull(wait) {
                                watched.first { now -> now.map { LiveEvents.POST_TOPIC + it }.toSet() != want }
                            }
                            if (changed != null) delay(SETTLE_MS)
                        }
                    }
                    launch(Dispatchers.IO) {
                        val source = response.body.source()
                        while (isActive) {
                            val line = source.readUtf8Line() ?: break
                            if (!line.startsWith("data:")) continue
                            when (val e = LiveEvents.parse(line.removePrefix("data:").trim())) {
                                is LiveEvents.Config -> { api.note("live session, ttl ${e.ttlMs} ms"); config.complete(e) }
                                is LiveEvents.Engagement -> { api.note("live update ${e.postId}"); send(e) }
                                null -> Unit
                            }
                        }
                        upkeep.cancel()
                        closer.cancel()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Dropped connection: reopen after a pause.
            } finally {
                response.close()
                if (_connected.value) api.note("live stream closed")
                _connected.value = false
            }
            delay(backoff)
        }
        awaitClose()
    // Closing a response (an HTTP/2 reset) writes to the socket: never on the main thread, which
    // is where this is collected from (it crashed with NetworkOnMainThreadException).
    }.flowOn(Dispatchers.IO)

    private companion object {
        const val MAX_BACKOFF_MS = 60_000L
        /** Nothing watched this long: close the stream (it reopens when something is). */
        const val IDLE_CLOSE_MS = 15_000L
        /** After what's on screen changes, wait this long for scrolling to settle before subscribing. */
        const val SETTLE_MS = 1_200L
    }
}
