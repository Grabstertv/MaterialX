package com.grabsterstudios.materialx

import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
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
import com.grabsterstudios.materialx.network.EmbedLinks
import com.grabsterstudios.materialx.network.LinkCleaner
import com.grabsterstudios.materialx.network.LivePipeline
import com.grabsterstudios.materialx.network.SessionStore
import com.grabsterstudios.materialx.network.XSession
import com.grabsterstudios.materialx.ui.common.BackgroundAccessReason
import com.grabsterstudios.materialx.ui.compose.asUser
import com.grabsterstudios.materialx.ui.login.clearWebCookies
import com.grabsterstudios.materialx.ui.login.syncWebCookies
import com.grabsterstudios.materialx.ui.report.CurrentScreen
import com.grabsterstudios.materialx.ui.web.WebViewCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** Manual dependency graph (no codegen, see DECISIONS.md D9). */
class AppContainer(private val app: Application) {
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
    val videos by lazy { VideoPlayers(app, http) { offline.localVideo(it) } }

    /** Lives as long as the process: optimistic writes must finish even if the screen closes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val interactions = PostInteractions(com.grabsterstudios.materialx.data.RepoWrites(repo), appScope)

    /** Bookmarks kept on the phone, per account (D70); opened for whichever account is active. */
    val offline = com.grabsterstudios.materialx.data.offline.OfflineStore(app, http, appScope) {
        app.resources.displayMetrics.let { it.widthPixels to it.heightPixels }
    }.also { store ->
        appScope.launch {
            accounts.load()
            accounts.state.map { it.active?.id }.distinctUntilChanged().collect { store.open(it) }
        }
    }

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
            appScope,
            undoMs = { undoSendSeconds.value * 1000L },
            activeAccount = { accounts.state.value.active?.id },
            posterFor = { id -> posterFor(app, id) },
        )
    }

    /**
     * A poster that writes as the signed-in account [id] and stays with it, also when another
     * account becomes active before it's done (D88).
     */
    private suspend fun posterFor(app: Application, id: String): Poster {
        accounts.load() // makes sure the accounts are read in (a worker may run before anything else)
        if (accounts.state.value.accounts.none { it.id == id }) throw IllegalStateException("The account it was for is signed out")
        return XPoster(app, repoFor(id)) { accountUser(id)?.isPremium == true }
    }

    /** X as the signed-in account [id], whichever one is active. */
    fun repoFor(id: String) = XRepository(clientFor(id))

    private val accountUsers = java.util.concurrent.ConcurrentHashMap<String, User>()

    /** Signed-in account [id]'s own profile (its Premium status, mostly), asked for once; null if X can't say. */
    suspend fun accountUser(id: String): User? =
        viewer.value?.takeIf { it.id == id } ?: accountUsers[id]
            ?: runCatching { repoFor(id).viewer() }.getOrNull()?.also { accountUsers[id] = it }

    /** Signed-in account [id] as far as it's known right now, without asking X. */
    fun knownUser(id: String?): User? =
        viewer.value?.takeIf { it.id == id } ?: id?.let { accountUsers[it] }
            ?: accounts.state.value.accounts.firstOrNull { it.id == id }?.asUser()

    /** " from @name" when [accountId] isn't the account on screen, so a post never goes out from another one unnoticed. */
    fun fromOther(accountId: String?): String {
        if (accountId == null || accountId == accounts.state.value.active?.id) return ""
        return accounts.state.value.accounts.firstOrNull { it.id == accountId }?.handle?.let { " from @$it" }.orEmpty()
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

    /** Trends and who to follow beside Home on the unfolded screen (D80). */
    val sideColumn: StateFlow<Boolean> = settings.sideColumn.stateIn(appScope, SharingStarted.Eagerly, com.grabsterstudios.materialx.data.sideColumnShown(null))
    val photoQuality: StateFlow<com.grabsterstudios.materialx.model.PhotoQuality> =
        settings.photoQuality.stateIn(appScope, SharingStarted.Eagerly, com.grabsterstudios.materialx.model.PhotoQuality.Auto)

    /** On mobile data (or anything else that counts it). */
    val metered: StateFlow<Boolean> = com.grabsterstudios.materialx.data.meteredNetwork(app)

    /** Photos load small right now (D78). */
    val photoSaver: Boolean get() = com.grabsterstudios.materialx.data.PhotoSizes.saver(photoQuality.value, metered.value)

    /** Motion blur on fast scrolls (D57). */
    val motionBlur: StateFlow<Boolean> =
        settings.motionBlur.stateIn(appScope, SharingStarted.Eagerly, false)

    /** Picture-in-picture for a playing video when leaving the app (D57). */
    val videoPip: StateFlow<Boolean> =
        settings.videoPip.stateIn(appScope, SharingStarted.Eagerly, false)
    val embedHost: StateFlow<String> =
        settings.embedHost.stateIn(appScope, SharingStarted.Eagerly, EmbedLinks.DEFAULT_HOST)

    /** Your own filters, what they blocked, and the web blocklists (D76, D77). */
    val filters = com.grabsterstudios.materialx.data.filters.Filters(app, settings, http, appScope, onWebListsChanged = { WebViewCache.clear() })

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

    /** Which notifications are read, and how many aren't (the number on the tab). */
    val notificationReads = com.grabsterstudios.materialx.data.NotificationReads(
        object : com.grabsterstudios.materialx.data.ReadSource {
            override suspend fun count() = repo.badgeCounts().notifications
            override suspend fun newest(): Pair<List<com.grabsterstudios.materialx.model.TimelineItem>, String?> {
                val page = repo.notifications()
                val shown = com.grabsterstudios.materialx.adblock.TimelineFilter(settings.filters.first()).filter(page.items)
                return shown.items to page.topCursor
            }
            override suspend fun seenOnX(cursor: String) = repo.markNotificationsSeen(cursor)
            override suspend fun saveRead(keys: Set<String>, keep: Set<String>) = settings.addReadNotifications(keys, keep)
            override suspend fun clearLocal() = settings.clearLocalUnread()
        },
        appScope, unreadNotifications,
        settings.readNotifications.stateIn(appScope, SharingStarted.Eagerly, emptySet()), localUnread,
    )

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

    /** Pinning and highlighting your own posts. */
    val ownPosts = com.grabsterstudios.materialx.data.OwnPosts(repo, appScope, viewer)

    /** Your latest searches (per account, on this phone). */
    val recentSearches = com.grabsterstudios.materialx.data.RecentSearches(
        settings, appScope, accounts.state.map { it.active?.id }.distinctUntilChanged(), { accounts.state.value.active?.id },
    )

    /** Posts you've seen in Home that X hasn't been told about yet (D86). */
    private val seenPosts = com.grabsterstudios.materialx.data.SeenPosts(File(app.noBackupFilesDir, "seen"), appScope)

    fun sawInHome(ids: List<String>) { accounts.state.value.active?.id?.let { seenPosts.saw(it, ids) } }

    /** A page of Home's For you or Following, telling X what you've seen since the last one, as x.com does. */
    suspend fun homePage(feed: XRepository.HomeFeed, cursor: String?, ask: XRepository.HomeAsk): com.grabsterstudios.materialx.model.TimelinePage {
        val account = accounts.state.value.active?.id ?: return repo.home(feed, cursor, ask)
        val seen = seenPosts.waiting(account, feed)
        val page = repo.home(feed, cursor, ask, seen)
        seenPosts.told(account, feed, seen)
        api.note("home $feed $ask: told X about ${seen.size} seen posts, got ${page.items.size}${if (page.startsOver) ", starts over" else ""}")
        return page
    }

    /** Lists pinned to Home, and list edits (D66). */
    val lists = com.grabsterstudios.materialx.data.ListsState(repo, appScope, viewer)

    /** Translates posts in other languages, in place (D67). */
    val translator = com.grabsterstudios.materialx.data.Translator(repo, appScope, settings)

    /** Posts taken out of feeds: Not interested, Remove from folder. */
    val dismissals = com.grabsterstudios.materialx.data.Dismissals(repo, appScope)

    /** The Space playing, if any (D72): page, mini-player and media notification. */
    val spaces by lazy { com.grabsterstudios.materialx.data.spaces.SpacePlayer(app, http, repo, appScope) }

    /** Bookmark folders (Premium). */
    val bookmarkFolders = com.grabsterstudios.materialx.data.BookmarkFoldersState(repo, appScope, viewer)

    /** Makes [id] the active account: API session, WebView cookies, and per-account state. */
    suspend fun switchAccount(id: String) {
        val target = accounts.state.value.accounts.firstOrNull { it.id == id } ?: return
        sender.forgetSent()
        spaces.stop()
        interactions.reset()
        liveCounts.reset()
        lists.reset()
        dismissals.reset()
        ownPosts.reset()
        notificationReads.reset()
        viewer.value = null
        withContext(Dispatchers.Main) { WebViewCache.clear() }
        api.setSession(target.session)
        syncWebCookies(target.session)
    }

    /**
     * Signs account [id] out (D71): ends its session on X (best effort; it goes from the phone
     * either way), turns its held posts back into drafts, deletes its offline posts and, for the
     * active account, its notification state. Returns true while an account is still signed in.
     * [expired]: X already ended the session; nothing is sent and its offline posts stay.
     */
    suspend fun signOut(id: String, expired: Boolean = false): Boolean {
        val active = accounts.state.value.active?.id == id
        if (!expired) runCatching {
            kotlinx.coroutines.withTimeout(LOGOUT_TIMEOUT_MS) {
                if (active) repo.logout() else XRepository(clientFor(id)).logout()
            }
        }.onFailure { if (BuildConfig.DEBUG) Log.d("XApi", "logout on X failed: ${it.message}") }
        accountUsers.remove(id)
        val handle = accounts.state.value.accounts.firstOrNull { it.id == id }?.handle
        drafts.drafts.value.filter { it.schedule?.accountId == id }.forEach { d ->
            phoneScheduler.cancel(d.id)
            drafts.save(d.copy(schedule = null, failure = com.grabsterstudios.materialx.data.drafts.DraftFailure(
                "Held for @${handle ?: "an account"}, which signed out", scheduledFor = d.schedule?.at,
            )))
        }
        if (!expired) { offline.deleteAccount(id); recentSearches.deleteAccount(id); seenPosts.deleteAccount(id) }
        if (!active) { accounts.remove(id); return accounts.state.value.accounts.isNotEmpty() }
        settings.resetNotificationState()
        com.grabsterstudios.materialx.data.XNotifications.clearShown(app)
        notificationReads.reset()
        return signOutActive()
    }

    /**
     * An API client for signed-in account [id] (active or not). Made for the job at hand and not
     * kept, so it starts from the newest cookies; ones it gets itself reach the app's own client.
     */
    private fun clientFor(id: String): XApiClient {
        val own = accounts.sessionStoreFor(id)
        return XApiClient(
            http = http,
            discovery = WebConfigDiscovery(http),
            configStore = FileWebConfigStore(app),
            sessionStore = object : SessionStore by own {
                override suspend fun save(session: XSession?) { own.save(session); session?.let { api.followSession(it) } }
            },
            logger = { if (BuildConfig.DEBUG) Log.d("XApi", it) },
            onCall = { diagnostics.record(it) },
        )
    }

    /** Drops the active account from the phone. Returns true if another account took its place. */
    private suspend fun signOutActive(): Boolean {
        spaces.stop()
        interactions.reset()
        liveCounts.reset()
        lists.reset()
        dismissals.reset()
        ownPosts.reset()
        viewer.value = null
        withContext(Dispatchers.Main) { WebViewCache.clear() }
        api.setSession(null)
        val next = accounts.state.value.active ?: run { clearWebCookies(); return false }
        switchAccount(next.id)
        return true
    }
}

private const val LOGOUT_TIMEOUT_MS = 8_000L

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
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) container.filters.trim()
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
                // Kept posts' pictures come from the phone (D70), online or not.
                add(com.grabsterstudios.materialx.data.offline.OfflineImages { container.offline.localFile(it) })
                add(com.grabsterstudios.materialx.data.PhotoSizes { container.photoSaver })
                add(OkHttpNetworkFetcherFactory(callFactory = { container.http }))
                // A frame from local videos, for the composer's attachment previews.
                add(coil3.video.VideoFrameDecoder.Factory())
            }
            .build()
}
