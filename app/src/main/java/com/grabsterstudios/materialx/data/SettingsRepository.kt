package com.grabsterstudios.materialx.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.materialkolor.PaletteStyle
import com.grabsterstudios.materialx.adblock.FilterSettings
import com.grabsterstudios.materialx.designsystem.ColorSource
import com.grabsterstudios.materialx.designsystem.DarkMode
import com.grabsterstudios.materialx.designsystem.ThemeSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import com.grabsterstudios.materialx.ui.nav.Tab
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.grabsterstudios.materialx.designsystem.FontShape
import com.grabsterstudios.materialx.network.EmbedLinks
import kotlinx.serialization.Serializable

private val Context.dataStore by preferencesDataStore("settings")

/** A page of the sidebar. [on]: it shows. [pinned]: always in view, above the ones that scroll. */
data class SidebarItem(val tab: Tab, val on: Boolean = true, val pinned: Boolean = false)

/** App preferences (theme, ad block, navigation bar). Account data lives in [AccountStore]. */
class SettingsRepository(private val context: Context) {
    private object K {
        val source = stringPreferencesKey("theme_source")
        val seed = longPreferencesKey("theme_seed")
        val dark = stringPreferencesKey("theme_dark")
        val amoled = booleanPreferencesKey("theme_amoled")
        val style = stringPreferencesKey("theme_style")
        val contrast = doublePreferencesKey("theme_contrast")
        val expressive = booleanPreferencesKey("theme_expressive")
        val fontShape = stringPreferencesKey("theme_font_shape")
        val textScale = floatPreferencesKey("theme_text_scale")
        val filters = stringPreferencesKey("filters_json")
        val tabs = stringPreferencesKey("nav_items")
        val sidebar = stringPreferencesKey("sidebar_items")
        val cleanLinks = booleanPreferencesKey("privacy_clean_links")
        val blockTrackers = booleanPreferencesKey("privacy_block_trackers")
        val push = booleanPreferencesKey("notifications_push")
        val split = floatPreferencesKey("layout_split")
        val sidebarExpanded = booleanPreferencesKey("layout_sidebar_expanded")
        val zeroSlop = stringPreferencesKey("zeroslop_json")
        val seenNotifications = stringSetPreferencesKey("notifications_seen")
        val shortenLong = booleanPreferencesKey("feed_shorten_long")
        val countText = booleanPreferencesKey("composer_count_text")
        val undoSend = intPreferencesKey("composer_undo_send_seconds")
        val confirmPublic = booleanPreferencesKey("composer_confirm_public")
        val draftsNotice = booleanPreferencesKey("composer_drafts_notice_shown")
        val localUnread = stringSetPreferencesKey("notifications_local_unread")
        val unreadHint = booleanPreferencesKey("notifications_unread_hint")
        val readNotifications = stringSetPreferencesKey("notifications_read")
        val notificationsAutoRead = booleanPreferencesKey("notifications_auto_read")
        val notificationsMarkAll = booleanPreferencesKey("notifications_mark_all")
        val embedHost = stringPreferencesKey("share_embed_host")
        val translateAuto = booleanPreferencesKey("translate_auto")
        val translator = stringPreferencesKey("translate_engine")
        val translateTo = stringPreferencesKey("translate_to")
        val autoplayGifs = booleanPreferencesKey("feed_autoplay_gifs")
        val mediaCarousel = booleanPreferencesKey("feed_media_carousel")
        val mediaActual = booleanPreferencesKey("feed_media_actual")
        val photoQuality = stringPreferencesKey("feed_photo_quality")
        val sideColumn = booleanPreferencesKey("feed_side_column")
        val motionBlur = booleanPreferencesKey("feed_motion_blur")
        val videoPip = booleanPreferencesKey("video_pip")
        val newPosts = booleanPreferencesKey("feed_new_posts_button")
        val notificationsWatermark = longPreferencesKey("notifications_watermark")
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val theme: Flow<ThemeSettings> = context.dataStore.data.map { p -> p.toTheme() }

    val filters: Flow<FilterSettings> = context.dataStore.data.map { p ->
        p.toFilters()
    }

    private fun androidx.datastore.preferences.core.Preferences.toFilters(): FilterSettings =
        (this[K.filters]?.let { runCatching { json.decodeFromString<FilterSettings>(it) }.getOrNull() } ?: FilterSettings()).migrated()

