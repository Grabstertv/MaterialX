package com.grabsterstudios.materialx.ui.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.adblock.FilterScope
import com.grabsterstudios.materialx.model.TimelinePage

/**
 * The activity's ViewModel store. Tab roots (Home, Notifications...) keep their timelines here so
 * switching tabs never reloads them; pushed screens use their nav entry's own store.
 */
val LocalRootViewModelOwner = compositionLocalOf<ViewModelStoreOwner?> { null }

@Composable
fun rememberTimeline(
    key: String,
    root: Boolean = false,
    /** Whether the user's own filters apply here (ads are removed everywhere). */
    scope: FilterScope = FilterScope.Feed,
    /** The post this timeline is about: never filtered. */
    focalId: String? = null,
    /** See [TimelineViewModel]: how to ask for newer posts, and whether a refresh adds them on top. */
    newer: (suspend (cursor: String) -> TimelinePage)? = null,
    refreshAdds: Boolean = false,
    loader: suspend (cursor: String?) -> TimelinePage,
): TimelineViewModel {
    val container = LocalAppContainer.current
    val owner = (if (root) LocalRootViewModelOwner.current else null)
        ?: checkNotNull(LocalViewModelStoreOwner.current) { "No ViewModelStoreOwner" }
    return viewModel(viewModelStoreOwner = owner, key = key) {
        TimelineViewModel(loader, container.settings.filters, scope, focalId, container.filters.stats::add, newer = newer, refreshAdds = refreshAdds)
    }
}
