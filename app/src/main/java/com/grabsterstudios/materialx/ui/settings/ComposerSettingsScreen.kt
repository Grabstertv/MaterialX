package com.grabsterstudios.materialx.ui.settings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.ui.post.CardPosition
import com.grabsterstudios.materialx.ui.post.cardShape
import kotlinx.coroutines.launch
import androidx.compose.material3.ToggleButtonDefaults

/** The undo send choices, in seconds (0 = off). */
private val UNDO_CHOICES = listOf(0, 5, 10, 20, 30)

/** Settings for writing posts, replies, quotes and threads, and for sending them. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ComposerSettingsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val countText by container.settings.composerCountText.collectAsStateWithLifecycle(true)
    val undo by container.undoSendSeconds.collectAsStateWithLifecycle()
    val askPublic by container.settings.confirmPublic.collectAsStateWithLifecycle(false)
    SettingsPage("Composer", "Writing posts and replies", onBack) {
        item { GroupLabel("Writing") }
        item {
            SwitchRow(
                Icons.Outlined.Pin, "Characters left", null,
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Single,
                checked = countText,
            ) { v -> scope.launch { container.settings.setComposerCountText(v) } }
        }
        item { GroupLabel("Sending") }
        item {
            // How long a post waits before it goes out, with Edit and Send now while it waits.
            Surface(color = scheme.surfaceContainer, shape = cardShape(CardPosition.First, 28.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer, shape = MaterialShapes.Pill.toShape(), modifier = Modifier.size(48.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.Undo, null) }
                        }
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            Text("Undo send", style = MaterialTheme.typography.titleMediumEmphasized)
                            Text(
                                "Posts wait a moment before going out, so you can still edit them",
                                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    ) {
                        UNDO_CHOICES.forEachIndexed { i, s ->
                            ToggleButton(
                                checked = undo == s,
                                onCheckedChange = { scope.launch { container.settings.setUndoSendSeconds(s) } },
                                shapes = when (i) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    UNDO_CHOICES.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                },
                                colors = ToggleButtonDefaults.colors(containerColor = scheme.surfaceContainerHighest),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) { Text(if (s == 0) "Off" else "${s}s", maxLines = 1) }
                        }
                    }
                }
            }
        }
        item {
            SwitchRow(
                Icons.Outlined.Public, "Ask before posting", null,
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last,
                checked = askPublic,
            ) { v -> scope.launch { container.settings.setConfirmPublic(v) } }
        }
    }
}