    /** Navigation bar destinations in order (see [Tab.DEFAULT_TABS]). */
    val tabs: Flow<List<Tab>> = context.dataStore.data.map { p -> parseTabs(p[K.tabs]) }

    /** Every page of the sidebar in order, pinned ones first, the ones switched off included. */
    val sidebar: Flow<List<SidebarItem>> = context.dataStore.data.map { p -> parseSidebar(p[K.sidebar], parseTabs(p[K.tabs])) }

    /** Null: back to the standard order, which starts with the navigation bar's own. */
    suspend fun setSidebar(items: List<SidebarItem>?) {
        context.dataStore.edit { p ->
            if (items == null) p.remove(K.sidebar)
            else p[K.sidebar] = sidebarText(items)
        }
    }

    val privacy: Flow<PrivacySettings> = context.dataStore.data.map { p ->
        PrivacySettings(cleanLinks = p[K.cleanLinks] ?: true, blockTrackers = p[K.blockTrackers] ?: true)
    }

    suspend fun updatePrivacy(transform: (PrivacySettings) -> PrivacySettings) {
        context.dataStore.edit { p ->
            val t = transform(PrivacySettings(cleanLinks = p[K.cleanLinks] ?: true, blockTrackers = p[K.blockTrackers] ?: true))
            p[K.cleanLinks] = t.cleanLinks
            p[K.blockTrackers] = t.blockTrackers
        }
    }

    /** Zero Slop labels and their options (off until the person turns them on). */
    val zeroSlop: Flow<ZeroSlopSettings> = context.dataStore.data.map { p ->
        p[K.zeroSlop]?.let { runCatching { json.decodeFromString<ZeroSlopSettings>(it) }.getOrNull() } ?: ZeroSlopSettings()
    }

    suspend fun updateZeroSlop(transform: (ZeroSlopSettings) -> ZeroSlopSettings) {
        context.dataStore.edit { p ->
            val cur = p[K.zeroSlop]?.let { runCatching { json.decodeFromString<ZeroSlopSettings>(it) }.getOrNull() } ?: ZeroSlopSettings()
            p[K.zeroSlop] = json.encodeToString(ZeroSlopSettings.serializer(), transform(cur))
        }
    }

    /** The Fold's divider position: the list column's share of the width. */
    val splitFraction: Flow<Float> = context.dataStore.data.map { it[K.split] ?: 0.5f }

    suspend fun setSplitFraction(f: Float) { context.dataStore.edit { it[K.split] = f } }

    /** Very wide screens: the sidebar stays open beside the pages. */
    val sidebarExpanded: Flow<Boolean> = context.dataStore.data.map { it[K.sidebarExpanded] ?: false }

    suspend fun setSidebarExpanded(on: Boolean) { context.dataStore.edit { it[K.sidebarExpanded] = on } }

    /** System notifications for new X notifications (checked in the background). On by default. */
    val pushNotifications: Flow<Boolean> = context.dataStore.data.map { it[K.push] ?: true }

    suspend fun setPushNotifications(on: Boolean) { context.dataStore.edit { it[K.push] = on } }

    /** Long posts in lists show their first lines with "Show more". On by default. */
    val shortenLongPosts: Flow<Boolean> = context.dataStore.data.map { it[K.shortenLong] ?: true }

    suspend fun setShortenLongPosts(on: Boolean) { context.dataStore.edit { it[K.shortenLong] = on } }

    /**
     * Notifications the user marked unread in the app (keys). A MaterialX feature only: X itself
     * keeps them read. Keyed by type + destination (`Notification.unreadKey`); keys from before
     * that (X entry ids, no "|") are dropped. Capped so it can't grow without end.
     */
    val localUnread: Flow<Set<String>> = context.dataStore.data.map { p -> (p[K.localUnread] ?: emptySet()).filterTo(HashSet()) { '|' in it } }

    /** Notifications read here one by one that X still counts as new (`readKey`s; see NotificationReads). */
    val readNotifications: Flow<Set<String>> = context.dataStore.data.map { it[K.readNotifications] ?: emptySet() }

    /** Adds [keys]; past a few hundred only those still in the list ([keep]) stay. */
    suspend fun addReadNotifications(keys: Set<String>, keep: Set<String>) {
        context.dataStore.edit { p ->
            val now = p[K.readNotifications] ?: emptySet()
            p[K.readNotifications] = (if (now.size > 300) now intersect keep else now) + keys
        }
    }

