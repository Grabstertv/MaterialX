package com.grabsterstudios.materialx.data.filters

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.grabsterstudios.materialx.MaterialXApp
import com.grabsterstudios.materialx.adblock.FilterSettings
import com.grabsterstudios.materialx.adblock.WebList
import com.grabsterstudios.materialx.adblock.web.WebFilter
import com.grabsterstudios.materialx.adblock.web.WebType
import com.grabsterstudios.materialx.data.SettingsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** The user's filters while the app runs: rules, counts, posts shown anyway, and the web blocklists (D76, D77). */
class Filters(
    private val context: Context,
    private val settings: SettingsRepository,
    http: OkHttpClient,
    private val scope: CoroutineScope,
    /** Called on the main thread after the web lists in use changed (kept pages are out of date then). */
    private val onWebListsChanged: () -> Unit,
) {
    val state: StateFlow<FilterSettings> = settings.filters.stateIn(scope, SharingStarted.Eagerly, FilterSettings())
    val stats = BlockStats(File(context.filesDir, "blocked.json"), scope)
    val lists: BlocklistStore = ListDownloader(http).let { d -> BlocklistStore(File(context.filesDir, "blocklists"), download = d::get) }

    /** Collapsed posts opened with "Show", for as long as the app runs. */
    private val _revealed = MutableStateFlow<Set<String>>(emptySet())
    val revealed: StateFlow<Set<String>> = _revealed
    fun reveal(postId: String) = _revealed.update { it + postId }

    suspend fun update(transform: (FilterSettings) -> FilterSettings) = settings.updateFilters(transform)

    // --- Web blocklists ---

    /** Loaded when a web page first needs it: parsed lists take a few MB of memory. */
    @Volatile private var web: CompletableDeferred<WebFilter>? = null
    @Volatile private var enabled: List<WebList> = emptyList()

    init {
        scope.launch {
            settings.filters.map { it.webLists }.distinctUntilChanged().collect { all ->
                lists.keepOnly(all.mapTo(HashSet()) { it.id })
                val on = all.filter { it.enabled }
                if (on == enabled && on.isNotEmpty()) return@collect
                val nothingNew = enabled.isEmpty() && on.isEmpty()
                enabled = on
                web = null
                schedule(on.isNotEmpty())
                if (!nothingNew) onWebListsChanged()
                // Turned on (or its link changed) and not here yet: fetch it now.
                val missing = on.filterNot(lists::has)
                if (missing.isNotEmpty()) scope.launch { refresh(missing) }
            }
        }
    }

    /** Checks [which] for updates (all the lists in use by default). */
    suspend fun refresh(which: List<WebList> = enabled) {
        var changed = false
        for (l in which) if (lists.update(l)) changed = true
        if (changed) withContext(Dispatchers.Main) { web = null; onWebListsChanged() }
    }

    /** Starts loading the lists in use, so they're ready for a page about to open. */
    @Synchronized
    fun prepareWeb(): CompletableDeferred<WebFilter>? {
        val on = enabled
        if (on.isEmpty()) return null
        web?.let { return it }
        val d = CompletableDeferred<WebFilter>()
        web = d
        scope.launch(Dispatchers.Default) { d.complete(runCatching { lists.load(on) }.getOrDefault(WebFilter.EMPTY)) }
        return d
    }

    /** CSS selectors the lists hide on X's pages. */
    suspend fun hideSelectors(): List<String> = prepareWeb()?.await()?.hide.orEmpty()

    /** Called by the WebView on its own thread, for every request a page makes. */
    fun blocksWeb(url: String, pageHost: String, accept: String?): Boolean {
        val loading = prepareWeb() ?: return false
        // A page's first requests may come while the lists still load: wait a moment, but never stall it.
        val filter = runBlocking { if (loading.isCompleted) loading.await() else withTimeoutOrNull(FIRST_WAIT_MS) { loading.await() } }
        return filter?.blocks(url, pageHost, WebType.guess(url, accept)) == true
    }

    /** Gives the lists' memory back; they load again when a page needs them. */
    fun trim() { web = null }

    private fun schedule(on: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!on) { wm.cancelUniqueWork(WORK); return }
        val request = PeriodicWorkRequestBuilder<BlocklistWorker>(7, TimeUnit.DAYS)
            .setInitialDelay(7, TimeUnit.DAYS) // turning a list on downloads it right away
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).setRequiresBatteryNotLow(true).build())
            .build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private companion object {
        const val WORK = "blocklists"
        const val FIRST_WAIT_MS = 1_500L
    }
}

/** Weekly, on Wi-Fi: newer versions of the lists that are on. */
class BlocklistWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as MaterialXApp).container
        container.filters.refresh(container.settings.filters.first().webLists.filter { it.enabled })
        return Result.success()
    }
}
