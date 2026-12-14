package com.grabsterstudios.materialx.ui.shell

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ManageAccounts
import com.grabsterstudios.materialx.ui.nav.AppSettingsKey
import com.grabsterstudios.materialx.ui.nav.CommunitiesKey
import com.grabsterstudios.materialx.ui.nav.ListsKey
import com.grabsterstudios.materialx.ui.settings.X_SETTINGS_URL
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.combinedClickable
import androidx.navigation3.runtime.NavKey
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.nav.BookmarksKey
import com.grabsterstudios.materialx.ui.nav.ProfileKey
import com.grabsterstudios.materialx.ui.nav.WebKey
import com.grabsterstudios.materialx.ui.post.Avatar
import com.grabsterstudios.materialx.ui.post.VerifiedBadge

/** Account card + switcher, then the official app's drawer order, then MaterialX's own settings. */
@Composable
fun AppDrawer(onOpen: (NavKey) -> Unit, onLogout: () -> Unit, onAddAccount: () -> Unit, onReport: () -> Unit = {}) {
    val container = LocalAppContainer.current
    val viewer by container.viewer.collectAsStateWithLifecycle()
    val accounts by container.accounts.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    // Until X answers (offline), the account as last seen, from the switcher's cache.
    val shown = viewer ?: accounts.active?.takeIf { it.handle != null }?.let {
        com.grabsterstudios.materialx.model.User(it.id, it.handle!!, it.name ?: it.handle, avatarUrl = it.avatarUrl)
    }
    val handle = shown?.handle
    // Sign out asks first (D71): the active account from "Log out", others by holding their avatar.
    var confirmActive by remember { mutableStateOf(false) }
    var signingOut by remember { mutableStateOf<com.grabsterstudios.materialx.data.StoredAccount?>(null) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    if (confirmActive) com.grabsterstudios.materialx.ui.settings.SignOutDialog(handle, onDismiss = { confirmActive = false }) {
        confirmActive = false; onLogout()
    }
    signingOut?.let { a ->
        com.grabsterstudios.materialx.ui.settings.SignOutDialog(a.handle, onDismiss = { signingOut = null }) {
            signingOut = null
            container.appScope.launch { container.signOut(a.id) }
        }
    }
    ModalDrawerSheet(drawerShape = RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
            ) {
                Column(Modifier.padding(20.dp)) {
                    shown?.let { u ->
                        Avatar(u, 64.dp, clickable = false)
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(u.name, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            VerifiedBadge(u.verification)
                        }
                        Text("@${u.handle}", style = MaterialTheme.typography.labelLarge)
                        // Counts only once X has answered (the cached account has none).
                        if (viewer != null) Spacer(Modifier.height(10.dp))
                        if (viewer != null) Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(compactCount(u.followingCount, true)) }
                                append(" Following   ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(compactCount(u.followersCount, true)) }
                                append(" Followers")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } ?: Box(Modifier.height(64.dp), contentAlignment = Alignment.CenterStart) { LoadingIndicator() }

                    // Other accounts as tap-to-switch avatars, then "add".
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        accounts.accounts.filter { it.id != accounts.active?.id }.forEach { a ->
                            Box {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier.size(48.dp).clip(CircleShape).combinedClickable(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                        scope.launch { container.switchAccount(a.id) }
                                    },
                                    onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuFor = a.id },
                                ),
                            ) {
                                if (a.avatarUrl != null) {
                                    AsyncImage(a.avatarUrl, "Switch to @${a.handle ?: a.id}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Box(contentAlignment = Alignment.Center) { Text((a.name ?: a.handle ?: "?").take(1), style = MaterialTheme.typography.titleMedium) }
                                }
                            }
                            DropdownMenu(menuFor == a.id, { menuFor = null }, shape = MaterialTheme.shapes.large) {
                                DropdownMenuItem(
                                    text = { Text("Switch to @${a.handle ?: a.id}") },
                                    leadingIcon = { Icon(Icons.Outlined.SwitchAccount, null) },
                                    onClick = { menuFor = null; scope.launch { container.switchAccount(a.id) } },
                                )
                                DropdownMenuItem(
                                    text = { Text("Sign out @${a.handle ?: a.id}") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Logout, null) },
                                    onClick = { menuFor = null; signingOut = a },
                                )
                            }
                            }
                        }
                        FilledTonalIconButton(
                            onClick = onAddAccount,
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier.size(48.dp),
                        ) { Icon(Icons.Outlined.PersonAdd, "Add account") }
                    }
                }
            }
            Item("Profile", Icons.Outlined.Person) { handle?.let { onOpen(ProfileKey(it)) } }
            Item("Premium", Icons.Outlined.WorkspacePremium) { onOpen(WebKey("https://x.com/i/premium_sign_up", "Premium")) }
            Item("Bookmarks", Icons.Outlined.BookmarkBorder) { onOpen(BookmarksKey) }
            Item("Communities", Icons.Outlined.Groups) { onOpen(CommunitiesKey) }
            Item("Lists", Icons.AutoMirrored.Outlined.ListAlt) { onOpen(ListsKey) }
            Item("Spaces", Icons.Outlined.Mic) { onOpen(com.grabsterstudios.materialx.ui.nav.SpacesKey) }
            HorizontalDivider(Modifier.padding(vertical = 8.dp, horizontal = 16.dp))
            Item("App Settings", Icons.Outlined.Settings) { onOpen(AppSettingsKey) }
            Item("X account settings", Icons.Outlined.ManageAccounts) { onOpen(WebKey(X_SETTINGS_URL, "X settings")) }
            Item("Report a problem", Icons.Outlined.BugReport, onClick = onReport)
            HorizontalDivider(Modifier.padding(vertical = 8.dp, horizontal = 16.dp))
            Item(if (shown != null) "Log out @${shown.handle}" else "Log out", Icons.AutoMirrored.Outlined.Logout) { confirmActive = true }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Item(label: String, icon: ImageVector, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label, style = MaterialTheme.typography.titleMedium) },
        icon = { Icon(icon, null) },
        selected = false,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 56.dp),
    )
}
