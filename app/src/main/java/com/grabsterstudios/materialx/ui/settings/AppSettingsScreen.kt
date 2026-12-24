package com.grabsterstudios.materialx.ui.settings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.net.toUri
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
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Block
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.automirrored.outlined.OpenInNew


import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.runtime.getValue
import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.network.EmbedLinks
import com.grabsterstudios.materialx.ui.common.BackgroundAccess
import com.grabsterstudios.materialx.ui.common.BackgroundAccessReason
import com.grabsterstudios.materialx.ui.nav.ComposerSettingsKey
import com.grabsterstudios.materialx.ui.nav.FeedSettingsKey
import com.grabsterstudios.materialx.ui.nav.LicensesKey
import com.grabsterstudios.materialx.ui.nav.ZeroSlopKey
import com.grabsterstudios.materialx.ui.report.LocalReport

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
    val container = LocalAppContainer.current
    val privacy by container.privacy.collectAsStateWithLifecycle()
    val push by container.settings.pushNotifications.collectAsStateWithLifecycle(true)
    var linksOn by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    // Re-read when coming back from the system screen.
    var background by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        linksOn = opensXLinks(ctx)
        background = BackgroundAccess.batteryUnrestricted(ctx)
        onPauseOrDispose {}
    }
    val embedHost by container.embedHost.collectAsStateWithLifecycle()
    var embedPicker by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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
                    Icons.Outlined.DynamicFeed, "Feed", "Posts, GIFs, photos and video",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                ) { onOpen(FeedSettingsKey) }
            }
            item {
                SettingsRow(
                    Icons.Outlined.EditNote, "Composer", "Writing posts and replies",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                ) { onOpen(ComposerSettingsKey) }
            }
            item {
                SettingsRow(
                    Icons.Outlined.Block, "Content & Ad Blocking", "Promoted posts, muted words and accounts",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                ) { onOpen(AdBlockKey) }
            }
            item {
                SettingsRow(
                    Icons.Outlined.SmartToy, "Zero Slop", "Community labels for AI slop and bait",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last,
                ) { onOpen(ZeroSlopKey) }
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
                    Icons.Outlined.Link, "Embed links", "Quickly copy embed links that work in chat apps like Discord or Telegram",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last,
                ) { embedPicker = true }
            }
            item { GroupLabel("Permissions") }
            item {
                SwitchRow(
                    Icons.Outlined.NotificationsActive, "Notifications", "Mentions, replies, likes and follows, checked every 15 minutes",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.First,
                    checked = push,
                ) { v ->
                    scope.launch { container.settings.setPushNotifications(v) }
                    // Turned on without what it needs: ask for both at once (D63).
                    if (v && !BackgroundAccess.allGranted(context)) {
                        container.backgroundAccessAsk.value = BackgroundAccessReason.Startup
                    }
                }
            }
            item {
                // Doze holds background work for hours otherwise: notification checks and posts this phone sends.
                SettingsRow(
                    Icons.Outlined.BatteryChargingFull, "Battery Optimizations",
                    if (background) "Off for MaterialX: checks and scheduled posts run on time" else "On: checks and posts scheduled on this phone can be late. Tap to turn off",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last,
                    onClick = if (background) null else ({ container.backgroundAccessAsk.value = BackgroundAccessReason.Startup }),
                )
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
                val n = container.accounts.state.collectAsStateWithLifecycle().value.accounts.size
                SettingsRow(
                    Icons.Outlined.SwitchAccount, "Accounts", if (n == 1) "1 account on this phone" else "$n accounts on this phone",
                    scheme.surfaceContainerHighest, scheme.onSurface, CircleShape, CardPosition.First,
                ) { onOpen(com.grabsterstudios.materialx.ui.nav.AccountsKey) }
            }
            item {
                SettingsRow(
                    Icons.Outlined.ManageAccounts, "X account settings", "Privacy, security, notifications and more, on x.com",
                    scheme.surfaceContainerHighest, scheme.onSurface, CircleShape, CardPosition.Last,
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
                    onClick = { onOpen(LicensesKey) },
                )
            }
            item {
                val report = LocalReport.current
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
        modifier = Modifier.padding(start = 12.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** A [SettingsRow]-style card with a switch; tapping anywhere on it toggles. */
@Composable
internal fun SwitchRow(
    icon: ImageVector, title: String, subtitle: String?,
    badge: Color, onBadge: Color, badgeShape: Shape, position: CardPosition,
    checked: Boolean, onChecked: (Boolean) -> Unit,
) {
    Surface(
        checked = checked, onCheckedChange = onChecked,
        color = MaterialTheme.colorScheme.surfaceContainer, shape = cardShape(position, 28.dp), modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(color = badge, contentColor = onBadge, shape = badgeShape, modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null) }
            }
            Column(Modifier.weight(1f).padding(start = 16.dp, end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Switch(checked = checked, onCheckedChange = null)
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
        Row(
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
    val providers = EmbedLinks.providers
    val isCustom = providers.none { it.first == current }
    var choice by remember { mutableStateOf(if (isCustom) "custom" else current) }
    var custom by remember { mutableStateOf(if (isCustom) current else "") }
    val customHost = EmbedLinks.normalizeHost(custom)
    val picked = if (choice == "custom") customHost else choice
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Embed links") },
        text = {
            Column {
                Text(
                    "Choose an embed service of your liking or add your own",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                (providers.map { it.first to it.second } + ("custom" to "Your own")).forEach { (key, label) ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium)
                            .selectable(choice == key, role = Role.RadioButton) { choice = key },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = choice == key, onClick = null)
                        Text(label, modifier = Modifier.padding(start = 12.dp))
                    }
                }
                if (choice == "custom") {
                    OutlinedTextField(
                        custom, { custom = it }, singleLine = true,
                        label = { Text("Host, e.g. embed.example.com") },
                        isError = custom.isNotBlank() && customHost == null,
                        supportingText = { if (custom.isNotBlank() && customHost == null) Text("That isn't a web address") },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { picked?.let(onPick) }, enabled = picked != null) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Whether Android sends x.com links to this app (the user allowed it under Open by default). */
internal fun opensXLinks(context: android.content.Context): Boolean = runCatching {
    val dvm = context.getSystemService(DomainVerificationManager::class.java)
    val state = dvm.getDomainVerificationUserState(context.packageName) ?: return false
    state.isLinkHandlingAllowed && state.hostToStateMap["x.com"].let {
        it == DomainVerificationUserState.DOMAIN_STATE_SELECTED ||
            it == DomainVerificationUserState.DOMAIN_STATE_VERIFIED
    }
}.getOrDefault(false)

/** The system's Open by default page for MaterialX, where links are allowed. */
internal fun openLinkSettings(context: android.content.Context) {
    runCatching {
        context.startActivity(
            Intent(android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, "package:${context.packageName}".toUri()),
        )
    }.onFailure {
        context.startActivity(
            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()),
        )
    }
}
