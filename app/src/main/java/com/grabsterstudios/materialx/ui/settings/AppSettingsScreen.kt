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
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.automirrored.outlined.OpenInNew


import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Gif
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.foundation.selection.selectable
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
    val autoplayGifs by container.autoplayGifs.collectAsState()
    val carousel by container.mediaCarousel.collectAsState()
    val actual by container.mediaActual.collectAsState()
    val pip by container.videoPip.collectAsState()
    val blur by container.motionBlur.collectAsState()
    var linksOn by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // Re-read when coming back from the system screen.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { linksOn = opensXLinks(ctx); onPauseOrDispose {} }
    val newPosts by container.settings.newPostsButton.collectAsState(true)
    val embedHost by container.embedHost.collectAsState()
    var embedPicker by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    if (embedPicker) {
        EmbedHostDialog(embedHost, onDismiss = { embedPicker = false }) { host ->
            embedPicker = false
            scope.launch { container.settings.setEmbedHost(host) }
        }
    }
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
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.First,
                    checked = shortenLong,
                ) { v -> scope.launch { container.settings.setShortenLongPosts(v) } }
            }
            item {
                SwitchRow(
                    Icons.Outlined.Gif, "Autoplay GIFs", "Play the GIF in the middle of the screen, muted",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                    checked = autoplayGifs,
                ) { v -> scope.launch { container.settings.setAutoplayGifs(v) } }
            }
            item {
                SwitchRow(
                    Icons.Outlined.ViewCarousel, "Photo carousel", "Posts with several photos show them as a swipeable carousel",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                    checked = carousel,
                ) { v -> scope.launch { container.settings.setMediaCarousel(v) } }
            }
            item {
                SwitchRow(
                    Icons.Outlined.AspectRatio, "Uncropped media", "Photos and videos keep their real shape, so you see all of them. The grid (carousel off) still crops",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                    checked = actual,
                ) { v -> scope.launch { container.settings.setMediaActual(v) } }
            }
            item {
                SwitchRow(
                    Icons.Outlined.PictureInPictureAlt, "Picture-in-picture", "Keep a playing video going in a small window when you leave the app",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                    checked = pip,
                ) { v -> scope.launch { container.settings.setVideoPip(v) } }
            }
            item {
                SwitchRow(
                    Icons.Outlined.BlurOn, "Motion blur", "Blur the feed a little while it moves fast",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                    checked = blur,
                ) { v -> scope.launch { container.settings.setMotionBlur(v) } }
            }
            item {
                SwitchRow(
                    Icons.Outlined.ArrowUpward, "New posts button", "Home offers new posts at the top when X has some for you",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last,
                    checked = newPosts,
                ) { v -> scope.launch { container.settings.setNewPostsButton(v) } }
            }
            item { GroupLabel("Links and sharing") }
            item {
                SettingsRow(
                    Icons.AutoMirrored.Outlined.OpenInNew, "Open X links in MaterialX",
                    if (linksOn) "On: x.com and twitter.com links from other apps open here" else "Off: tap, then Add link and tick x.com and twitter.com",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.First,
                ) { openLinkSettings(context) }
            }
            item {
                SettingsRow(
                    Icons.Outlined.Link, "Embed links", "Copy embed link uses $embedHost: posts unfurl in Discord, Telegram…",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last,
                ) { embedPicker = true }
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

/** Pick the host "Copy embed link" uses: a popular one, or your own. */
@Composable
private fun EmbedHostDialog(current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val providers = com.grabsterstudios.materialx.network.EmbedLinks.providers
    val isCustom = providers.none { it.first == current }
    var choice by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(if (isCustom) "custom" else current) }
    var custom by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(if (isCustom) current else "") }
    val customHost = com.grabsterstudios.materialx.network.EmbedLinks.normalizeHost(custom)
    val picked = if (choice == "custom") customHost else choice
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Embed links") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(
                    "Copy embed link gives a link that shows the post's text and media when pasted in chat apps.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                (providers.map { it.first to it.second } + ("custom" to "Your own")).forEach { (key, label) ->
                    androidx.compose.foundation.layout.Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium)
                            .selectable(choice == key, role = androidx.compose.ui.semantics.Role.RadioButton) { choice = key },
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.RadioButton(selected = choice == key, onClick = null)
                        Text(label, modifier = Modifier.padding(start = 12.dp))
                    }
                }
                if (choice == "custom") {
                    androidx.compose.material3.OutlinedTextField(
                        custom, { custom = it }, singleLine = true,
                        label = { Text("Host, e.g. embed.example.com") },
                        isError = custom.isNotBlank() && customHost == null,
                        supportingText = { if (custom.isNotBlank() && customHost == null) Text("That isn't a web address") },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { picked?.let(onPick) }, enabled = picked != null) { Text("Save") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Whether Android sends x.com links to this app (the user allowed it under Open by default). */
internal fun opensXLinks(context: android.content.Context): Boolean = runCatching {
    val dvm = context.getSystemService(android.content.pm.verify.domain.DomainVerificationManager::class.java)
    val state = dvm.getDomainVerificationUserState(context.packageName) ?: return false
    state.isLinkHandlingAllowed && state.hostToStateMap["x.com"].let {
        it == android.content.pm.verify.domain.DomainVerificationUserState.DOMAIN_STATE_SELECTED ||
            it == android.content.pm.verify.domain.DomainVerificationUserState.DOMAIN_STATE_VERIFIED
    }
}.getOrDefault(false)

/** The system's Open by default page for MaterialX, where links are allowed. */
internal fun openLinkSettings(context: android.content.Context) {
    runCatching {
        context.startActivity(
            android.content.Intent(android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, android.net.Uri.parse("package:${context.packageName}")),
        )
    }.onFailure {
        context.startActivity(
            android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}")),
        )
    }
}