    /** A notification counts as read once it was on screen. On by default. */
    val notificationsAutoRead: Flow<Boolean> = context.dataStore.data.map { it[K.notificationsAutoRead] ?: true }
    suspend fun setNotificationsAutoRead(on: Boolean) { context.dataStore.edit { it[K.notificationsAutoRead] = on } }

    /** The "Mark all as read" button on the Notifications page. On by default. */
    val notificationsMarkAll: Flow<Boolean> = context.dataStore.data.map { it[K.notificationsMarkAll] ?: true }
    suspend fun setNotificationsMarkAll(on: Boolean) { context.dataStore.edit { it[K.notificationsMarkAll] = on } }

    suspend fun clearLocalUnread() { context.dataStore.edit { it.remove(K.localUnread) } }

    suspend fun setLocalUnread(key: String, unread: Boolean) {
        context.dataStore.edit { p ->
            val now = (p[K.localUnread] ?: emptySet()).filter { '|' in it }.toSet()
            p[K.localUnread] = if (unread) (now + key).toList().takeLast(200).toSet() else now - key
        }
    }

    /** Whether the "unread is a MaterialX feature" note was shown once already. */
    suspend fun takeUnreadHint(): Boolean {
        var first = false
        context.dataStore.edit { p -> if (p[K.unreadHint] != true) { first = true; p[K.unreadHint] = true } }
        return first
    }

    /** Host for "Copy embed link" (fixupx.com by default, or one the user typed). */
    val embedHost: Flow<String> = context.dataStore.data.map { it[K.embedHost] ?: EmbedLinks.DEFAULT_HOST }

    suspend fun setEmbedHost(host: String) { context.dataStore.edit { it[K.embedHost] = host } }

    /** Posts in other languages show translated, in place (D67). On by default. */
    val translateAuto: Flow<Boolean> = context.dataStore.data.map { it[K.translateAuto] ?: true }
    suspend fun setTranslateAuto(on: Boolean) { context.dataStore.edit { it[K.translateAuto] = on } }

    /** Who translates: "x" (X's own translator, the default) or "device" (on-device ML Kit). */
    val translator: Flow<String> = context.dataStore.data.map { it[K.translator] ?: "x" }
    suspend fun setTranslator(engine: String) { context.dataStore.edit { it[K.translator] = engine } }

    /** Language to translate into, as a code ("en"); empty = the phone's language. */
    val translateTo: Flow<String> = context.dataStore.data.map { it[K.translateTo] ?: "" }
    suspend fun setTranslateTo(code: String) { context.dataStore.edit { it[K.translateTo] = code } }

    /** GIFs in lists play on their own (muted, looping) while on screen. On by default. */
    val autoplayGifs: Flow<Boolean> = context.dataStore.data.map { it[K.autoplayGifs] ?: true }

    suspend fun setAutoplayGifs(on: Boolean) { context.dataStore.edit { it[K.autoplayGifs] = on } }

    /** Posts with several photos show them as a carousel instead of a grid. On by default. */
    val mediaCarousel: Flow<Boolean> = context.dataStore.data.map { it[K.mediaCarousel] ?: true }

    suspend fun setMediaCarousel(on: Boolean) { context.dataStore.edit { it[K.mediaCarousel] = on } }

    /** Photos and videos keep their real shape in lists instead of X's crops. Off by default. */
    val mediaActual: Flow<Boolean> = context.dataStore.data.map { it[K.mediaActual] ?: false }

    suspend fun setMediaActual(on: Boolean) { context.dataStore.edit { it[K.mediaActual] = on } }

    private fun recentKey(account: String) = stringPreferencesKey("search_recent_$account")

    private fun decodeRecent(json: String?): List<String> =
        json?.let { runCatching { kotlinx.serialization.json.Json.decodeFromString<List<String>>(it) }.getOrNull() }.orEmpty()

    /** An account's latest searches, newest first. */
    fun recentSearches(account: String): Flow<List<String>> = context.dataStore.data.map { decodeRecent(it[recentKey(account)]) }

    suspend fun editRecentSearches(account: String, change: (List<String>) -> List<String>) {
        context.dataStore.edit { p ->
            val next = change(decodeRecent(p[recentKey(account)]))
            if (next.isEmpty()) p.remove(recentKey(account)) else p[recentKey(account)] = kotlinx.serialization.json.Json.encodeToString(next)
        }
    }

