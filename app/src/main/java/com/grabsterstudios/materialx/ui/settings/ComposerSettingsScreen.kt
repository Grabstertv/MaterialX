package com.grabsterstudios.materialx.ui.settings

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.ui.post.CardPosition
import kotlinx.coroutines.launch

/** Settings for writing posts, replies, quotes and threads. */
@Composable
fun ComposerSettingsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val countText by container.settings.composerCountText.collectAsState(true)
    SettingsPage("Composer", "Writing posts and replies", onBack) {
        item { GroupLabel("Writing") }
        item {
            SwitchRow(
                Icons.Outlined.Pin, "Characters left", null,
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Single,
                checked = countText,
            ) { v -> scope.launch { container.settings.setComposerCountText(v) } }
        }
    }
}
