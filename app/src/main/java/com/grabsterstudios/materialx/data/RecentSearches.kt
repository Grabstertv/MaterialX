package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.withRecent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Your latest searches, on this phone only, separate for each account (gone when it signs out). */
@OptIn(ExperimentalCoroutinesApi::class)
class RecentSearches(private val settings: SettingsRepository, private val scope: CoroutineScope, private val account: Flow<String?>, private val current: () -> String?) {
    val list: StateFlow<List<String>> = account
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else settings.recentSearches(id) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private fun edit(change: (List<String>) -> List<String>) {
        val id = current() ?: return
        scope.launch { settings.editRecentSearches(id, change) }
    }

    fun add(query: String) = edit { it.withRecent(query) }
    fun remove(query: String) = edit { it - query }
    fun clear() = edit { emptyList() }

    suspend fun deleteAccount(id: String) = settings.editRecentSearches(id) { emptyList() }
}