    /** Trends and who to follow beside Home on a wide screen. Hidden by default (D93). */
    val sideColumn: Flow<Boolean> = context.dataStore.data.map { sideColumnShown(it[K.sideColumn]) }
    suspend fun setSideColumn(on: Boolean) { context.dataStore.edit { it[K.sideColumn] = on } }

    /** How sharp photos load in lists: by connection, always sharp, or always small. */
    val photoQuality: Flow<com.grabsterstudios.materialx.model.PhotoQuality> = context.dataStore.data.map { p ->
        com.grabsterstudios.materialx.model.PhotoQuality.entries.firstOrNull { it.name == p[K.photoQuality] } ?: com.grabsterstudios.materialx.model.PhotoQuality.Auto
    }

    suspend fun setPhotoQuality(q: com.grabsterstudios.materialx.model.PhotoQuality) { context.dataStore.edit { it[K.photoQuality] = q.name } }

    /** Lists blur a little along the scroll while they move fast (fling, jump to top). On by default. */
    val motionBlur: Flow<Boolean> = context.dataStore.data.map { it[K.motionBlur] ?: false }

    suspend fun setMotionBlur(on: Boolean) { context.dataStore.edit { it[K.motionBlur] = on } }

    /** A playing video carries on in picture-in-picture when you leave the app. Off by default. */
    val videoPip: Flow<Boolean> = context.dataStore.data.map { it[K.videoPip] ?: false }

    suspend fun setVideoPip(on: Boolean) { context.dataStore.edit { it[K.videoPip] = on } }

    /** Home looks for new posts and offers them behind the "new posts" button. On by default. */
    val newPostsButton: Flow<Boolean> = context.dataStore.data.map { it[K.newPosts] ?: true }

    suspend fun setNewPostsButton(on: Boolean) { context.dataStore.edit { it[K.newPosts] = on } }

    /** The composer's character ring also shows how many characters are left. On by default. */
    val composerCountText: Flow<Boolean> = context.dataStore.data.map { it[K.countText] ?: true }

    suspend fun setComposerCountText(on: Boolean) { context.dataStore.edit { it[K.countText] = on } }

    /** Undo send: seconds a post waits before going out (0 = straight away). */
    val undoSendSeconds: Flow<Int> = context.dataStore.data.map { it[K.undoSend] ?: 5 }
    suspend fun setUndoSendSeconds(s: Int) { context.dataStore.edit { it[K.undoSend] = s } }

    /** Ask "This will be public" before posting. */
    val confirmPublic: Flow<Boolean> = context.dataStore.data.map { it[K.confirmPublic] ?: false }
    suspend fun setConfirmPublic(on: Boolean) { context.dataStore.edit { it[K.confirmPublic] = on } }

    /** The "drafts stay on this phone" notice has been shown. */
    val draftsNoticeShown: Flow<Boolean> = context.dataStore.data.map { it[K.draftsNotice] ?: false }
    suspend fun setDraftsNoticeShown() { context.dataStore.edit { it[K.draftsNotice] = true } }

    /**
     * Time (ms) of the newest X notification already handled: shown, or seen in the app. Only
     * newer ones become system notifications, so each shows once. Null until the first check.
     */
    suspend fun notificationsWatermark(): Long? = context.dataStore.data.first()[K.notificationsWatermark]

    /**
     * Forgets the signed-out account's notification state (seen, marked unread). The watermark
     * moves to now, so the next account isn't flooded with notifications it already had.
     */
    suspend fun resetNotificationState() {
        context.dataStore.edit { p ->
            p.remove(K.seenNotifications); p.remove(K.localUnread); p.remove(K.readNotifications)
            p[K.notificationsWatermark] = System.currentTimeMillis()
        }
    }

    /** Moves the watermark forward to [ms] (never back). */
    suspend fun advanceNotificationsWatermark(ms: Long) {
        context.dataStore.edit { p ->
            val old = p[K.notificationsWatermark]
            if (old == null || ms > old) p[K.notificationsWatermark] = ms
            p.remove(K.seenNotifications)
        }
    }

    suspend fun setTabs(tabs: List<Tab>) {
        context.dataStore.edit { p -> p[K.tabs] = tabs.joinToString(",") { it.name } }
    }

    suspend fun updateTheme(transform: (ThemeSettings) -> ThemeSettings) {
        context.dataStore.edit { p ->
            val t = transform(p.toTheme())
            p[K.source] = t.source.name
            p[K.seed] = t.seed
            p[K.dark] = t.darkMode.name
            p[K.amoled] = t.amoled
            p[K.style] = t.style.name
            p[K.contrast] = t.contrast
            p[K.expressive] = t.expressiveMotion
            p[K.fontShape] = t.fontShape.name
            p[K.textScale] = t.textScale
        }
    }

