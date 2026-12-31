package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.network.XRepository.HomeFeed
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * The posts you've had on screen in Home that X hasn't been told about yet (D86, issue #32). x.com
 * sends them with every Home request, so its next page ranks other posts; without them a refresh
 * brings nearly the same ones back. Per account and per feed, kept in [dir] between runs.
 */
class SeenPosts(
    private val dir: File,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()
    private val accounts = HashMap<String, Map<HomeFeed, LinkedHashSet<String>>>()
    private val saves = HashMap<String, Job>()

    private fun file(account: String) = File(dir, "$account.json")

    private suspend fun of(account: String) = accounts[account] ?: withContext(io) {
        val saved = runCatching { Json.decodeFromString(FORMAT, file(account).readText()) }.getOrDefault(emptyMap())
        HomeFeed.entries.associateWith { LinkedHashSet(saved[it.name].orEmpty()) }
    }.also { accounts[account] = it }

    /** What [feed]'s next request should tell X, oldest first. */
    suspend fun waiting(account: String, feed: HomeFeed): List<String> = mutex.withLock { of(account).getValue(feed).toList() }

    /** [ids] were on screen. */
    fun saw(account: String, ids: Collection<String>) {
        if (ids.isEmpty()) return
        scope.launch {
            mutex.withLock {
                for (feed in of(account).values) {
                    // Seen again: it counts as the newest.
                    feed.removeAll(ids.toSet())
                    feed.addAll(ids)
                    while (feed.size > MAX) feed.remove(feed.first())
                }
                save(account)
            }
        }
    }

    /** X has [ids] now, from a request for [feed] that went through. */
    suspend fun told(account: String, feed: HomeFeed, ids: List<String>) {
        if (ids.isEmpty()) return
        mutex.withLock { of(account).getValue(feed).removeAll(ids.toSet()); save(account) }
    }

    suspend fun deleteAccount(account: String) = mutex.withLock {
        saves.remove(account)?.cancel()
        accounts.remove(account)
        withContext(io) { file(account).delete() }
        Unit
    }

    /** Writes the file once things have been quiet for a moment (scrolling changes it all the time). */
    private fun save(account: String) {
        saves.remove(account)?.cancel()
        saves[account] = scope.launch {
            delay(SAVE_AFTER_MS)
            mutex.withLock {
                val now = accounts[account]?.entries?.associate { (feed, ids) -> feed.name to ids.toList() } ?: return@launch
                withContext(io) { runCatching { dir.mkdirs(); file(account).writeText(Json.encodeToString(FORMAT, now)) } }
            }
        }
    }

    private companion object {
        /** As many as x.com keeps. */
        const val MAX = 1500
        const val SAVE_AFTER_MS = 1_500L
        val FORMAT = MapSerializer(String.serializer(), ListSerializer(String.serializer()))
    }
}
