package com.grabsterstudios.materialx.ui.shell

import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.ui.nav.Shortcut

/** "?": every shortcut and its key. */
@Composable
internal fun ShortcutHelp(onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Keyboard shortcuts") },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Shortcut.entries.groupBy { it.group }.forEach { (group, all) ->
                Text(group, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Space.s).semantics { heading() })
                all.forEach { s ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(s.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
                            Text(s.keys, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = Space.s, vertical = Space.xs))
                        }
                    }
                }
            }
        }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
)

/** "T": asks before anything goes out, like the button does. */
@Composable
internal fun RepostChoice(reposted: Boolean, onRepost: () -> Unit, onQuote: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Share this post on your profile?") },
    confirmButton = { TextButton(onClick = onRepost) { Text(if (reposted) "Undo repost" else "Repost") } },
    dismissButton = { TextButton(onClick = onQuote) { Text("Quote") } },
)
