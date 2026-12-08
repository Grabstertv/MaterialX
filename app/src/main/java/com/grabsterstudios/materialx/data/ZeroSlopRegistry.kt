package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.slop.AccountLabel
import com.grabsterstudios.materialx.slop.AccountRecord
import com.grabsterstudios.materialx.slop.Firestore
import com.grabsterstudios.materialx.slop.ImageScore
import com.grabsterstudios.materialx.slop.PostScore
import com.grabsterstudios.materialx.slop.ProfileStats
import com.grabsterstudios.materialx.slop.SlopRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

/**
 * The Zero Slop community registry (D37): labels for accounts, posts and images, plus the
 * community's votes and reports. Reads are batched per page and cached on disk (long lifetimes:
 * the registry runs on its author's free quota); writes wait 5 s so they can be undone.
 *
 * Talks only to the registry, through the shared OkHttp client, never with X's cookies.
 */
class ZeroSlopRegistry(
    private val http: OkHttpClient,
    dir: File,
    private val scope: CoroutineScope,
    private val settings: StateFlow<ZeroSlopSettings>,
) {
    @Serializable
    data class Cached<T>(val value: T? = null, val at: Long = 0)

    @Serializable
    private data class Snapshot(
        val accounts: Map<String, Cached<AccountRecord>> = emptyMap(),
        val suspects: Map<String, Cached<AccountRecord>> = emptyMap(),
        val posts: Map<String, Cached<PostScore>> = emptyMap(),
        val images: Map<String, Cached<ImageScore>> = emptyMap(),
    )

    /** Your own votes and answers, kept on the phone so labels and buttons remember them. */
    @Serializable
    data class Mine(
        /** "acct:<id>" / "post:<id>" / "img:<id>" → true = agreed, false = disagreed. */
        val votes: Map<String, Boolean> = emptyMap(),
        /** Tweet id (or "acct:<id>") → true = slop, false = not slop. */
        val marks: Map<String, Boolean> = emptyMap(),
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val folder = File(dir, "zeroslop").apply { mkdirs() }
    private val cacheFile = File(folder, "cache.json")
    private val mineFile = File(folder, "mine.json")

    private val state = MutableStateFlow(
        runCatching { json.decodeFromString<Snapshot>(cacheFile.readText()) }.getOrNull()?.pruned() ?: Snapshot(),
    )
    private val _mine = MutableStateFlow(runCatching { json.decodeFromString<Mine>(mineFile.readText()) }.getOrNull() ?: Mine())
    val mine: StateFlow<Mine> = _mine.asStateFlow()

    /** Lower-case handle → account label (null value = not in the registry). */
    val accounts = MutableStateFlow<Map<String, AccountRecord?>>(emptyMap())
    val suspects = MutableStateFlow<Map<String, AccountRecord?>>(emptyMap())
    val posts = MutableStateFlow<Map<String, PostScore?>>(emptyMap())
    val images = MutableStateFlow<Map<String, ImageScore?>>(emptyMap())

    init { publish() }

    private fun publish() {
        val s = state.value
        accounts.value = s.accounts.mapValues { it.value.value }
        suspects.value = s.suspects.mapValues { it.value.value }
        posts.value = s.posts.mapValues { it.value.value }
        images.value = s.images.mapValues { it.value.value }
    }

    private fun Snapshot.pruned(now: Long = System.currentTimeMillis()): Snapshot {
        val keep = 7L * DAY
        fun <T> Map<String, Cached<T>>.fresh() = filterValues { now - it.at < keep }.entries
            .sortedByDescending { it.value.at }.take(MAX_ENTRIES).associate { it.key to it.value }
        return Snapshot(accounts.fresh(), suspects.fresh(), posts.fresh(), images.fresh())
    }

    private val inFlight = HashSet<String>()
    private val lock = Mutex()
    private var backoffUntil = 0L
    private var backoffMs = 5 * MINUTE

    private val queued = LinkedHashMap<String, Post>()
    private val queuedHandles = LinkedHashSet<String>()

    /** Looks up one account (a profile being shown). */
    fun lookupAccount(handle: String) {
        if (!settings.value.enabled) return
        synchronized(queued) { queuedHandles += SlopRules.accountId(handle) }
        schedule()
    }
    private var flushJob: Job? = null

    /**
     * Looks up everything on these posts that isn't cached (authors, the posts, their images).
     * Calls within a moment of each other (every card on screen) are merged into one batch.
     */
    fun lookup(items: List<Post>) {
        if (!settings.value.enabled || items.isEmpty()) return
        synchronized(queued) { items.forEach { queued[it.id] = it } }
        schedule()
    }

    private fun schedule() {
        if (flushJob?.isActive == true) return
        flushJob = scope.launch {
            delay(150)
            val (batch, extra) = synchronized(queued) {
                (queued.values.toList() to queuedHandles.toList()).also { queued.clear(); queuedHandles.clear() }
            }
            flush(batch, extra)
        }
    }

    private fun flush(items: List<Post>, extraHandles: List<String> = emptyList()) {
        val cfg = settings.value
        if (!cfg.enabled || (items.isEmpty() && extraHandles.isEmpty())) return
        val now = System.currentTimeMillis()
        if (now < backoffUntil) return
        val all = items.flatMap { listOfNotNull(it, it.repostOf, it.quoted, it.repostOf?.quoted) }
        val s = state.value
        fun <T> stale(m: Map<String, Cached<T>>, id: String, hit: Long, miss: Long) =
            m[id]?.let { c -> now - c.at > (if (c.value != null) hit else miss) } ?: true
        val handles = (all.map { SlopRules.accountId(it.author.handle) } + extraHandles).distinct()
        val accountIds = handles.filter { stale(s.accounts, it, 6 * HOUR, 6 * HOUR) }
        val suspectIds = handles.filter { stale(s.suspects, it, 6 * HOUR, 6 * HOUR) }
        val postIds = all.map { it.id }.distinct().filter { stale(s.posts, it, DAY, 6 * HOUR) }
        val imageIds = if (!cfg.imageLabels) emptyList() else all.flatMap { p -> p.media.mapNotNull { SlopRules.mediaIdFor(it.previewUrl) } }
            .distinct().filter { stale(s.images, it, 6 * HOUR, 6 * HOUR) }
        scope.launch(Dispatchers.IO) {
            fetch("slop_accounts", accountIds) { id, f -> state.update { it.copy(accounts = it.accounts + (id to Cached(f?.let(Firestore::account), now))) } }
            fetch("suspicious_accounts", suspectIds) { id, f -> state.update { it.copy(suspects = it.suspects + (id to Cached(f?.let(Firestore::suspect), now))) } }
            fetch("slop_registry", postIds) { id, f -> state.update { it.copy(posts = it.posts + (id to Cached(f?.let(Firestore::post), now))) } }
            fetch("image_registry", imageIds) { id, f -> state.update { it.copy(images = it.images + (id to Cached(f?.let(Firestore::image), now))) } }
            publish()
            save()
        }
    }

    private suspend fun fetch(collection: String, ids: List<String>, put: (String, Firestore.Fields?) -> Unit) {
        val todo = lock.withLock { ids.filter { inFlight.add("$collection/$it") } }
        try {
            todo.chunked(50).forEach { chunk ->
                val body = Firestore.batchGetBody(chunk.map { Firestore.name(collection, it) })
                val res = post("documents:batchGet", body) ?: return
                val found = Firestore.parseBatch(res)
                chunk.forEach { id -> if (found.containsKey(id)) put(id, found[id]) }
            }
        } finally {
            lock.withLock { todo.forEach { inFlight.remove("$collection/$it") } }
        }
    }

    /** POSTs to the registry; null on any failure (and backs off on a 429). */
    private fun post(method: String, body: JsonElement): JsonElement? {
        if (System.currentTimeMillis() < backoffUntil) return null
        val req = Request.Builder()
            .url("${Firestore.BASE}:${method.removePrefix("documents:")}?key=$API_KEY")
            .post(body.toString().toRequestBody(JSON))
            .build()
        return runCatching {
            http.newCall(req).execute().use { r ->
                if (r.code == 429) {
                    backoffUntil = System.currentTimeMillis() + backoffMs
                    backoffMs = (backoffMs * 2).coerceAtMost(60 * MINUTE)
                    return null
                }
                if (!r.isSuccessful) return null
                backoffMs = 5 * MINUTE
                json.parseToJsonElement(r.body.string())
            }
        }.getOrNull()
    }

    private var saveJob: Job? = null
    private fun save() {
        saveJob?.cancel()
        saveJob = scope.launch(Dispatchers.IO) {
            delay(2_000)
            runCatching { cacheFile.writeText(json.encodeToString(Snapshot.serializer(), state.value.pruned())) }
        }
    }

    private fun saveMine() {
        scope.launch(Dispatchers.IO) { runCatching { mineFile.writeText(json.encodeToString(Mine.serializer(), _mine.value)) } }
    }

    private val profileCache = HashMap<String, Pair<Long, ProfileStats?>>()

    /** "N AI-heavy posts" for a profile, from the registry's posts by that author (cached 1 h). */
    suspend fun profileStats(handle: String): ProfileStats? = withContext(Dispatchers.IO) {
        if (!settings.value.enabled) return@withContext null
        val key = SlopRules.accountId(handle)
        profileCache[key]?.let { (at, v) -> if (System.currentTimeMillis() - at < HOUR) return@withContext v }
        // The registry stores the handle as written ("@Name"); try that, then lower case.
        val scores = listOf("@" + handle.removePrefix("@"), "@$key").distinct().firstNotNullOfOrNull { h ->
            post("documents:runQuery", Firestore.postsByAuthorQuery(h))?.let(Firestore::parseQueryScores)?.takeIf { it.isNotEmpty() }
        }.orEmpty()
        Firestore.profileStats(scores).also { profileCache[key] = System.currentTimeMillis() to it }
    }

    // ---- Contributing: votes and answers, sent after an undo window. ----

    private val pending = HashMap<Long, Pair<Job, Mine>>()
    private var nextId = 0L

    /**
     * Applies [local] to your answers right away and sends [writes] after 5 seconds unless
     * [undo] is called with the returned id. On failure the local change is rolled back.
     */
    private fun contribute(writes: List<JsonObject>, local: (Mine) -> Mine, onFailed: () -> Unit, onSent: () -> Unit = {}): Long {
        val before = _mine.value
        _mine.value = local(before)
        val id = nextId++
        val job = scope.launch {
            delay(UNDO_MS)
            val ok = withContext(Dispatchers.IO) { post("documents:commit", Firestore.commitBody(writes)) != null }
            pending.remove(id)
            if (ok) { saveMine(); onSent() } else { _mine.value = before; onFailed() }
        }
        pending[id] = job to before
        return id
    }

    /** Cancels a contribution still in its undo window. */
    fun undo(id: Long) {
        val (job, before) = pending.remove(id) ?: return
        job.cancel()
        _mine.value = before
    }

    enum class Target(val collection: String, val prefix: String) {
        Account("slop_accounts", "acct"), Post("slop_registry", "post"), Image("image_registry", "img"),
    }

    /** 👍 "looks right" / 👎 "looks wrong" on a label. */
    fun vote(target: Target, id: String, agree: Boolean, onFailed: () -> Unit): Long =
        contribute(
            listOf(Firestore.increment(target.collection, id, if (agree) "upvotes" else "downvotes")),
            { it.copy(votes = it.votes + ("${target.prefix}:$id" to agree)) }, onFailed,
            onSent = { countVote(target, id, agree) },
        )

    /** Shows a sent vote in the counts right away (the cache would only catch up hours later). */
    private fun countVote(target: Target, id: String, agree: Boolean) {
        fun up(u: Long) = if (agree) u + 1 else u
        fun down(d: Long) = if (agree) d else d + 1
        state.update { s ->
            when (target) {
                Target.Account -> s.copy(accounts = s.accounts[id]?.let { c -> c.value?.let { v -> s.accounts + (id to c.copy(value = v.copy(upvotes = up(v.upvotes), downvotes = down(v.downvotes)))) } } ?: s.accounts)
                Target.Post -> s.copy(posts = s.posts[id]?.let { c -> c.value?.let { v -> s.posts + (id to c.copy(value = v.copy(upvotes = up(v.upvotes), downvotes = down(v.downvotes)))) } } ?: s.posts)
                Target.Image -> s.copy(images = s.images[id]?.let { c -> c.value?.let { v -> s.images + (id to c.copy(value = v.copy(upvotes = up(v.upvotes), downvotes = down(v.downvotes)))) } } ?: s.images)
            }
        }
        publish(); save()
    }

    /**
     * "Is this slop?" on a post. A yes on a new author starts their registry entry ([flagFactory]
     * labels them a slop factory); an answer on an already-scored post also counts as a vote, and
     * its known images get the answer too.
     */
    fun markPost(post: Post, slop: Boolean, tactic: String, flagFactory: Boolean, onFailed: () -> Unit): Long {
        val author = Firestore.Author(post.author.handle, post.author.name, post.author.avatarUrl)
        val handle = SlopRules.accountId(post.author.handle)
        val writes = buildList {
            add(Firestore.markPost(post.id, post.text, author, if (slop) tactic else HUMAN_TYPE))
            val known = state.value.accounts[handle]
            when {
                slop && flagFactory -> add(Firestore.reportAccount(author, "red"))
                slop && known != null && known.value == null -> add(Firestore.reportAccount(author, "none"))
            }
            posts.value[post.id]?.takeIf { SlopRules.showScore(it) }?.let {
                add(Firestore.increment("slop_registry", post.id, if (slop) "upvotes" else "downvotes"))
            }
            post.media.mapNotNull { SlopRules.mediaIdFor(it.previewUrl) }.filter { images.value[it] != null }.forEach {
                add(Firestore.increment("image_registry", it, if (slop) "marked_slop" else "marked_not_slop"))
            }
        }
        return contribute(writes, { it.copy(marks = (it.marks + (post.id to slop)).entries.toList().takeLast(MAX_MARKS).associate { e -> e.toPair() }) }, onFailed)
    }

    /** "Is this account slop?": a label for an unlabelled account, otherwise a vote on its label. */
    fun markAccount(user: User, answer: AccountLabel, onFailed: () -> Unit): Long {
        val id = SlopRules.accountId(user.handle)
        val current = accounts.value[id]?.label
        if (current == AccountLabel.Factory || current == AccountLabel.HighAi || current == AccountLabel.Human) {
            return vote(Target.Account, id, agree = current == answer, onFailed)
        }
        val shield = when (answer) { AccountLabel.Factory -> "red"; AccountLabel.HighAi -> "blue"; else -> "green" }
        return contribute(
            listOf(Firestore.reportAccount(Firestore.Author(user.handle, user.name, user.avatarUrl), shield)),
            { it.copy(marks = it.marks + ("acct:$id" to (answer != AccountLabel.Human))) }, onFailed,
        )
    }

    /** Forgets cached labels and your answers on this phone (the registry keeps what was sent). */
    fun clear() {
        state.value = Snapshot(); publish()
        _mine.value = Mine()
        profileCache.clear()
        scope.launch(Dispatchers.IO) { cacheFile.delete(); mineFile.delete() }
    }

    companion object {
        /** The registry's public web key (shipped in the Zero Slop extension itself). */
        private const val API_KEY = "AIzaSyDDx5ZbgWcgsKxsP78EubqyWRHL9yxdXec"
        private const val HUMAN_TYPE = "type_organic_human"
        private const val MINUTE = 60_000L
        private const val HOUR = 60 * MINUTE
        private const val DAY = 24 * HOUR
        private const val MAX_ENTRIES = 5_000
        private const val MAX_MARKS = 1_000
        const val UNDO_MS = 5_000L
        private val JSON = "application/json".toMediaType()

        /** Registry tactics for "Is this slop? → What's the trick?", in the registry's own ids. */
        val TACTICS = listOf(
            "type_algo_overload" to "Overload (lists, threads, prompts)",
            "type_algo_curiosity" to "Curiosity gap",
            "type_algo_consensus" to "Fake consensus or bots",
            "type_psych_burnout" to "Hustle and burnout",
            "type_psych_imposter" to "Fear of falling behind",
            "type_psych_paranoia" to "Scare tactics",
            "type_psych_guilt" to "Guilt trip",
            "type_struct_math" to "Too-simple maths",
            "type_struct_launder" to "Borrowed credibility",
            "type_struct_beta" to "Fake test or result",
            "type_visual_hijack" to "Eye-catching visuals",
        )
    }
}
