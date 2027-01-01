package com.grabsterstudios.materialx.ui.settings

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.designsystem.Space
import com.grabsterstudios.materialx.ui.common.SectionHeading
import com.grabsterstudios.materialx.ui.common.scrollTarget
import com.grabsterstudios.materialx.ui.nav.LocalPaneRole
import com.grabsterstudios.materialx.ui.nav.LocalSettingBeside
import com.grabsterstudios.materialx.ui.post.CardPosition
import com.grabsterstudios.materialx.ui.post.cardShape

/** The parts every settings page is made of (D101): one page, one row, one card. */

/** A settings page: a large title that tucks away over groups of connected cards. */
@Composable
internal fun SettingsPage(
    title: String, subtitle: String?, onBack: () -> Unit,
    /** Settings itself, on the left when side by side: it always has a way back. */
    root: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    scrolls: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val surface = MaterialTheme.colorScheme.surface
    // Beside Settings its Back does the same, so this page has none. Kept while the page slides away.
    val setting = LocalSettingBeside.current
    val beside = remember(LocalPaneRole.current) { setting != null }
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                modifier = Modifier.padding(horizontal = Space.page),
                title = { Text(title) },
                subtitle = subtitle?.let { { Text(it) } },
                navigationIcon = {
                    if (root || !beside) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = actions,
                // The page is a column on wide screens: a bar in its own colour would be a box in the middle.
                colors = TopAppBarDefaults.topAppBarColors(containerColor = surface, scrolledContainerColor = surface),
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).scrollTarget(state), state,
            userScrollEnabled = scrolls,
            contentPadding = PaddingValues(start = Space.page, end = Space.page, bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.xxs),
            content = content,
        )
    }
}

@Composable
internal fun GroupLabel(text: String) = SectionHeading(text, start = Space.m)

/** Plain text under or between the cards, in line with the text in them. */
@Composable
internal fun SettingsNote(text: String) = Text(
    text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = Space.m, vertical = Space.s),
)

/** A card for anything that isn't a row: a choice, a slider, a sample. */
@Composable
internal fun SettingsCard(position: CardPosition, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainer, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = color, shape = cardShape(position, 28.dp), modifier = modifier.fillMaxWidth()) {
        Column(
            Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()).padding(Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.m), content = content,
        )
    }
}

/** What's inside a settings card: a round picture, two lines, and something at the end. */
@Composable
internal fun SettingsRowContent(
    title: String, subtitle: String?, modifier: Modifier = Modifier, faded: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    titleLines: Int = Int.MAX_VALUE, subtitleLines: Int = Int.MAX_VALUE,
    leading: (@Composable () -> Unit)? = null, trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT).padding(Space.m),
        horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = faded, maxLines = subtitleLines, overflow = TextOverflow.Ellipsis) }
        }
        trailing?.invoke(this)
    }
}

/** The round icon at the start of a row. */
@Composable
internal fun SettingsBadge(icon: ImageVector, color: Color, onColor: Color, shape: Shape = CircleShape, description: String? = null) {
    Surface(color = color, contentColor = onColor, shape = shape, modifier = Modifier.size(48.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, description) }
    }
}

/** A [SettingsRow] with a switch; tapping anywhere on it toggles. */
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
        SettingsRowContent(
            title, subtitle, leading = { SettingsBadge(icon, badge, onBadge, badgeShape) },
            trailing = { Switch(checked = checked, onCheckedChange = null) },
        )
    }
}

/** A row that opens something. [open]: its page is the one showing beside Settings. */
@Composable
internal fun SettingsRow(
    icon: ImageVector, title: String, subtitle: String?,
    badge: Color, onBadge: Color, badgeShape: Shape, position: CardPosition,
    trailing: ImageVector? = null,
    open: Boolean = false,
    onClick: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = cardShape(position, 28.dp)
    val faded = if (open) scheme.onSecondaryContainer else scheme.onSurfaceVariant
    val content: @Composable () -> Unit = {
        SettingsRowContent(
            title, subtitle, faded = faded,
            leading = { SettingsBadge(icon, if (open) scheme.primary else badge, if (open) scheme.onPrimary else onBadge, badgeShape) },
            trailing = trailing?.let { { Icon(it, null, tint = faded) } },
        )
    }
    val color = if (open) scheme.secondaryContainer else scheme.surfaceContainer
    val on = if (open) scheme.onSecondaryContainer else scheme.onSurface
    if (onClick != null) {
        Surface(
            onClick = onClick, color = color, contentColor = on, shape = shape,
            modifier = Modifier.fillMaxWidth().then(if (open) Modifier.semantics { selected = true } else Modifier),
        ) { content() }
    } else Surface(color = color, contentColor = on, shape = shape, modifier = Modifier.fillMaxWidth()) { content() }
}

/** A picture's 48dp and 16dp around it. */
internal val ROW_HEIGHT = 80.dp

/** One choice of a list in a dialog. */
@Composable
internal fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium).selectable(selected, role = Role.RadioButton, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label)
    }
}
