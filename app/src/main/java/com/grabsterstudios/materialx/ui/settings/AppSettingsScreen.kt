package com.grabsterstudios.materialx.ui.settings

import androidx.compose.foundation.shape.CircleShape

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.grabsterstudios.materialx.BuildConfig
import com.grabsterstudios.materialx.ui.nav.AdBlockKey
import com.grabsterstudios.materialx.ui.nav.AppearanceKey
import com.grabsterstudios.materialx.ui.nav.NavBarSettingsKey
import com.grabsterstudios.materialx.ui.nav.WebKey
import com.grabsterstudios.materialx.ui.post.CardPosition
import com.grabsterstudios.materialx.ui.post.cardShape

/** URL of X's own account settings, shown chromeless in a WebView (only the app's bars show). */
const val X_SETTINGS_URL = "https://x.com/settings"

/**
 * The app's own settings hub. X's account settings (privacy, security, notifications...) are a
 * separate entry that opens x.com/settings stripped of X's navigation.
 */
@Composable
fun AppSettingsScreen(onOpen: (NavKey) -> Unit, onBack: () -> Unit) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val scheme = MaterialTheme.colorScheme
    val container = com.grabsterstudios.materialx.LocalAppContainer.current
    val privacy by container.privacy.collectAsState()
    val push by container.settings.pushNotifications.collectAsState(true)
    val shortenLong by container.shortenLongPosts.collectAsState()
    val countText by container.settings.composerCountText.collectAsState(true)
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("App Settings") },
                subtitle = { Text("MaterialX ${BuildConfig.VERSION_NAME}") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item { GroupLabel("App") }
            item {
                SettingsRow(
                    Icons.Outlined.Palette, "Appearance", "Colors, dark mode, motion",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.First,
                ) { onOpen(AppearanceKey) }
            }
            item {
                SettingsRow(
                    Icons.Outlined.SpaceDashboard, "Navigation bar", "Pick and reorder your tabs",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                ) { onOpen(NavBarSettingsKey) }
            }
            item {
                SettingsRow(
                    Icons.Outlined.Block, "Ad blocking", "Promoted posts, muted words and accounts",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                ) { onOpen(AdBlockKey) }
            }
            item {
                SettingsRow(
                    Icons.Outlined.SmartToy, "Zero Slop", "Community labels for AI slop and bait",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last,
                ) { onOpen(com.grabsterstudios.materialx.ui.nav.ZeroSlopKey) }
            }
            item { GroupLabel("Reading") }
            item {
                SwitchRow(
                    Icons.AutoMirrored.Outlined.ShortText, "Shorten long posts", "Show the first lines in lists, with Show more",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Single,
                    checked = shortenLong,
                ) { v -> scope.launch { container.settings.setShortenLongPosts(v) } }
            }
            item { GroupLabel("Writing") }
            item {
                SwitchRow(
                    Icons.Outlined.Pin, "Characters left", "Show the count next to the progress ring while writing",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Single,
                    checked = countText,
                ) { v -> scope.launch { container.settings.setComposerCountText(v) } }
            }
            item { GroupLabel("Notifications") }
            item {
                SwitchRow(
                    Icons.Outlined.NotificationsActive, "Notifications", "Mentions, replies, likes and follows, checked every 15 minutes",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Single,
                    checked = push,
                ) { v ->
                    scope.launch { container.settings.setPushNotifications(v) }
                    // Turned on without the system permission: send the user to the app's notification settings.
                    if (v && !com.grabsterstudios.materialx.data.XNotifications.canPost(context)) {
                        context.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    }
                }
            }
            item { GroupLabel("Privacy") }
            item {
                SwitchRow(
                    Icons.Outlined.LinkOff, "Clean links", "Remove tracking tags from links you copy, share or open",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.First,
                    checked = privacy.cleanLinks,
                ) { v -> scope.launch { container.settings.updatePrivacy { it.copy(cleanLinks = v) } } }
            }
            item {
                SwitchRow(
                    Icons.Outlined.Shield, "Block trackers", "Stop X's telemetry and ad trackers in web pages",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last,
                    checked = privacy.blockTrackers,
                ) { v -> scope.launch { container.settings.updatePrivacy { it.copy(blockTrackers = v) } } }
            }
            item { GroupLabel("X account") }
            item {
                SettingsRow(
                    Icons.Outlined.ManageAccounts, "X account settings", "Privacy, security, notifications and more, on x.com",
                    scheme.surfaceContainerHighest, scheme.onSurface, CircleShape, CardPosition.Single,
                    trailing = Icons.AutoMirrored.Filled.OpenInNew,
                ) { onOpen(WebKey(X_SETTINGS_URL, "X settings")) }
            }
            item { GroupLabel("About") }
            item {
                SettingsRow(
                    Icons.Outlined.Info, "MaterialX", "Version ${BuildConfig.VERSION_NAME} · GPL-3.0",
                    scheme.surfaceContainerHighest, scheme.onSurface, CircleShape, CardPosition.First,
                    onClick = null,
                )
            }
            item {
                SettingsRow(
                    Icons.Outlined.Description, "Open-source licences", "The app, the Allo typeface, Zero Slop",
                    scheme.surfaceContainerHighest, scheme.onSurface, CircleShape, CardPosition.Middle,
                    onClick = { onOpen(com.grabsterstudios.materialx.ui.nav.LicensesKey) },
                )
            }
            item {
                val report = com.grabsterstudios.materialx.ui.report.LocalReport.current
                SettingsRow(
                    Icons.Outlined.BugReport, "Report a problem", "Anonymous, and you choose what's included",
                    scheme.surfaceContainerHighest, scheme.onSurface, CircleShape, CardPosition.Last,
                    onClick = { report.start(null) },
                )
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

@Composable
internal fun GroupLabel(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 12.dp, top = 20.dp, bottom = 8.dp),
    )
}

/** A [SettingsRow]-style card with a switch; tapping anywhere on it toggles. */
@Composable
internal fun SwitchRow(
    icon: ImageVector, title: String, subtitle: String,
    badge: Color, onBadge: Color, badgeShape: Shape, position: CardPosition,
    checked: Boolean, onChecked: (Boolean) -> Unit,
) {
    Surface(
        checked = checked, onCheckedChange = onChecked,
        color = MaterialTheme.colorScheme.surfaceContainer, shape = cardShape(position, 28.dp), modifier = Modifier.fillMaxWidth(),
    ) {
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(color = badge, contentColor = onBadge, shape = badgeShape, modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null) }
            }
            Column(Modifier.weight(1f).padding(start = 16.dp, end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.Switch(checked = checked, onCheckedChange = null)
        }
    }
}

/** A large settings row on a connected tonal card, with an icon in an expressive shape. */
@Composable
internal fun SettingsRow(
    icon: ImageVector, title: String, subtitle: String?,
    badge: Color, onBadge: Color, badgeShape: Shape, position: CardPosition,
    trailing: ImageVector? = null,
    onClick: (() -> Unit)?,
) {
    val shape = cardShape(position, 28.dp)
    val content: @Composable () -> Unit = {
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(color = badge, contentColor = onBadge, shape = badgeShape, modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null) }
            }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            trailing?.let { Icon(it, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceContainer, shape = shape, modifier = Modifier.fillMaxWidth()) { content() }
    } else {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = shape, modifier = Modifier.fillMaxWidth()) { content() }
    }
}
