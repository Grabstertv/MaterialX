package com.grabsterstudios.materialx.data.offline

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.TimelinePage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Bookmarks kept on the phone, chosen one by one ("Keep offline", D70). Each account has its own
 * folder, `filesDir/offline/<accountId>/`: a small SQLite database (the post as JSON + an FTS4
 * table for search) and `media/` with its avatars, pictures and videos. Signing an account out
 * deletes its folder.
 *
 * Kept files are served in place of the network: Coil asks [localFile], video players ask
 * [localVideo], so kept posts draw with the normal post card.
 */
class OfflineStore(
    context: Context,
    http: OkHttpClient,
    private val scope: CoroutineScope,
    /** The screen size, to pick the video file that fits it. */
    private val screen: () -> Pair<Int, Int>,
) {
    private val root = File(context.filesDir, "offline")
    private val appContext = context.applicationContext
    private val client = http.newBuilder().cache(null).readTimeout(60, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private val lock = Mutex()

    private var account: String? = null
    private var db: Db? = null
    private var mediaDir: File? = null

    /** Stored file per [OfflineKeys.key], for the open account. */
    private val files = ConcurrentHashMap<String, File>()
    private val jobs = ConcurrentHashMap<String, Job>()

    private val _kept = MutableStateFlow<Set<String>>(emptySet())
    /** Ids of the posts kept by the open account. */
    val kept: StateFlow<Set<String>> = _kept

    private val _saving = MutableStateFlow<Map<String, Float>>(emptyMap())
    /** Posts whose files are still downloading, with progress 0..1. */
    val saving: StateFlow<Map<String, Float>> = _saving

    /** Opens [accountId]'s store (null: none signed in). Called when the active account changes. */
    suspend fun open(accountId: String?) = lock.withLock {
        if (accountId == account && db != null) return@withLock
        withContext(Dispatchers.IO) {
            jobs.values.forEach { it.cancel() }; jobs.clear()
            _saving.value = emptyMap()
            db?.close(); db = null; files.clear(); _kept.value = emptySet()
            account = accountId
            if (accountId == null) return@withContext
            val dir = File(root, accountId.filter { it.isLetterOrDigit() }).apply { mkdirs() }
            mediaDir = File(dir, "media").apply { mkdirs() }
            val d = Db(appContext, File(dir, "offline.db"))
            db = d
            val r = d.readableDatabase
            r.rawQuery("SELECT id FROM posts", null).use { c -> val s = HashSet<String>(); while (c.moveToNext()) s += c.getString(0); _kept.value = s }
            r.rawQuery("SELECT DISTINCT url, file FROM media", null).use { c ->
                while (c.moveToNext()) File(mediaDir, c.getString(1)).takeIf { it.isFile }?.let { files[c.getString(0)] = it }
            }
        }
    }

    fun isKept(id: String): Boolean = id in _kept.value

    /** The stored copy of the picture at [url], if a kept post has it. */
    fun localFile(url: String): File? = if (files.isEmpty()) null else files[OfflineKeys.key(url)]

    /** The stored video of [m], if a kept post has it. */
    fun localVideo(m: Media): File? = if (files.isEmpty()) null else files[OfflineKeys.videoKey(m.url)]

    /** Stores [post] (as the bookmarked post it is) and fetches its files in the background. */
    fun keep(post: Post) {
        val p = (post.repostOf ?: post).copy(bookmarked = true)
        if (p.id in _kept.value && !jobs.containsKey(p.id)) return
        _kept.update { it + p.id }
        _saving.update { it + (p.id to 0f) }
        jobs[p.id]?.cancel()
        jobs[p.id] = scope.launch(Dispatchers.IO) {
            try {
                val d = db ?: return@launch
                d.writableDatabase.run {
                    beginTransaction()
                    try {
                        val row = ContentValues().apply {
                            put("id", p.id); put("kept_at", System.currentTimeMillis()); put("json", json.encodeToString(Post.serializer(), p))
                        }
                        // Kept again (a fresher copy): the old row and its search text go first.
                        rawQuery("SELECT rowid FROM posts WHERE id = ?", arrayOf(p.id)).use { c ->
                            if (c.moveToFirst()) delete("posts_fts", "docid = ?", arrayOf(c.getLong(0).toString()))
                        }
                        delete("posts", "id = ?", arrayOf(p.id))
                        val rowId = insert("posts", null, row)
                        insert("posts_fts", null, ContentValues().apply { put("docid", rowId); put("body", OfflineKeys.searchText(p)) })
                        setTransactionSuccessful()
                    } finally { endTransaction() }
                }
                val (w, h) = screen()
                val wants = OfflineKeys.wanted(p, w, h)
                wants.forEachIndexed { i, want ->
                    fetch(p.id, want)
                    _saving.update { it + (p.id to (i + 1f) / wants.size) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "keep ${p.id} failed", e)
            } finally {
                jobs.remove(p.id)
                _saving.update { it - p.id }
            }
        }
    }

    private fun fetch(postId: String, want: OfflineKeys.Want) {
        val d = db ?: return
        val dir = mediaDir ?: return
        val name = OfflineKeys.fileName(want.key)
        val target = File(dir, name)
        if (!target.isFile) {
            val req = Request.Builder().url(want.download)
                .apply { if (want.video) header("Referer", "https://x.com/") }
                .build()
            val tmp = File(dir, "$name.part")
            val ok = runCatching {
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@use false
                    tmp.outputStream().use { out -> res.body.byteStream().copyTo(out) }
                    tmp.renameTo(target)
                }
            }.getOrDefault(false)
            tmp.delete()
            if (!ok) return
        }
        d.writableDatabase.insertWithOnConflict(
            "media", null,
            ContentValues().apply { put("url", want.key); put("post_id", postId); put("file", name); put("bytes", target.length()) },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
        files[want.key] = target
    }

    /** Forgets [id] and deletes the files no other kept post uses. */
    fun remove(id: String) {
        jobs.remove(id)?.cancel()
        _kept.update { it - id }
        _saving.update { it - id }
        scope.launch(Dispatchers.IO) {
            val d = db ?: return@launch
            val dir = mediaDir ?: return@launch
            runCatching {
                d.writableDatabase.run {
                    beginTransaction()
                    try {
                        rawQuery("SELECT rowid FROM posts WHERE id = ?", arrayOf(id)).use { c ->
                            if (c.moveToFirst()) delete("posts_fts", "docid = ?", arrayOf(c.getLong(0).toString()))
                        }
                        delete("posts", "id = ?", arrayOf(id))
                        val orphans = mutableListOf<Pair<String, String>>()
                        rawQuery(
                            "SELECT url, file FROM media WHERE post_id = ? AND url NOT IN (SELECT url FROM media WHERE post_id != ?)",
                            arrayOf(id, id),
                        ).use { c -> while (c.moveToNext()) orphans += c.getString(0) to c.getString(1) }
                        delete("media", "post_id = ?", arrayOf(id))
                        setTransactionSuccessful()
                        orphans.forEach { (key, file) -> files.remove(key); File(dir, file).delete() }
                    } finally { endTransaction() }
                }
            }.onFailure { Log.w(TAG, "remove $id failed", it) }
        }
    }

    /** A page of kept posts, newest kept first. The cursor is the offset. */
    suspend fun page(cursor: String?, size: Int = 20): TimelinePage = query(null, cursor, size)

    /** Kept posts matching [typed] (every word, as a prefix), newest kept first. */
    suspend fun search(typed: String, cursor: String?, size: Int = 20): TimelinePage {
        val match = OfflineKeys.ftsQuery(typed) ?: return TimelinePage(emptyList(), null, null)
        return query(match, cursor, size)
    }

    private suspend fun query(match: String?, cursor: String?, size: Int): TimelinePage = withContext(Dispatchers.IO) {
        val d = db ?: return@withContext TimelinePage(emptyList(), null, null)
        val offset = cursor?.removePrefix(CURSOR)?.toIntOrNull() ?: 0
        val sql = if (match == null) "SELECT json FROM posts ORDER BY kept_at DESC LIMIT ? OFFSET ?"
        else "SELECT p.json FROM posts p JOIN posts_fts f ON f.docid = p.rowid WHERE posts_fts MATCH ? ORDER BY p.kept_at DESC LIMIT ? OFFSET ?"
        val args = listOfNotNull(match, size.toString(), offset.toString()).toTypedArray()
        val posts = d.readableDatabase.rawQuery(sql, args).use { c ->
            buildList { while (c.moveToNext()) runCatching { json.decodeFromString(Post.serializer(), c.getString(0)) }.getOrNull()?.let(::add) }
        }
        TimelinePage(
            items = posts.map { TimelineItem.PostItem("offline-${it.id}", it) },
            topCursor = null,
            bottomCursor = if (posts.size < size) null else CURSOR + (offset + size),
        )
    }

    /** The kept copy of post [id], if there is one. */
    suspend fun get(id: String): Post? = withContext(Dispatchers.IO) {
        db?.readableDatabase?.rawQuery("SELECT json FROM posts WHERE id = ?", arrayOf(id))?.use { c ->
            if (c.moveToFirst()) runCatching { json.decodeFromString(Post.serializer(), c.getString(0)) }.getOrNull() else null
        }
    }

    /** How many posts are kept and how many bytes their files take. */
    suspend fun usage(): Pair<Int, Long> = withContext(Dispatchers.IO) {
        val count = _kept.value.size
        val bytes = mediaDir?.listFiles()?.sumOf { it.length() } ?: 0L
        count to bytes
    }

    /** Removes every kept post of the open account. */
    suspend fun clear() = lock.withLock {
        withContext(Dispatchers.IO) {
            jobs.values.forEach { it.cancel() }; jobs.clear()
            _saving.value = emptyMap()
            db?.writableDatabase?.run { delete("posts", null, null); delete("posts_fts", null, null); delete("media", null, null) }
            mediaDir?.listFiles()?.forEach { it.delete() }
            files.clear(); _kept.value = emptySet()
        }
    }

    /** Deletes everything [accountId] kept (sign out). Closes it first if it's open. */
    suspend fun deleteAccount(accountId: String) {
        if (account == accountId) open(null)
        withContext(Dispatchers.IO) { File(root, accountId.filter { it.isLetterOrDigit() }).deleteRecursively() }
    }

    private class Db(context: Context, file: File) : SQLiteOpenHelper(context, file.absolutePath, null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE posts (id TEXT NOT NULL UNIQUE, kept_at INTEGER NOT NULL, json TEXT NOT NULL)")
            // unicode61 folds case and accents for every script; plain "simple" if this SQLite lacks it.
            try {
                db.execSQL("CREATE VIRTUAL TABLE posts_fts USING fts4(body, tokenize=unicode61)")
            } catch (_: SQLiteException) {
                db.execSQL("CREATE VIRTUAL TABLE posts_fts USING fts4(body)")
            }
            db.execSQL("CREATE TABLE media (url TEXT NOT NULL, post_id TEXT NOT NULL, file TEXT NOT NULL, bytes INTEGER NOT NULL, PRIMARY KEY (url, post_id))")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    }

    private companion object {
        const val TAG = "Offline"
        const val CURSOR = "offline:"
    }
}
