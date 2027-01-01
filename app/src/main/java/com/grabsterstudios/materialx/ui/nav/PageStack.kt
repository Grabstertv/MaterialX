package com.grabsterstudios.materialx.ui.nav

import androidx.compose.runtime.compositionLocalOf
import androidx.navigation3.runtime.NavKey

/** Pages that sit in the left column on wide screens. */
internal fun isListKey(k: NavKey) = k is HomeKey || k is SearchKey || k is NotificationsKey || k is BookmarksKey ||
    k is FollowListKey || k is SelfProfileKey || k is ListsKey || k is ListKey || k is ListMembersKey || k is CommunitiesKey ||
    k is AppSettingsKey || k is SpacesKey

/** Pages opened from App Settings; on wide screens they show beside it. */
internal fun isSettingsPage(k: NavKey) = k is AppearanceKey || k is NavBarSettingsKey || k is SidebarSettingsKey || k is FeedSettingsKey || k is ComposerSettingsKey ||
    k is AdBlockKey || k is ZeroSlopKey || k is AccountsKey || k is LicensesKey || k is ReportKey

/**
 * Opens [key]. With two columns, picking something else on the left swaps the right side instead of
 * stacking up behind it: a post from a feed, a page from Settings, a Space from the list of Spaces.
 */
internal fun MutableList<NavKey>.openPage(key: NavKey, twoPane: Boolean) {
    if (key is AppSettingsKey) {
        val at = indexOfLast { it is AppSettingsKey }
        if (at < 0) add(key) else cutTo(at + 1)
        // Side by side from the start: the first page is already open.
        if (twoPane) add(AppearanceKey)
        return
    }
    val list = indexOfLast(::isListKey)
    val swaps = when {
        key is PostKey -> key.inList
        !twoPane || list < 0 -> false
        this[list] is AppSettingsKey -> isSettingsPage(key)
        this[list] is SpacesKey -> key is SpaceKey
        else -> false
    }
    if (swaps && list >= 0) {
        if (getOrNull(list + 1) == key) { cutTo(list + 2); return }
        cutTo(list + 1)
    }
    add(key)
}

/** One page back. A settings page beside Settings takes Settings with it: they're one screen. */
internal fun MutableList<NavKey>.leavePage(twoPane: Boolean) {
    if (twoPane && size > 2 && isSettingsPage(last()) && this[size - 2] is AppSettingsKey) cutTo(size - 2)
    else if (size > 1) removeAt(lastIndex)
}

/** The page open beside Settings, or null when they aren't side by side. */
internal fun List<NavKey>.settingBeside(twoPane: Boolean): NavKey? {
    if (!twoPane) return null
    val at = indexOfLast { it is AppSettingsKey }
    return if (at >= 0 && at == size - 2 && isSettingsPage(last())) last() else null
}

private fun MutableList<NavKey>.cutTo(count: Int) { while (size > count) removeAt(lastIndex) }

/** The setting shown beside Settings: its row is marked, and it needs no Back of its own. */
val LocalSettingBeside = compositionLocalOf<NavKey?> { null }
