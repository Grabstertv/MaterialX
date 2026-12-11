package com.grabsterstudios.materialx

import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.stateIn
import android.app.Application
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.grabsterstudios.materialx.data.AccountStore
import com.grabsterstudios.materialx.data.FileWebConfigStore
import com.grabsterstudios.materialx.data.SettingsRepository
import com.grabsterstudios.materialx.network.WebConfigDiscovery
import com.grabsterstudios.materialx.network.XApiClient
import com.grabsterstudios.materialx.network.XRepository
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** Manual dependency graph (no codegen, see DECISIONS.md D9). */
class AppContainer(app: Application) {
    val http: OkHttpClient = OkHttpClient.Builder()
        .cache(Cache(File(app.cacheDir, "http"), 50L * 1024 * 1024))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Recent calls, responses and the last crash, for problem reports (memory only). */
    val diagnostics = com.grabsterstudios.materialx.data.Diagnostics(app.filesDir)

    val settings = SettingsRepository(app)
    val accounts = AccountStore(app)
    val api = XApiClient(
        http = http,
        discovery = WebConfigDiscovery(http),
        configStore = FileWebConfigStore(app),
        sessionStore = accounts,
        logger = { if (com.grabsterstudios.materialx.BuildConfig.DEBUG) android.util.Log.d("XApi", it) },
        onCall = { diagnostics.record(it) },
    )
    val repo = XRepository(api)
    val downloads by lazy { com.grabsterstudios.materialx.data.MediaDownloader(app, http, appScope) }
    val videos by lazy { com.grabsterstudios.materialx.data.VideoPlayers(app, http) }

    /** Lives as long as the process: optimistic writes must finish even if the screen closes. */
    val appScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate)
    val interactions = com.grabsterstudios.materialx.data.PostInteractions(repo, appScope)

    /** Undo send, in seconds (Composer settings). */
    val undoSendSeconds: kotlinx.coroutines.flow.StateFlow<Int> =
        settings.undoSendSeconds.stateIn(appScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, 5)

    /** Drafts kept on the phone (D61); any left mid-send by a closed app become failed ones. */
    val drafts = com.grabsterstudios.materialx.data.drafts.DraftStore(java.io.File(app.filesDir, "drafts")).also { it.recoverInterrupted() }

    /** Sends posts, replies, quotes and threads in the background, with undo and progress. */
    val sender: com.grabsterstudios.materialx.data.send.Sender by lazy {
        com.grabsterstudios.materialx.data.send.Sender(
            drafts,
            com.grabsterstudios.materialx.data.send.XPoster(app, repo) {
                viewer.value?.verification?.let { it != com.grabsterstudios.materialx.model.Verification.None } == true
            },
            appScope,
            undoMs = { undoSendSeconds.value * 1000L },
        )
    }

    /** Privacy switches, kept hot so link handling can read them synchronously. */
    val privacy: kotlinx.coroutines.flow.StateFlow<com.grabsterstudios.materialx.data.PrivacySettings> =
        settings.privacy.stateIn(appScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, com.grabsterstudios.materialx.data.PrivacySettings())

    /** "Shorten long posts" (Show more), kept hot for list rendering. */
    val shortenLongPosts: kotlinx.coroutines.flow.StateFlow<Boolean> =
        settings.shortenLongPosts.stateIn(appScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, true)

    /** Feed display switches, kept hot for list rendering. */
    val autoplayGifs: kotlinx.coroutines.flow.StateFlow<Boolean> =
        settings.autoplayGifs.stateIn(appScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, true)
    val mediaCarousel: kotlinx.coroutines.flow.StateFlow<Boolean> =
        settings.mediaCarousel.stateIn(appScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, true)
    val mediaActual: kotlinx.coroutines.flow.StateFlow<Boolean> =
        settings.mediaActual.stateIn(appScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, false)

    /** Motion blur on fast scrolls (D57). */
    val motionBlur: kotlinx.coroutines.flow.StateFlow<Boolean> =
        settings.motionBlur.stateIn(appScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, false)

    /** Picture-in-picture for a playing video when leaving the app (D57). */
    val videoPip: kotlinx.coroutines.flow.StateFlow<Boolean> =
        settings.videoPip.stateIn(appScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, false)
    val embedHost: kotlinx.coroutines.flow.StateFlow<String> =
        settings.embedHost.stateIn(appScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, com.grabsterstudios.materialx.network.EmbedLinks.DEFAULT_HOST)

    /** Zero Slop settings, kept hot for list rendering. */
    val zeroSlopSettings: kotlinx.coroutines.flow.StateFlow<com.grabsterstudios.materialx.data.ZeroSlopSettings> =
        settings.zeroSlop.stateIn(appScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, com.grabsterstudios.materialx.data.ZeroSlopSettings())

    /** The Zero Slop community registry (labels, votes); idle unless turned on. */
    val zeroSlop = com.grabsterstudios.materialx.data.ZeroSlopRegistry(http, app.filesDir, appScope, zeroSlopSettings)

    /** [url] without tracking parameters, if the user has link cleaning on (the default). */
    fun cleanLink(url: String): String =
        if (privacy.value.cleanLinks) com.grabsterstudios.materialx.network.LinkCleaner.clean(url) else url

    /** True while any of the app's screens is visible (no system notifications then; feeds poll). */
    val foreground = kotlinx.coroutines.flow.MutableStateFlow(false)

    /** Live numbers for the posts on screen, pushed by X while the app is in use (D48). */
    val liveCounts by lazy {
        com.grabsterstudios.materialx.data.LiveCounts(com.grabsterstudios.materialx.network.LivePipeline(api), interactions, foreground, appScope)
    }

    /** Notifications marked unread in the app (MaterialX only), kept hot for the list and the badge. */
    val localUnread: kotlinx.coroutines.flow.StateFlow<Set<String>> =
        settings.localUnread.stateIn(appScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, emptySet())

    /** Unread X notifications (the Notifications tab badge), from the badge count endpoint. */
    val unreadNotifications = kotlinx.coroutines.flow.MutableStateFlow(0)

    /** Posts deleted this session: hidden everywhere at once. */
    val deletedPosts = kotlinx.coroutines.flow.MutableStateFlow<Set<String>>(emptySet())

    /** Posts published from the app, so an open thread can refresh to show a new reply. */
    val createdPosts = kotlinx.coroutines.flow.MutableSharedFlow<Pair<com.grabsterstudios.materialx.model.Post?, String?>>(extraBufferCapacity = 8)

    /** Places to open from outside the app (a tapped system notification). */
    val deepLinks = kotlinx.coroutines.flow.MutableSharedFlow<androidx.navigation3.runtime.NavKey>(replay = 1, extraBufferCapacity = 4)

    /** Bumped after the user edits their profile, so open profile screens reload. */
    val profileEdits = kotlinx.coroutines.flow.MutableStateFlow(0)

    /** The signed-in account, loaded once per session. */
    val viewer = kotlinx.coroutines.flow.MutableStateFlow<com.grabsterstudios.materialx.model.User?>(null)

    /** Makes [id] the active account: API session, WebView cookies, and per-account state. */
    suspend fun switchAccount(id: String) {
        val target = accounts.state.value.accounts.firstOrNull { it.id == id } ?: return
        interactions.reset()
        liveCounts.reset()
        viewer.value = null
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { com.grabsterstudios.materialx.ui.web.WebViewCache.clear() }
        api.setSession(target.session)
        com.grabsterstudios.materialx.ui.login.syncWebCookies(target.session)
    }

    /** Signs the active account out. Returns true if another account took its place. */
    suspend fun signOutActive(): Boolean {
        interactions.reset()
        liveCounts.reset()
        viewer.value = null
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { com.grabsterstudios.materialx.ui.web.WebViewCache.clear() }
        api.setSession(null)
        val next = accounts.state.value.active ?: run { com.grabsterstudios.materialx.ui.login.clearWebCookies(); return false }
        switchAccount(next.id)
        return true
    }
}

