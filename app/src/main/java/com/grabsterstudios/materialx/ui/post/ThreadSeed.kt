package com.grabsterstudios.materialx.ui.post

import android.os.SystemClock
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelinePage
import com.grabsterstudios.materialx.network.XRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * What a reply row on a post page knew when it was tapped (D69), so the reply's page opens as the
 * same thread carried on: [path] is every post shown above the reply (the rows that were above the
 * page's post, that post, and the chain down to the reply), [below] the chain that answers it.
 * [rowTop] is where the row sat on screen (window y), so the reply's page puts its post there.
 */
class ThreadSeed(val from: String, val path: List<Post>, val below: List<Post>, val rowTop: Float)

object ThreadSeeds {
    private val seeds = LinkedHashMap<String, ThreadSeed>()
    fun put(id: String, seed: ThreadSeed) {
        seeds.remove(id)
        seeds[id] = seed
        while (seeds.size > 32) seeds.remove(seeds.keys.first())
    }
    fun get(id: String): ThreadSeed? = seeds[id]
    /** The ids above a reply opened from a row (for the morph between the two pages). */
    fun pathOf(id: String): List<String>? = seeds[id]?.path?.map { it.id }
}

/**
 * Which posts of a reply group make the chain from the page's post down to [target] (the posts it
 * answers, in order) and the chain that answers it, by reply links. Pure, unit-tested.
 */
fun chainAround(group: List<Post>, target: Post): Pair<List<Post>, List<Post>> {
    val byId = group.associateBy { it.id }
    val above = ArrayList<Post>()
    var parent = target.inReplyToId?.let(byId::get)
    while (parent != null && parent !in above) { above.add(0, parent); parent = parent.inReplyToId?.let(byId::get) }
    val below = ArrayList<Post>()
    var last = target.id
    for (p in group.dropWhile { it.id != target.id }.drop(1)) {
        if (p.inReplyToId != last) break
        below += p; last = p.id
    }
    return above to below
}

/**
 * The open post's thread (TweetDetail, first page, default sort) asked for the moment it's tapped,
 * before its page exists, so the page usually has it by the time the morph lands (D69).
 */
object DetailPrefetch {
    private const val FRESH_MS = 30_000L
    private class Entry(val at: Long, val job: Deferred<TimelinePage>)
    private val entries = HashMap<String, Entry>()

    fun start(scope: CoroutineScope, repo: XRepository, id: String) {
        val now = SystemClock.elapsedRealtime()
        if (entries[id]?.let { now - it.at < FRESH_MS } == true) return
        if (entries.size > 16) entries.clear()
        entries[id] = Entry(now, scope.async { repo.tweetDetail(id) })
    }

    /**
     * The prefetched page, once (null if there's none or it's old). If it failed, the failure is
     * thrown: the page shows its error and Retry at once, instead of quietly asking X again (a
     * 20 s timeout then took 40 s to show).
     */
    suspend fun take(id: String): TimelinePage? {
        val e = entries.remove(id) ?: return null
        if (SystemClock.elapsedRealtime() - e.at > FRESH_MS) { e.job.cancel(); return null }
        return e.job.await()
    }
}
