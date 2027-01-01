package com.grabsterstudios.materialx.ui.settings

import com.grabsterstudios.materialx.ui.nav.ReportKey
import com.grabsterstudios.materialx.ui.nav.LocalSettingBeside
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.net.toUri
import androidx.compose.foundation.shape.CircleShape

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Block
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.automirrored.outlined.OpenInNew


import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.runtime.getValue
import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.grabsterstudios.materialx.BuildConfig
import com.grabsterstudios.materialx.ui.nav.AdBlockKey
import com.grabsterstudios.materialx.ui.nav.AppearanceKey
import com.grabsterstudios.materialx.ui.nav.NavBarSettingsKey
import com.grabsterstudios.materialx.ui.nav.SidebarSettingsKey
import androidx.compose.material.icons.automirrored.outlined.MenuOpen
import com.grabsterstudios.materialx.ui.nav.WebKey
import com.grabsterstudios.materialx.ui.post.CardPosition
import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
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
    val scheme = MaterialTheme.colorScheme
    val container = LocalAppContainer.current
    val privacy by container.privacy.collectAsStateWithLifecycle()
    val push by container.settings.pushNotifications.collectAsStateWithLifecycle(true)
    val autoRead by container.settings.notificationsAutoRead.collectAsStateWithLifecycle(true)
    val markAll by container.settings.notificationsMarkAll.collectAsStateWithLifecycle(true)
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
    val beside = LocalSettingBeside.current
    val wide = com.grabsterstudios.materialx.ui.shell.LocalWideShell.current
    SettingsPage("App Settings", "MaterialX ${BuildConfig.VERSION_NAME}", onBack, root = true) {
        item { GroupLabel("App") }
        item {
            SettingsRow(
                Icons.Outlined.Palette, "Appearance", "Colors, dark mode, motion",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.First, open = beside == AppearanceKey,
            ) { onOpen(AppearanceKey) }
        }
        item {
            SettingsRow(
                Icons.Outlined.SpaceDashboard, "Navigation bar", "Pick and reorder your tabs",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle, open = beside == NavBarSettingsKey,
            ) { onOpen(NavBarSettingsKey) }
        }
        // A phone has no sidebar.
        if (wide) item {
            SettingsRow(
                Icons.AutoMirrored.Outlined.MenuOpen, "Sidebar", "Pick and reorder its pages",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle, open = beside == SidebarSettingsKey,
            ) { onOpen(SidebarSettingsKey) }
        }
        item {
            SettingsRow(
                Icons.Outlined.DynamicFeed, "Feed", "Posts, GIFs, photos and video",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle, open = beside == FeedSettingsKey,
            ) { onOpen(FeedSettingsKey) }
        }
        item {
            SettingsRow(
                Icons.Outlined.EditNote, "Composer", "Writing posts and replies",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle, open = beside == ComposerSettingsKey,
            ) { onOpen(ComposerSettingsKey) }
        }
        item {
            SettingsRow(
                Icons.Outlined.Block, "Content & Ad Blocking", "Promoted posts, muted words and accounts",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle, open = beside == AdBlockKey,
            ) { onOpen(AdBlockKey) }
        }
        item {
            SettingsRow(
                Icons.Outlined.SmartToy, "Zero Slop", "Community labels for AI slop and bait",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last, open = beside == ZeroSlopKey,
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
        item { GroupLabel("Notifications page") }
        item {
            SwitchRow(
                Icons.Outlined.Visibility, "Mark as read when seen", "Off: they stay new until you open them or mark them all",
                scheme.tertiaryContainer, scheme.onTertiaryContainer, CircleShape, CardPosition.First,
                checked = autoRead,
            ) { v -> scope.launch { container.settings.setNotificationsAutoRead(v) } }
        }
        item {
            SwitchRow(
                Icons.Outlined.DoneAll, "Mark all as read button", null,
                scheme.tertiaryContainer, scheme.onTertiaryContainer, CircleShape, CardPosition.Last,
                checked = markAll,
            ) { v -> scope.launch { container.settings.setNotificationsMarkAll(v) } }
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
                scheme.surfaceContainerHighest, scheme.onSurface, CircleShape, CardPosition.First, open = beside == com.grabsterstudios.materialx.ui.nav.AccountsKey,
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
                scheme.surfaceContainerHighest, scheme.onSurface, CircleShape, CardPosition.Middle, open = beside == LicensesKey,
                onClick = { onOpen(LicensesKey) },
            )
        }
        item {
            val report = LocalReport.current
            SettingsRow(
                Icons.Outlined.BugReport, "Report a problem", "Anonymous, and you choose what's included",
                scheme.surfaceContainerHighest, scheme.onSurface, CircleShape, CardPosition.Last, open = beside == ReportKey,
                onClick = { report.start(null) },
            )
        }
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
                    RadioRow(label, choice == key) { choice = key }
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
