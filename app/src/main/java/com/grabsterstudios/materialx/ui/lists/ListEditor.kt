package com.grabsterstudios.materialx.ui.lists

import androidx.compose.foundation.layout.PaddingValues
import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.designsystem.scrimColor
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.XList
import com.grabsterstudios.materialx.network.createList
import com.grabsterstudios.materialx.network.deleteList
import com.grabsterstudios.materialx.network.setListMember
import com.grabsterstudios.materialx.network.updateList
import com.grabsterstudios.materialx.ui.nav.ListKey
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import kotlinx.coroutines.launch

/** X's limits for a list's name and description. */
private const val NAME_MAX = 25
private const val DESCRIPTION_MAX = 100

/**
 * Make a list ([existing] null) or edit one: name, description, private. Editing also offers
 * Delete. A new list made from "Add to list" gets [addUserId] as its first member and stays put;
 * otherwise it opens.
 */
@Composable
fun ListEditorSheet(existing: XList?, onDismiss: () -> Unit, addUserId: String? = null, onDeleted: () -> Unit = {}) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(existing?.description.orEmpty()) }
    var private by rememberSaveable { mutableStateOf(existing?.isPrivate ?: false) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun close() { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } }

    fun save() {
        if (busy || name.isBlank()) return
        busy = true
        container.appScope.launch {
            runCatching {
                if (existing == null) {
                    val made = container.repo.createList(name.trim(), description.trim(), private) ?: error("X didn't make the list")
                    if (addUserId != null) container.repo.setListMember(made.id, addUserId, true)
                    container.lists.changed()
                    if (addUserId == null) nav.open(ListKey(made.id))
                    nav.showMessage(if (addUserId != null) "Made \"${made.name}\" and added them" else "List made")
                } else {
                    container.repo.updateList(existing.id, name.trim(), description.trim(), private)
                    container.lists.changed(existing.copy(name = name.trim(), description = description.trim().ifEmpty { null }, isPrivate = private))
                    nav.showMessage("List saved")
                }
            }.onSuccess { close() }
                .onFailure { nav.showMessage(it.message ?: "Couldn't save the list") }
            busy = false
        }
    }

    ModalBottomSheet(scrimColor = scrimColor(), onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = Space.l).padding(bottom = Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Text(if (existing == null) "New list" else "Edit list", style = MaterialTheme.typography.headlineSmallEmphasized)
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(NAME_MAX) },
                label = { Text("Name") }, singleLine = true,
                supportingText = { Text("${name.length} / $NAME_MAX") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = description, onValueChange = { description = it.take(DESCRIPTION_MAX) },
                label = { Text("Description") }, minLines = 2, maxLines = 4,
                supportingText = { Text("${description.length} / $DESCRIPTION_MAX") },
                modifier = Modifier.fillMaxWidth(),
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().toggleable(private, role = Role.Switch) { private = it },
            ) {
                Row(Modifier.padding(Space.m), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lock, null)
                    Column(Modifier.weight(1f).padding(horizontal = Space.m)) {
                        Text("Private", style = MaterialTheme.typography.titleMedium)
                        Text("Only you can see this list.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = private, onCheckedChange = null)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (existing != null) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        contentPadding = PaddingValues(0.dp), modifier = Modifier.heightIn(min = 48.dp),
                    ) { Icon(Icons.Outlined.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.size(8.dp)); Text("Delete") }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = ::save, enabled = name.isNotBlank() && !busy,
                    shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (existing == null) "Create" else "Save") }
            }
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Outlined.Delete, null) },
            title = { Text("Delete list?") },
            text = { Text("\"${existing.name}\" will be deleted for everyone who follows it. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    container.appScope.launch {
                        runCatching { container.repo.deleteList(existing.id) }
                            .onSuccess {
                                container.lists.changed(existing, deleted = true)
                                nav.showMessage("List deleted")
                                close(); onDeleted()
                            }
                            .onFailure { nav.showMessage(it.message ?: "Couldn't delete the list") }
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
