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
import android.app.Activity
import android.content.ComponentCallbacks2
import android.os.Bundle
import android.util.Log
import android.webkit.WebSettings
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavKey
import com.grabsterstudios.materialx.data.Diagnostics
import com.grabsterstudios.materialx.data.LiveCounts
import com.grabsterstudios.materialx.data.MediaDownloader
import com.grabsterstudios.materialx.data.PostInteractions
import com.grabsterstudios.materialx.data.PrivacySettings
import com.grabsterstudios.materialx.data.VideoPlayers
import com.grabsterstudios.materialx.data.XNotifications
import com.grabsterstudios.materialx.data.ZeroSlopRegistry
import com.grabsterstudios.materialx.data.ZeroSlopSettings
import com.grabsterstudios.materialx.data.drafts.DraftStore
import com.grabsterstudios.materialx.data.send.PhoneScheduler
import com.grabsterstudios.materialx.data.send.Poster
import com.grabsterstudios.materialx.data.send.Sender
import com.grabsterstudios.materialx.data.send.XPoster
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.model.Verification
import com.grabsterstudios.materialx.network.EmbedLinks
import com.grabsterstudios.materialx.network.LinkCleaner
import com.grabsterstudios.materialx.network.LivePipeline
import com.grabsterstudios.materialx.ui.common.BackgroundAccessReason
import com.grabsterstudios.materialx.ui.login.clearWebCookies
import com.grabsterstudios.materialx.ui.login.syncWebCookies
import com.grabsterstudios.materialx.ui.report.CurrentScreen
import com.grabsterstudios.materialx.ui.web.WebViewCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** Manual dependency graph (no codegen, see DECISIONS.md D9). */
class AppContainer(app: Application) {
    val http: OkHttpClient = OkHttpClient.Builder()
        .cache(Cache(File(app.cacheDir, "http"), 50L * 1024 * 1024))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Recent calls, responses and the last crash, for problem reports (memory only). */
    val diagnostics = Diagnostics(app.filesDir)

    val settings = SettingsRepository(app)
    val accounts = AccountStore(app)
    val api = XApiClient(
        http = http,
        discovery = WebConfigDiscovery(http),
        configStore = FileWebConfigStore(app),
        sessionStore = accounts,
        logger = { if (BuildConfig.DEBUG) Log.d("XApi", it) },
        onCall = { diagnostics.record(it) },
    )
    val repo = XRepository(api)
    val downloads by lazy { MediaDownloader(app, http, appScope) }
    val videos by lazy { VideoPlayers(app, http) }

    /** Lives as long as the process: optimistic writes must finish even if the screen closes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val interactions = PostInteractions(repo, appScope)

    /** Undo send, in seconds (Composer settings). */
    val undoSendSeconds: StateFlow<Int> =
        settings.undoSendSeconds.stateIn(appScope, SharingStarted.Eagerly, 5)

    /** Drafts kept on the phone (D61); any left mid-send by a closed app become failed ones. */
    val drafts = DraftStore(File(app.filesDir, "drafts")).also { it.recoverInterrupted() }

    /** Posts saved to start from again (D62): drafts of their own, in another folder. */
    val templates = DraftStore(File(app.filesDir, "templates"))

    /** Set to ask for notifications + no battery limits together (D63); the shell shows the dialog. */
    val backgroundAccessAsk = MutableStateFlow<BackgroundAccessReason?>(null)

    /** Posts the phone holds until their time (what X's own scheduler won't take, D62). */
    val phoneScheduler by lazy { PhoneScheduler(app, drafts) }

    /** Sends posts, replies, quotes and threads in the background, with undo and progress. */
    val sender: Sender by lazy {
        Sender(
            drafts,
            XPoster(app, repo) {
                viewer.value?.verification?.let { it != Verification.None } == true
            },
            appScope,
            undoMs = { undoSendSeconds.value * 1000L },
            posterFor = { id -> posterFor(app, id) },
        )
    }

    /**
     * A poster for the signed-in account [id] when it isn't the active one (a held post going out
     * from the account that wrote it); null for the active account. Formatting is left out: its
     * Premium status isn't known without loading it.
     */
    private suspend fun posterFor(app: Application, id: String): Poster? {
        accounts.load() // makes sure the accounts are read in (a worker may run before anything else)
        if (accounts.state.value.activeId == id) return null
        if (accounts.state.value.accounts.none { it.id == id }) throw IllegalStateException("That account is no longer signed in")
        val client = XApiClient(
            http = http,
            discovery = WebConfigDiscovery(http),
            configStore = FileWebConfigStore(app),
            sessionStore = accounts.sessionStoreFor(id),
        )
        return XPoster(app, XRepository(client)) { false }
    }

    /** Privacy switches, kept hot so link handling can read them synchronously. */
    val privacy: StateFlow<PrivacySettings> =
        settings.privacy.stateIn(appScope, SharingStarted.Eagerly, PrivacySettings())

    /** "Shorten long posts" (Show more), kept hot for list rendering. */
    val shortenLongPosts: StateFlow<Boolean> =
        settings.shortenLongPosts.stateIn(appScope, SharingStarted.Eagerly, true)

