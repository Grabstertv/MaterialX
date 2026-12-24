package com.grabsterstudios.materialx.data.filters

import com.grabsterstudios.materialx.adblock.WebList
import com.grabsterstudios.materialx.adblock.web.WebFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** What a list's server answered. */
sealed interface ListAnswer {
    class Text(val text: String, val etag: String?) : ListAnswer
    data object NotModified : ListAnswer
}

/** Downloads blocklists: https all the way, no cookies, and never more than [MAX_BYTES]. */
class ListDownloader(http: OkHttpClient) {
    private val http = http.newBuilder().cache(null).followSslRedirects(false).build()

    fun get(url: String, etag: String?): ListAnswer {
        if (!url.startsWith("https://")) throw IOException("The link must start with https://")
        val req = Request.Builder().url(url).apply { if (etag != null) header("If-None-Match", etag) }.build()
        http.newCall(req).execute().use { res ->
            if (res.code == 304) return ListAnswer.NotModified
            if (!res.isSuccessful) throw IOException("The server answered ${res.code}")
            val source = res.body.source()
            if (source.request(MAX_BYTES + 1)) throw IOException("The list is too big")
            return ListAnswer.Text(source.readUtf8(), res.header("ETag"))
        }
    }

    companion object { const val MAX_BYTES = 15_000_000L }
}

/** Blocklists stored on the phone (D77). A list that fails to update keeps its last good copy. */
class BlocklistStore(
    private val dir: File,
    private val now: () -> Long = System::currentTimeMillis,
    private val download: (url: String, etag: String?) -> ListAnswer,
) {
    @Serializable
    data class Info(
        val url: String = "",
        val title: String? = null,
        val rules: Int = 0,
        val updatedAt: Long = 0,
        val etag: String? = null,
        val error: String? = null,
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val infoFile = File(dir, "lists.json")
    private val _info = MutableStateFlow(
        runCatching { json.decodeFromString(INFO, infoFile.readText()) }.getOrDefault(emptyMap()),
    )
    /** By list id. */
    val info: StateFlow<Map<String, Info>> = _info
    private val _updating = MutableStateFlow<Set<String>>(emptySet())
    val updating: StateFlow<Set<String>> = _updating
    private val lock = Mutex()

    // Ids come from imported files too: never used as a file name as they are.
    private fun file(id: String): File {
        val name = MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).take(12).joinToString("") { "%02x".format(it) }
        return File(dir, "$name.txt")
    }

    fun has(list: WebList): Boolean = _info.value[list.id]?.url == list.url && file(list.id).exists()

    /** Downloads [list] if there's something newer. Returns true when its rules changed. */
    suspend fun update(list: WebList): Boolean = lock.withLock {
        _updating.update { it + list.id }
        try {
            withContext(Dispatchers.IO) {
                val old = _info.value[list.id]?.takeIf { has(list) }
                try {
                    fetch(list, old)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    set(list.id, (old ?: Info(list.url)).copy(error = reason(e)))
                    false
                }
            }
        } finally {
            _updating.update { it - list.id }
        }
    }

    private fun fetch(list: WebList, old: Info?): Boolean = when (val a = download(list.url, old?.etag)) {
        ListAnswer.NotModified -> {
            set(list.id, (old ?: throw IOException("The server sent nothing")).copy(updatedAt = now(), error = null))
            false
        }
        is ListAnswer.Text -> {
            val count = WebFilter.countRules(a.text)
            if (count == 0 || a.text.trimStart().startsWith("<")) throw IOException("There are no blocking rules at this link")
            dir.mkdirs()
            val tmp = File(dir, "download.tmp")
            tmp.writeText(a.text)
            val target = file(list.id)
            if (!tmp.renameTo(target)) {
                target.delete()
                if (!tmp.renameTo(target)) throw IOException("Couldn't save the list")
            }
            set(list.id, Info(list.url, WebFilter.title(a.text), count, now(), a.etag))
            true
        }
    }

    private fun reason(e: Exception): String = when (e) {
        is java.net.UnknownHostException, is java.net.SocketTimeoutException, is java.net.ConnectException -> "Couldn't connect"
        is IOException -> e.message ?: "Couldn't download"
        else -> "This link doesn't work"
    }

    fun remove(id: String) {
        file(id).delete()
        _info.update { it - id }
        saveInfo()
    }

    /** Drops what's stored for lists that are no longer in the settings. */
    fun keepOnly(ids: Set<String>) = _info.value.keys.filter { it !in ids }.forEach(::remove)

    private fun set(id: String, i: Info) {
        _info.update { it + (id to i) }
        saveInfo()
    }

    private fun saveInfo() {
        synchronized(infoFile) {
            runCatching { dir.mkdirs(); infoFile.writeText(json.encodeToString(INFO, _info.value)) }
        }
    }

    /** Everything the lists in [on] say, ready to use. */
    suspend fun load(on: List<WebList>): WebFilter = withContext(Dispatchers.IO) {
        WebFilter.parse(on.filter(::has).mapNotNull { l -> runCatching { file(l.id).readText() }.getOrNull() })
    }

    private companion object {
        val INFO = MapSerializer(String.serializer(), Info.serializer())
    }
}
