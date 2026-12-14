package com.grabsterstudios.materialx.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.data.StoredAccount
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.post.CardPosition
import com.grabsterstudios.materialx.ui.post.cardShape
import kotlinx.coroutines.launch

/** Opens the add-account login (the shell provides it). */
val LocalAddAccount = androidx.compose.runtime.staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Every account signed in on this phone, each with its own Sign out (D71), and Add account.
 * Signing out ends the session on X too.
 */
@Composable
fun AccountsScreen(onAddAccount: () -> Unit, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val state by container.accounts.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    var asking by remember { mutableStateOf<StoredAccount?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    val nav = LocalNavigator.current
    SettingsPage("Accounts", "Signed in on this phone", onBack) {
        item { GroupLabel("Accounts") }
        val all = state.accounts
        all.forEachIndexed { i, a ->
            item(a.id) {
                val position = when {
                    all.size == 1 -> CardPosition.First
                    i == 0 -> CardPosition.First
                    else -> CardPosition.Middle
                }
                AccountRow(a, active = a.id == state.active?.id, busy = busy == a.id, position = position) { asking = a }
            }
        }
        item {
            SettingsRow(
                Icons.Outlined.PersonAdd, "Add account", null,
                scheme.primary, scheme.onPrimary, CircleShape, CardPosition.Last,
            ) { onAddAccount() }
        }
    }
    asking?.let { a ->
        SignOutDialog(a.handle, onDismiss = { asking = null }) {
            asking = null
            busy = a.id
            container.appScope.launch {
                container.signOut(a.id)
                busy = null
                nav.showMessage("Signed out @${a.handle ?: a.id}")
            }
        }
    }
}

@Composable
private fun AccountRow(a: StoredAccount, active: Boolean, busy: Boolean, position: CardPosition, onSignOut: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surfaceContainer, shape = cardShape(position, 28.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = scheme.surfaceContainerHighest, modifier = Modifier.size(44.dp)) {
                if (a.avatarUrl != null) AsyncImage(a.avatarUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Box(contentAlignment = Alignment.Center) { Text((a.name ?: a.handle ?: "?").take(1), style = MaterialTheme.typography.titleMedium) }
            }
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(a.name ?: a.handle ?: a.id, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    (a.handle?.let { "@$it" } ?: "") + if (active) " · Using now" else "",
                    style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (busy) LoadingIndicator(Modifier.size(48.dp))
            else OutlinedButton(onClick = onSignOut, modifier = Modifier.heightIn(min = 48.dp)) { Text("Sign out") }
        }
    }
}

/** "Sign out @x?": what goes with it, asked before every sign out (D71). */
@Composable
fun SignOutDialog(handle: String?, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.AutoMirrored.Outlined.Logout, null) },
        title = { Text("Sign out ${handle?.let { "@$it" } ?: "this account"}?") },
        text = {
            Text(
                "This also ends the session on X, so you'll need your password to sign in again. " +
                    "Posts kept offline for it are deleted; drafts stay on the phone.",
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Sign out", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
