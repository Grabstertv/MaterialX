package com.grabsterstudios.materialx.ui.settings

import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.foundation.shape.CircleShape
import com.grabsterstudios.materialx.ui.post.CardPosition
import com.grabsterstudios.materialx.designsystem.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.designsystem.ValueSlider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.data.SlopAction
import com.grabsterstudios.materialx.data.ZeroSlopSettings
import com.grabsterstudios.materialx.designsystem.ConnectedChoiceGroup
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.slop.REGISTRY_URL
import kotlinx.coroutines.launch

/**
 * Zero Slop (D37): community labels for AI slop and engagement farming, from the Zero Slop
 * registry. Off until turned on; turning it on first explains, in a few lines, what it does and
 * what it shares.
 */
@Composable
fun ZeroSlopSettingsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val uri = LocalUriHandler.current
    val cfg by container.zeroSlopSettings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    fun update(f: (ZeroSlopSettings) -> ZeroSlopSettings) { scope.launch { container.settings.updateZeroSlop(f) } }
    var explain by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    SettingsPage("Zero Slop", "Community labels for AI slop", onBack) {
        item("on") {
            SwitchRow(
                Icons.Outlined.SmartToy, "Zero Slop", "Labels and votes from the Zero Slop community",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Single, checked = cfg.enabled,
            ) { on -> if (on) explain = true else update { it.copy(enabled = false) } }
        }
        item("how") {
            SettingsNote(
                "Posts and accounts the community flagged get a coloured label. " +
                    "Tap one to see why, vote on it, or say whether a post is slop yourself.",
            )
        }
        if (cfg.enabled) {
            item { GroupLabel("Labels") }
            item {
                SwitchRow(
                    Icons.Outlined.Image, "Image labels", "Photos and videos the community scored as likely AI",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.First, checked = cfg.imageLabels,
                ) { v -> update { it.copy(imageLabels = v) } }
            }
            item {
                SwitchRow(
                    Icons.Outlined.PersonSearch, "Profile alerts", "A notice on profiles of flagged accounts",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last, checked = cfg.profileAlerts,
                ) { v -> update { it.copy(profileAlerts = v) } }
            }
            item { GroupLabel("When slop is found") }
            item("action") {
                SettingsCard(CardPosition.Single) {
                    ConnectedChoiceGroup(
                        SlopAction.entries, cfg.action, { a -> update { it.copy(action = a) } },
                        { when (it) { SlopAction.Label -> "Label only"; SlopAction.Blur -> "Blur"; SlopAction.Hide -> "Hide" } },
                    )
                    Text(
                        when (cfg.action) {
                            SlopAction.Label -> "Flagged posts get a label and stay fully visible."
                            SlopAction.Blur -> "Flagged posts are blurred. Tap to show one."
                            SlopAction.Hide -> "Flagged posts fold into a one-line note you can open."
                        },
                        style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                    )
                    if (cfg.action != SlopAction.Label) {
                        var t by remember(cfg.threshold) { mutableFloatStateOf(cfg.threshold.toFloat()) }
                        Text("For posts scoring at least ${t.toInt()}% AI", style = MaterialTheme.typography.titleSmall)
                        ValueSlider(
                            value = t, onValueChange = { t = it }, valueRange = 20f..100f, steps = 15,
                            onValueChangeFinished = { update { it.copy(threshold = t.toInt()) } },
                        )
                        Text("Known slop factories always count as 100%.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { GroupLabel("On your phone") }
        item {
            SwitchRow(
                Icons.Outlined.FormatUnderlined, "Highlight bait phrases", "Underlines engagement bait in posts, using MaterialX's own rules. Nothing is sent.",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Single, checked = cfg.highlightBait,
            ) { v -> update { it.copy(highlightBait = v) } }
        }
        item { GroupLabel("About") }
        item {
            SettingsRow(
                Icons.Outlined.Public, "Zero Slop registry", "The community's labels, maps and stats",
                scheme.surfaceContainerHighest, scheme.onSurface, CircleShape, CardPosition.First, trailing = Icons.AutoMirrored.Outlined.OpenInNew,
            ) { uri.openUri(REGISTRY_URL) }
        }
        item {
            SettingsRow(
                Icons.Outlined.DeleteSweep, "Forget labels and my answers", "Clears what this phone cached. What you already sent stays in the registry.",
                scheme.surfaceContainerHighest, scheme.onSurface, CircleShape, CardPosition.Last,
            ) { container.zeroSlop.clear(); nav.showMessage("Zero Slop data cleared") }
        }
        item {
            SettingsNote(
                "Zero Slop is a community project by woodrock (github.com/woodrock/zero-slop). MaterialX reads and adds to its " +
                    "registry with its own code; labels come from people and can be wrong.",
            )
        }
    }

    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text("Zero Slop") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    Text("A community list of accounts and posts that mass-produce AI content and engagement bait.")
                    Bullet("Posts and profiles get labels like \"Slop factory\" or \"82% AI\".")
                    Bullet("You can blur or hide flagged posts.")
                    Bullet("Vote on labels and mark posts as slop or not, to help everyone.")
                    Text("What's shared", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Space.s))
                    Text(
                        "The IDs and @handles of posts you scroll past are checked against the Zero Slop registry. " +
                            "Your votes and answers are public and anonymous; nothing about your X account is sent. " +
                            "Labels come from people and can be wrong.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { explain = false; update { it.copy(enabled = true) } }) { Text("Turn on") } },
            dismissButton = { TextButton(onClick = { explain = false }) { Text("Not now") } },
        )
    }
}

@Composable
private fun Bullet(text: String) {
    Row {
        Text("•", modifier = Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
