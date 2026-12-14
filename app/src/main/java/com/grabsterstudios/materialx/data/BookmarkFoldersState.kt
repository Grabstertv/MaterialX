package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.BookmarkFolder
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.network.XRepository
import com.grabsterstudios.materialx.network.bookmarkFolders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Bookmark folders (X Premium). Loaded per account; an account X refuses folders for simply has
 * none, and the app never shows folder controls for it. [pickFor] opens the folder picker
 * (the "Add to folder" snackbar action after bookmarking).
 */
class BookmarkFoldersState(private val repo: XRepository, private val scope: CoroutineScope, private val viewer: StateFlow<User?>) {
    private fun premium() = viewer.value?.verification.let { it != null && it != com.grabsterstudios.materialx.model.Verification.None }

    private val _folders = MutableStateFlow<List<BookmarkFolder>>(emptyList())
    val folders: StateFlow<List<BookmarkFolder>> = _folders

    /** True once X has answered for this account with folders allowed (Premium). */
    val available = MutableStateFlow(false)

    val pickFor = MutableStateFlow<Post?>(null)

    init {
        scope.launch { viewer.filterNotNull().distinctUntilChangedBy { it.id }.collect { _folders.value = emptyList(); available.value = false; refresh() } }
    }

    fun refresh() {
        scope.launch {
            runCatching { repo.bookmarkFolders() }
                // Folders are a Premium feature: X answers everyone, but only Premium can make them.
                .onSuccess { _folders.value = it; available.value = it.isNotEmpty() || premium() }
                .onFailure { available.value = false }
        }
    }

    fun set(list: List<BookmarkFolder>) { _folders.value = list }
}
