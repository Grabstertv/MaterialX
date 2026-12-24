package com.grabsterstudios.materialx.data.filters

import com.grabsterstudios.materialx.adblock.FilterHit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** How much was blocked, kept on the phone only. */
@Serializable
data class BlockCounts(
    val ads: Long = 0,
    val filtered: Long = 0,
    val web: Long = 0,
    /** Rule id → how many posts it caught. */
    val byRule: Map<String, Long> = emptyMap(),
    /** When counting started (epoch ms). */
    val since: Long = 0,
) {
    val total: Long get() = ads + filtered + web
}

/** Counts what's blocked. The same post counts once per app session, however often a feed reloads. */
class BlockStats(
    private val file: File,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _counts = MutableStateFlow(
        runCatching { json.decodeFromString<BlockCounts>(file.readText()) }.getOrNull() ?: BlockCounts(since = now()),
    )
    val counts: StateFlow<BlockCounts> = _counts
    private val seen = HashSet<String>()
    private var saving: Job? = null

    fun add(hits: List<FilterHit>) {
        if (hits.isEmpty()) return
        val fresh = synchronized(seen) {
            if (seen.size > MAX_SEEN) seen.clear()
            hits.filter { seen.add("${it.ruleId}|${it.key}") }
        }
        if (fresh.isEmpty()) return
        val (ads, ruled) = fresh.partition { it.ruleId == null }
        _counts.update { c ->
            val by = c.byRule.toMutableMap()
            ruled.forEach { h -> h.ruleId?.let { by[it] = (by[it] ?: 0L) + 1 } }
            c.copy(ads = c.ads + ads.size, filtered = c.filtered + ruled.size, byRule = by)
        }
        save()
    }

    fun webBlocked() {
        _counts.update { it.copy(web = it.web + 1) }
        save()
    }

    fun reset() {
        _counts.value = BlockCounts(since = now())
        save()
    }

    /** Written a little later, so a page full of blocked requests is one write. */
    @Synchronized
    private fun save() {
        if (saving?.isActive == true) return
        saving = scope.launch(Dispatchers.IO) {
            delay(SAVE_AFTER_MS)
            synchronized(this@BlockStats) { saving = null }
            write()
        }
    }

    private fun write() {
        synchronized(file) {
            runCatching {
                val tmp = File(file.path + ".tmp")
                tmp.writeText(json.encodeToString(BlockCounts.serializer(), _counts.value))
                if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
            }
        }
    }

    private companion object {
        const val SAVE_AFTER_MS = 2_000L
        const val MAX_SEEN = 20_000
    }
}