/** Lets any composable reach the graph without threading it through every call. */
val LocalAppContainer = androidx.compose.runtime.staticCompositionLocalOf<AppContainer> { error("No AppContainer") }

/** The WebView's UA without the "; wv" / "Version/4.0" markers = a normal Chrome UA of the same version. */
private fun android.content.Context.chromeUserAgent(): String =
    runCatching { android.webkit.WebSettings.getDefaultUserAgent(this) }.getOrNull()
        ?.replace("; wv", "")
        ?.replace(Regex("""Version/\d+(\.\d+)* """), "")
        ?: WebConfigDiscovery.USER_AGENT

class MaterialXApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        WebConfigDiscovery.USER_AGENT = chromeUserAgent()
        container = AppContainer(this)
        // The last crash is kept for the next problem report (the person decides whether to send it).
        container.diagnostics.installCrashHandler { "screen=" + com.grabsterstudios.materialx.ui.report.CurrentScreen.route }
        com.grabsterstudios.materialx.data.XNotifications.createChannels(this)
        // Started activities, counted: the app is "in use" while at least one is on screen.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(a: android.app.Activity) { started++; container.foreground.value = true }
            override fun onActivityStopped(a: android.app.Activity) { started = (started - 1).coerceAtLeast(0); container.foreground.value = started > 0 }
            override fun onActivityCreated(a: android.app.Activity, b: android.os.Bundle?) {}
            override fun onActivityResumed(a: android.app.Activity) {}
            override fun onActivityPaused(a: android.app.Activity) {}
            override fun onActivitySaveInstanceState(a: android.app.Activity, b: android.os.Bundle) {}
            override fun onActivityDestroyed(a: android.app.Activity) {}
        })
        // The background check follows the setting (on by default).
        container.appScope.launch {
            container.settings.pushNotifications.collect { com.grabsterstudios.materialx.data.XNotifications.schedule(this@MaterialXApp, it) }
        }
    }

    /** Gives memory back when Android asks: decoded images first (they reload from disk cache). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        when {
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> SingletonImageLoader.get(this).memoryCache?.clear()
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ->
                SingletonImageLoader.get(this).memoryCache?.let { it.trimToSize(it.maxSize / 2) }
        }
    }

    override fun newImageLoader(context: coil3.PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { container.http }))
                // A frame from local videos, for the composer's attachment previews.
                add(coil3.video.VideoFrameDecoder.Factory())
            }
            .build()
}
