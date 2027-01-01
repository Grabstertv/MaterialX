package com.grabsterstudios.materialx.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Every page with a place in the navigation: each keeps its own pages behind it. The phone's bar
 * shows the ones picked in App Settings > Navigation bar ([DEFAULT_TABS] until then), the sidebar
 * of a wide screen the ones left on in App Settings > Sidebar (all of them until then).
 * [inBar]: can also sit in the phone's bar.
 */
enum class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector, val root: NavKey, val inBar: Boolean = true) {
    Home("Home", Icons.Outlined.Home, Icons.Filled.Home, HomeKey),
    Search("Search", Icons.Outlined.Search, Icons.Filled.Search, SearchKey()),
    Notifications("Notifications", Icons.Outlined.Notifications, Icons.Filled.Notifications, NotificationsKey),
    Chat("Chat", Icons.AutoMirrored.Outlined.Chat, Icons.AutoMirrored.Filled.Chat, WebKey("https://x.com/i/chat", "Chat", root = true)),
    Grok("Grok", Icons.Outlined.AutoAwesome, Icons.Filled.AutoAwesome, WebKey("https://x.com/i/grok", "Grok", root = true)),
    Bookmarks("Bookmarks", Icons.Outlined.BookmarkBorder, Icons.Filled.Bookmark, BookmarksKey),
    Communities("Communities", Icons.Outlined.Groups, Icons.Filled.Groups, CommunitiesKey),
    Lists("Lists", Icons.AutoMirrored.Outlined.ListAlt, Icons.AutoMirrored.Filled.ListAlt, ListsKey),
    Profile("Profile", Icons.Outlined.Person, Icons.Filled.Person, SelfProfileKey),
    Spaces("Spaces", Icons.Outlined.Mic, Icons.Filled.Mic, SpacesKey, inBar = false),
    Premium("Premium", Icons.Outlined.WorkspacePremium, Icons.Filled.WorkspacePremium, WebKey("https://x.com/i/premium_sign_up", "Premium"), inBar = false),
    ;

    companion object {
        val DEFAULT_TABS = listOf(Home, Search, Notifications, Chat)
        /** The sidebar's order, after whatever is in the phone's bar. */
        val SIDEBAR_ORDER = listOf(Home, Search, Notifications, Chat, Profile, Bookmarks, Lists, Communities, Spaces, Grok, Premium)
        const val MIN_TABS = 2
        const val MAX_TABS = 5
    }
}

@Serializable data object HomeKey : NavKey
/** [edit]: opens with [query] in the field, ready to type more, instead of searching for it. */
@Serializable data class SearchKey(val query: String? = null, val edit: Boolean = false) : NavKey
@Serializable data object NotificationsKey : NavKey
/**
 * [inList]: opened from a list pane in the two-column layout. The post is still visible (and
 * highlighted) on the left, so the right column shows only its thread, without repeating it.
 */
@Serializable data class PostKey(val id: String, val inList: Boolean = false) : NavKey
@Serializable data class ProfileKey(val handle: String) : NavKey
@Serializable data object BookmarksKey : NavKey
@Serializable data object EditProfileKey : NavKey
/** [kind]: an XRepository.FollowKind name (Following, Followers, Verified). */
@Serializable data class FollowListKey(val userId: String, val handle: String, val kind: String) : NavKey
@Serializable data object AppearanceKey : NavKey
@Serializable data object AdBlockKey : NavKey
@Serializable data object AppSettingsKey : NavKey
@Serializable data object ZeroSlopKey : NavKey
@Serializable data object ReportKey : NavKey
@Serializable data object LicensesKey : NavKey
@Serializable data object NavBarSettingsKey : NavKey
@Serializable data object SidebarSettingsKey : NavKey
@Serializable data object FeedSettingsKey : NavKey
@Serializable data object ComposerSettingsKey : NavKey
@Serializable data object AccountsKey : NavKey
/** A Space (D72). */
@Serializable data class SpaceKey(val id: String) : NavKey
/** Live Spaces from people you follow, and search. */
@Serializable data object SpacesKey : NavKey
/** The signed-in user's own profile (resolved to their handle once the viewer loads). */
@Serializable data object SelfProfileKey : NavKey
@Serializable data object ListsKey : NavKey
@Serializable data object CommunitiesKey : NavKey
@Serializable data class CommunityKey(val id: String) : NavKey

/** A themed WebView fallback for surfaces that aren't native yet (D1, D7). */
@Serializable data class WebKey(val url: String, val title: String, val root: Boolean = false) : NavKey

/** One X List: its posts, with members and followers a tap away. */
@Serializable data class ListKey(val id: String) : NavKey
/** A list's people. [kind]: a ListPeople name (Members, Followers). */
@Serializable data class ListMembersKey(val id: String, val kind: String) : NavKey
/** Replies the author of [postId] hid. */
@Serializable data class HiddenRepliesKey(val postId: String) : NavKey