    /** Feed display switches, kept hot for list rendering. */
    val autoplayGifs: StateFlow<Boolean> =
        settings.autoplayGifs.stateIn(appScope, SharingStarted.Eagerly, true)
    val mediaCarousel: StateFlow<Boolean> =
        settings.mediaCarousel.stateIn(appScope, SharingStarted.Eagerly, true)
    val mediaActual: StateFlow<Boolean> =
        settings.mediaActual.stateIn(appScope, SharingStarted.Eagerly, false)

    /** Motion blur on fast scrolls (D57). */
    val motionBlur: StateFlow<Boolean> =
        settings.motionBlur.stateIn(appScope, SharingStarted.Eagerly, false)

    /** Picture-in-picture for a playing video when leaving the app (D57). */
    val videoPip: StateFlow<Boolean> =
        settings.videoPip.stateIn(appScope, SharingStarted.Eagerly, false)
    val embedHost: StateFlow<String> =
        settings.embedHost.stateIn(appScope, SharingStarted.Eagerly, EmbedLinks.DEFAULT_HOST)

    /** Zero Slop settings, kept hot for list rendering. */
    val zeroSlopSettings: StateFlow<ZeroSlopSettings> =
        settings.zeroSlop.stateIn(appScope, SharingStarted.Eagerly, ZeroSlopSettings())

    /** The Zero Slop community registry (labels, votes); idle unless turned on. */
    val zeroSlop = ZeroSlopRegistry(http, app.filesDir, appScope, zeroSlopSettings)

    /** [url] without tracking parameters, if the user has link cleaning on (the default). */
    fun cleanLink(url: String): String =
        if (privacy.value.cleanLinks) LinkCleaner.clean(url) else url

    /** True while any of the app's screens is visible (no system notifications then; feeds poll). */
    val foreground = MutableStateFlow(false)

    /** Live numbers for the posts on screen, pushed by X while the app is in use (D48). */
    val liveCounts by lazy {
        LiveCounts(LivePipeline(api), interactions, foreground, appScope)
    }

    /** Notifications marked unread in the app (MaterialX only), kept hot for the list and the badge. */
    val localUnread: StateFlow<Set<String>> =
        settings.localUnread.stateIn(appScope, SharingStarted.Eagerly, emptySet())

    /** Unread X notifications (the Notifications tab badge), from the badge count endpoint. */
    val unreadNotifications = MutableStateFlow(0)

    /** Posts deleted this session: hidden everywhere at once. */
    val deletedPosts = MutableStateFlow<Set<String>>(emptySet())

    /** Posts published from the app, so an open thread can refresh to show a new reply. */
    val createdPosts = MutableSharedFlow<Pair<com.grabsterstudios.materialx.model.Post?, String?>>(extraBufferCapacity = 8)

    /** Places to open from outside the app (a tapped system notification). */
    val deepLinks = MutableSharedFlow<NavKey>(replay = 1, extraBufferCapacity = 4)

    /** Bumped after the user edits their profile, so open profile screens reload. */
    val profileEdits = MutableStateFlow(0)

    /** The signed-in account, loaded once per session. */
    val viewer = MutableStateFlow<User?>(null)

    /** Makes [id] the active account: API session, WebView cookies, and per-account state. */
    suspend fun switchAccount(id: String) {
        val target = accounts.state.value.accounts.firstOrNull { it.id == id } ?: return
        interactions.reset()
        liveCounts.reset()
        viewer.value = null
        withContext(Dispatchers.Main) { WebViewCache.clear() }
        api.setSession(target.session)
        syncWebCookies(target.session)
    }

    /** Signs the active account out. Returns true if another account took its place. */
    suspend fun signOutActive(): Boolean {
        interactions.reset()
        liveCounts.reset()
        viewer.value = null
        withContext(Dispatchers.Main) { WebViewCache.clear() }
        api.setSession(null)
        val next = accounts.state.value.active ?: run { clearWebCookies(); return false }
        switchAccount(next.id)
        return true
    }
}

/** Lets any composable reach the graph without threading it through every call. */
val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("No AppContainer") }

/** The WebView's UA without the "; wv" / "Version/4.0" markers = a normal Chrome UA of the same version. */
private fun android.content.Context.chromeUserAgent(): String =
    runCatching { WebSettings.getDefaultUserAgent(this) }.getOrNull()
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
        container.diagnostics.installCrashHandler { "screen=" + CurrentScreen.route }
        XNotifications.createChannels(this)
        PhoneScheduler.createChannel(this)
        // Alarms don't survive a force stop or an update; the held posts' work does. Re-arm both.
        container.phoneScheduler.rearmAll()
        // Started activities, counted: the app is "in use" while at least one is on screen.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(a: Activity) { started++; container.foreground.value = true }
            override fun onActivityStopped(a: Activity) { started = (started - 1).coerceAtLeast(0); container.foreground.value = started > 0 }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
        // The background check follows the setting (on by default).
        container.appScope.launch {
            container.settings.pushNotifications.collect { XNotifications.schedule(this@MaterialXApp, it) }
        }
    }

    /** Gives memory back when Android asks: decoded images first (they reload from disk cache). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> SingletonImageLoader.get(this).memoryCache?.clear()
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ->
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
