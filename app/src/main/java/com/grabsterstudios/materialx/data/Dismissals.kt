package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.FeedbackAction
import com.grabsterstudios.materialx.network.XRepository
import com.grabsterstudios.materialx.network.sendFeedback
import com.grabsterstudios.materialx.network.setInBookmarkFolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Posts taken out of a feed from their menu: "Not interested" (sent to X, shown as a small row
 * with Undo) and "Remove from folder" (gone from that folder's list).
 */
class Dismissals(private val repo: XRepository, private val scope: CoroutineScope) {
    private val _notInterested = MutableStateFlow<Map<String, FeedbackAction>>(emptyMap())
    val notInterested: StateFlow<Map<String, FeedbackAction>> = _notInterested

    /** "folderId:postId" for posts taken out of a folder this session. */
    private val _outOfFolder = MutableStateFlow<Set<String>>(emptySet())
    val outOfFolder: StateFlow<Set<String>> = _outOfFolder

    fun notInterested(postId: String, action: FeedbackAction, onError: (String) -> Unit) {
        _notInterested.update { it + (postId to action) }
        scope.launch {
            runCatching { repo.sendFeedback(action) }.onFailure {
                android.util.Log.w("MXFeedback", "not interested failed (type=${action.type}, encoded=${action.encoded != null}, url=${action.url})", it)
                _notInterested.update { m -> m - postId }
                onError("Couldn't tell X you're not interested")
            }
        }
    }

    /** Brings the post back; X is told too when it offers an undo. */
    fun undo(postId: String) {
        val action = _notInterested.value[postId] ?: return
        _notInterested.update { it - postId }
        if (action.hasUndo) scope.launch { runCatching { repo.sendFeedback(action, undo = true) } }
    }

    fun removeFromFolder(folderId: String, postId: String, onDone: (Boolean) -> Unit) {
        val key = "$folderId:$postId"
        _outOfFolder.update { it + key }
        scope.launch {
            runCatching { repo.setInBookmarkFolder(folderId, postId, false) }
                .onSuccess { onDone(true) }
                .onFailure { _outOfFolder.update { s -> s - key }; onDone(false) }
        }
    }

    fun reset() { _notInterested.value = emptyMap(); _outOfFolder.value = emptySet() }
}
