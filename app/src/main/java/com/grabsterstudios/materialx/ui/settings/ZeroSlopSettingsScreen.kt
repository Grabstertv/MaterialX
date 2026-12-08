package com.grabsterstudios.materialx.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
    val cfg by container.zeroSlopSettings.collectAsState()
    val scope = rememberCoroutineScope()
    fun update(f: (ZeroSlopSettings) -> ZeroSlopSettings) { scope.launch { container.settings.updateZeroSlop(f) } }
    var explain by rememberSaveable { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Zero Slop") },
                subtitle = { Text("Community labels for AI slop") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SlopGroup(null) {
                SlopToggle(
                    "Zero Slop", "Labels and votes from the Zero Slop community", cfg.enabled,
                ) { on -> if (on) explain = true else update { it.copy(enabled = false) } }
                Text(
                    "How it works: posts and accounts the community flagged get a coloured label. " +
                        "Tap one to see why, vote on it, or say whether a post is slop yourself.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                )
            }
            if (cfg.enabled) {
                SlopGroup("Labels") {
                    SlopToggle("Image labels", "Photos and videos the community scored as likely AI", cfg.imageLabels) { v -> update { it.copy(imageLabels = v) } }
                    SlopToggle("Profile alerts", "A notice on profiles of flagged accounts", cfg.profileAlerts) { v -> update { it.copy(profileAlerts = v) } }
                }
                SlopGroup("When slop is found") {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (cfg.action != SlopAction.Label) {
                            var t by remember(cfg.threshold) { mutableFloatStateOf(cfg.threshold.toFloat()) }
                            Text("For posts scoring at least ${t.toInt()}% AI", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                            Slider(
                                value = t, onValueChange = { t = it }, valueRange = 20f..100f, steps = 15,
                                onValueChangeFinished = { update { it.copy(threshold = t.toInt()) } },
                            )
                            Text(
                                "Known slop factories always count as 100%.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            SlopGroup("On your phone") {
                SlopToggle(
                    "Highlight bait phrases", "Underlines engagement bait in posts, using MaterialX's own rules. Nothing is sent.",
                    cfg.highlightBait,
                ) { v -> update { it.copy(highlightBait = v) } }
            }
            SlopGroup("About") {
                ListItem(
                    headlineContent = { Text("Zero Slop registry") },
                    supportingContent = { Text("The community's labels, maps and stats") },
                    trailingContent = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.padding(horizontal = 4.dp).heightIn(min = 56.dp)
                        .then(Modifier.clickableRow { uri.openUri(REGISTRY_URL) }),
                )
                ListItem(
                    headlineContent = { Text("Forget labels and my answers") },
                    supportingContent = { Text("Clears what this phone cached. What you already sent stays in the registry.") },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.padding(horizontal = 4.dp)
                        .then(Modifier.clickableRow { container.zeroSlop.clear(); nav.showMessage("Zero Slop data cleared") }),
                )
            }
            Text(
                "Zero Slop is a community project by woodrock (github.com/woodrock/zero-slop). MaterialX reads and adds to its " +
                    "registry with its own code; labels come from people and can be wrong.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(32.dp))
        }
    }

    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text("Zero Slop") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("A community list of accounts and posts that mass-produce AI content and engagement bait.")
                    Bullet("Posts and profiles get labels like \"Slop factory\" or \"82% AI\".")
                    Bullet("You can blur or hide flagged posts.")
                    Bullet("Vote on labels and mark posts as slop or not, to help everyone.")
                    Text("What's shared", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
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

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

@Composable
private fun SlopGroup(title: String?, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 12.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            }
            content()
        }
    }
}

@Composable
private fun SlopToggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked, onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}