    suspend fun filtersNow(): FilterSettings = context.dataStore.data.first().toFilters()

    suspend fun updateFilters(transform: (FilterSettings) -> FilterSettings) {
        context.dataStore.edit { p ->
            p[K.filters] = json.encodeToString(FilterSettings.serializer(), transform(p.toFilters()))
        }
    }

    companion object {
        /** Unknown names are dropped; too few left (or nothing stored) falls back to the defaults. */
        fun parseTabs(raw: String?): List<Tab> {
            val parsed = raw.orEmpty().split(',').mapNotNull { n -> Tab.entries.firstOrNull { it.inBar && it.name == n.trim() } }.distinct()
            return if (parsed.size < Tab.MIN_TABS) Tab.DEFAULT_TABS else parsed.take(Tab.MAX_TABS)
        }

        /**
         * The saved order ("-" before a page: switched off; "|": the pinned ones end here). Pages it
         * doesn't know, from a later version, go to the end, switched on. Nothing saved: [bar] pinned,
         * then the standard order.
         */
        fun parseSidebar(raw: String?, bar: List<Tab>): List<SidebarItem> {
            fun read(part: String, pinned: Boolean) = part.split(',').mapNotNull { n ->
                val name = n.trim()
                Tab.entries.firstOrNull { it.name == name.removePrefix("-") }?.let { SidebarItem(it, on = !name.startsWith("-"), pinned) }
            }
            val text = raw.orEmpty()
            val saved = (read(text.substringBefore('|', ""), true) + read(text.substringAfter('|'), false)).distinctBy { it.tab }
            val order = if (saved.count { it.on } < Tab.MIN_TABS) bar.map { SidebarItem(it, pinned = true) } else saved
            return order + Tab.SIDEBAR_ORDER.filter { t -> order.none { it.tab == t } }.map { SidebarItem(it) }
        }

        /** What [parseSidebar] reads. */
        fun sidebarText(items: List<SidebarItem>): String =
            items.partition { it.pinned }.toList().joinToString("|") { part -> part.joinToString(",") { (if (it.on) "" else "-") + it.tab.name } }
    }

    private fun Preferences.toTheme(): ThemeSettings {
        val d = ThemeSettings()
        return ThemeSettings(
            source = this[K.source]?.let { runCatching { ColorSource.valueOf(it) }.getOrNull() } ?: d.source,
            seed = this[K.seed] ?: d.seed,
            darkMode = this[K.dark]?.let { runCatching { DarkMode.valueOf(it) }.getOrNull() } ?: d.darkMode,
            amoled = this[K.amoled] ?: d.amoled,
            style = this[K.style]?.let { runCatching { PaletteStyle.valueOf(it) }.getOrNull() } ?: d.style,
            contrast = this[K.contrast] ?: d.contrast,
            expressiveMotion = this[K.expressive] ?: d.expressiveMotion,
            fontShape = this[K.fontShape]?.let { runCatching { FontShape.valueOf(it) }.getOrNull() } ?: d.fontShape,
            textScale = this[K.textScale] ?: d.textScale,
        )
    }
}

/** Privacy features, both on by default. */
data class PrivacySettings(
    /** Strip tracking parameters from links you copy, share or open. */
    val cleanLinks: Boolean = true,
    /** Block X's telemetry and ad trackers in web pages. */
    val blockTrackers: Boolean = true,
)

/** What happens to a post Zero Slop flags (at or above [ZeroSlopSettings.threshold]). */
enum class SlopAction { Label, Blur, Hide }

/** Zero Slop (D37): community labels for AI slop and engagement farming. Off by default. */
@Serializable
data class ZeroSlopSettings(
    val enabled: Boolean = false,
    val imageLabels: Boolean = true,
    val profileAlerts: Boolean = true,
    /** Local bait-phrase highlighting; works without the registry. */
    val highlightBait: Boolean = false,
    val action: SlopAction = SlopAction.Blur,
    val threshold: Int = 85,
)

/** Trending beside Home on a wide screen: hidden unless you asked for it (D93). [saved]: the switch, if ever touched. */
internal fun sideColumnShown(saved: Boolean?): Boolean = saved ?: false
