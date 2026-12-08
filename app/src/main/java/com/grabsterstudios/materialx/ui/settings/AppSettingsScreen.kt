package com.grabsterstudios.materialx.ui.settings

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
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Palette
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
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Settings") },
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
                    scheme.primaryContainer, scheme.onPrimaryContainer, MaterialShapes.Cookie9Sided.toShape(), CardPosition.First,
                ) { onOpen(AppearanceKey) }
            }
            item {
                SettingsRow(
                    Icons.Outlined.SpaceDashboard, "Navigation bar", "Pick and reorder your tabs",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, MaterialShapes.Clover4Leaf.toShape(), CardPosition.Middle,
                ) { onOpen(NavBarSettingsKey) }
            }
            item {
                SettingsRow(
                    Icons.Outlined.Block, "Ad blocking", "Promoted posts, muted words and accounts",
                    scheme.tertiaryContainer, scheme.onTertiaryContainer, MaterialShapes.Pentagon.toShape(), CardPosition.Last,
                ) { onOpen(AdBlockKey) }
            }
            item { GroupLabel("X account") }
            item {
                SettingsRow(
                    Icons.Outlined.ManageAccounts, "X account settings", "Privacy, security, notifications and more, on x.com",
                    scheme.surfaceContainerHighest, scheme.onSurface, MaterialShapes.Sunny.toShape(), CardPosition.Single,
                    trailing = Icons.AutoMirrored.Filled.OpenInNew,
                ) { onOpen(WebKey(X_SETTINGS_URL, "X settings")) }
            }
            item { GroupLabel("About") }
            item {
                SettingsRow(
                    Icons.Outlined.Info, "MaterialX", "Version ${BuildConfig.VERSION_NAME} · GPL-3.0",
                    scheme.surfaceContainerHighest, scheme.onSurface, MaterialShapes.Circle.toShape(), CardPosition.Single,
                    onClick = null,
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
