package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.model.XList
import com.grabsterstudios.materialx.network.XRepository
import com.grabsterstudios.materialx.network.pinnedLists
import com.grabsterstudios.materialx.network.setListPinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * The lists pinned to Home (X's own pins, D66), shared by Home's tabs, the Lists screen and a
 * list's page. Pinning is optimistic and rolls back if X refuses. [changes] ticks after any list
 * is created, edited, deleted or followed, so open list screens reload.
 */
class ListsState(private val repo: XRepository, private val scope: CoroutineScope, viewer: StateFlow<User?>) {
    private val _pinned = MutableStateFlow<List<XList>>(emptyList())
    val pinned: StateFlow<List<XList>> = _pinned

    val changes = MutableStateFlow(0)

    init {
        // Each signed-in account has its own pins.
        scope.launch { viewer.filterNotNull().distinctUntilChangedBy { it.id }.collect { refresh() } }
    }

    fun refresh() {
        scope.launch { runCatching { repo.pinnedLists() }.onSuccess { _pinned.value = it } }
    }

    fun isPinned(id: String) = _pinned.value.any { it.id == id }

    /** Pins or unpins [list]; [onError] gets X's reason when it refuses. */
    fun setPinned(list: XList, pin: Boolean, onError: (String) -> Unit = {}) {
        val before = _pinned.value
        _pinned.value = if (pin) (before.filter { it.id != list.id } + list.copy(pinned = true)) else before.filter { it.id != list.id }
        scope.launch {
            runCatching { repo.setListPinned(list.id, pin) }
                .onSuccess { refresh() }
                .onFailure { _pinned.value = before; onError(it.message ?: "Couldn't ${if (pin) "pin" else "unpin"} the list") }
        }
    }

    /** After a list is created, edited, deleted or (un)followed. */
    fun changed(list: XList? = null, deleted: Boolean = false) {
        if (list != null) _pinned.value = if (deleted) _pinned.value.filter { it.id != list.id }
        else _pinned.value.map { if (it.id == list.id) list.copy(pinned = true) else it }
        changes.value++
    }

    fun reset() { _pinned.value = emptyList() }
}
