package com.grabsterstudios.materialx.ui.shell

import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.designsystem.LocalBrandInk
import com.grabsterstudios.materialx.ui.compose.AccountPicture
import com.grabsterstudios.materialx.ui.compose.LocalCompose
import com.grabsterstudios.materialx.ui.compose.asUser
import com.grabsterstudios.materialx.ui.nav.Tab
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.floor

/**
 * The sidebar of a wide screen (D93, D96, D103), in three parts: the open/close button and Post
 * below the status bar, your picture and Settings above the navigation bar, and your pages between
 * them. The first [pinned] of those always stay in view; the rest scrolls under a line ([sidebarFit]).
 *
 * Collapsed or open, each icon keeps its place: opening only widens the sidebar and brings in the
 * labels. It is always laid out at its open width, so nothing but the edge and the labels change
 * while it moves. [open]: 0 collapsed, 1 open; read while laying out and drawing only.
 */
@Composable
internal fun SidebarContent(
    open: () -> Float, expanded: Boolean, tabs: List<Tab>, pinned: Int, selected: Tab, settingsOpen: Boolean,
    onToggle: () -> Unit, onSelect: (Tab) -> Unit, onSettings: () -> Unit, onCompose: () -> Unit,
    onAddAccount: () -> Unit, onSignOut: () -> Unit,
) {
    val badge = LocalNotificationBadge.current
    val bars = sidebarBars()
    val page: @Composable (Tab) -> Unit = { t ->
        val on = !settingsOpen && t == selected
        Item(t.label, open, expanded, SLOT, on, { onSelect(t) }, if (t == Tab.Notifications) badge else 0) {
            TabIcon(t, on, badge = false, described = false)
        }
    }
    val top: @Composable () -> Unit = {
        Column(Modifier.padding(top = bars.calculateTopPadding() + Space.xs)) { SidebarTop(open, expanded, onToggle, onCompose) }
    }
    val bottom: @Composable () -> Unit = {
        Column(Modifier.padding(bottom = bars.calculateBottomPadding() + Space.xs)) {
            SidebarAccount(open, onAddAccount, onSignOut)
            // Its pill ends as far from the edge as the button at the top.
            Box(Modifier.padding(vertical = 2.dp)) {
                Item("Settings", open, expanded, SLOT - 4.dp, settingsOpen, onSettings) {
                    Icon(if (settingsOpen) Icons.Filled.Settings else Icons.Outlined.Settings, null)
                }
            }
        }
    }
    val list = rememberLazyListState()
    BoxWithConstraints(Modifier.width(sidebarWidth()).fillMaxHeight()) {
        if (maxHeight < LOW) {
            // No room for three parts: one list that scrolls.
            Column(Modifier.nestedScroll(KeepScroll).verticalScroll(rememberScrollState())) {
                top()
                Spacer(Modifier.height(Space.s))
                tabs.forEachIndexed { i, t ->
                    if (i == pinned && i > 0) Line(open)
                    page(t)
                }
                Spacer(Modifier.height(Space.s))
                bottom()
            }
        } else SubcomposeLayout { constraints ->
            val loose = constraints.copy(minHeight = 0)
            val t = subcompose("top", top).single().measure(loose)
            val b = subcompose("bottom", bottom).single().measure(loose)
            val room = constraints.maxHeight - t.height - b.height
            val fit = sidebarFit(room.toDp().value, pinned, tabs.size)
            val m = subcompose("pages") { Pages(tabs, fit, selected, open, list, page) }.single().measure(loose)
            layout(constraints.maxWidth, constraints.maxHeight) {
                // As much air above the pages as below them.
                m.place(0, t.height + (room - m.height) / 2)
                t.place(0, 0)
                b.place(0, constraints.maxHeight - b.height)
            }
        }
    }
}

/** The middle part: the pages that stay, a line, and the ones that scroll. */
@Composable
private fun Pages(tabs: List<Tab>, fit: SidebarFit, selected: Tab, open: () -> Float, list: LazyListState, page: @Composable (Tab) -> Unit) = Column {
    val more = tabs.drop(fit.stay)
    tabs.take(fit.stay).forEach { key(it) { page(it) } }
    if (more.isEmpty()) return@Column
    if (fit.stay > 0) Line(open)
    // A new order from Settings: stay where it was instead of following the page that moved.
    val before = remember { arrayOf(more) }
    if (before[0] != more) {
        before[0] = more
        list.holdPlace()
    }
    ShowSelected(list, more.indexOf(selected), more, fit.rows)
    LazyColumn(
        Modifier.height(SLOT * fit.rows).nestedScroll(KeepScroll).fadesAtEnds(list), list,
        flingBehavior = rememberSnapFlingBehavior(list, SnapToPages),
        // With nothing to scroll here, a drag is left for the timeline.
        userScrollEnabled = list.canScrollForward || list.canScrollBackward,
    ) { items(more, key = { it.name }) { page(it) } }
}

/** Between the pages that stay and the ones that scroll; it grows with the sidebar. */
@Composable
private fun Line(open: () -> Float) = HorizontalDivider(
    Modifier.padding(start = INSET, top = Space.s, bottom = Space.s).layout { measurable, constraints ->
        val w = lerp(ITEM.roundToPx(), constraints.maxWidth - INSET.roundToPx(), open().coerceIn(0f, 1f))
        val p = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
        layout(w, p.height) { p.place(0, 0) }
    },
)

/** The system bars' room, never less at the bottom than at the top. */
@Composable
private fun sidebarBars(): PaddingValues {
    val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val top = bars.calculateTopPadding()
    return PaddingValues(top = top, bottom = maxOf(top, bars.calculateBottomPadding()))
}

/** The middle of the sidebar: [stay] pages that never scroll, and room for [rows] of the others. */
internal data class SidebarFit(val stay: Int, val rows: Float)

/**
 * How the pages share the [room] (dp) between the other two parts, with some air left at both ends.
 * When they don't all fit, half a page peeks out at the bottom to show there's more. Only when even
 * the [pinned] ones don't fit, the last of those scroll with the rest.
 */
internal fun sidebarFit(room: Float, pinned: Int, pages: Int): SidebarFit {
    val slot = SLOT.value
    val line = 1 + 2 * Space.s.value
    val use = room - 2 * Space.m.value
    val stay = pinned.coerceIn(0, pages)
    if (pages * slot + (if (stay in 1..<pages) line else 0f) <= use) return SidebarFit(stay, (pages - stay).toFloat())
    val fixed = minOf(stay, ((use - line - 1.5f * slot) / slot).toInt()).coerceAtLeast(0)
    val left = (use - fixed * slot - if (fixed > 0) line else 0f) / slot
    return SidebarFit(fixed, (floor(left - 0.5f) + 0.5f).coerceIn(0.5f, (pages - fixed).toFloat()))
}

/** How many pinned pages have room on this screen. */
@Composable
internal fun pinnedRoom(): Int {
    val height = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val bars = sidebarBars()
    val parts = bars.calculateTopPadding() + bars.calculateBottomPadding() + (Space.xs + SLOT) * 4
    return if (height < LOW) 0 else sidebarFit((height - parts).value, Tab.entries.size, Tab.entries.size + 1).stay
}

/** Comes to rest with a page at the top, or with the last one at the bottom. */
internal object SnapToPages : SnapPosition {
    override fun position(layoutSize: Int, itemSize: Int, beforeContentPadding: Int, afterContentPadding: Int, itemIndex: Int, itemCount: Int): Int =
        (layoutSize - (itemCount - itemIndex) * itemSize).coerceAtLeast(0)
}

/** The first page to show so the one at [at] is in view; [first] and [rows] are what shows now. */
internal fun sidebarFirst(at: Int, first: Int, rows: Int): Int = when {
    at < first -> at
    at >= first + rows -> at - rows + 1
    else -> first
}

/** Keeps the open page in view: on opening, when it changes, and when the order or the room does. */
@Composable
private fun ShowSelected(list: LazyListState, at: Int, tabs: List<Tab>, rows: Float) {
    val height = with(LocalDensity.current) { (SLOT * rows).roundToPx() }
    LaunchedEffect(at, tabs, height) {
        val info = snapshotFlow { list.layoutInfo }.first {
            it.visibleItemsInfo.isNotEmpty() && it.totalItemsCount == tabs.size && it.viewportSize.height == height
        }
        // Full ones only: the one cut off at an end doesn't count.
        val full = info.visibleItemsInfo.filter { it.offset >= -1 && it.offset + it.size <= height + 1 }
        if (full.isEmpty()) return@LaunchedEffect
        if (at >= 0 && full.none { it.index == at }) list.animateScrollToItem(sidebarFirst(at, full.first().index, full.size))
        // Turned or resized, it can be left between two pages, with nothing peeking out below.
        else if (list.firstVisibleItemScrollOffset > 0 && list.canScrollForward) list.scrollToItem(full.first().index)
    }
}

/** The next time it's laid out it stays at this place, whatever page is there by then. */
private fun LazyListState.holdPlace() = Snapshot.withoutReadObservation { requestScrollToItem(firstVisibleItemIndex, firstVisibleItemScrollOffset) }

/** What's left of a scroll in here ends here: the timeline behind doesn't move along. */
private val KeepScroll = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = available
}

/** Where there's more to scroll to, the pages fade out. */
private fun Modifier.fadesAtEnds(list: LazyListState) = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fade = Space.m.toPx()
        // Under the line only as far as a page is cut off: one that isn't stays whole.
        val above = minOf(fade, list.firstVisibleItemScrollOffset.toFloat())
        if (above > 0f) drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, above), size = Size(size.width, above), blendMode = BlendMode.DstIn,
        )
        if (list.canScrollForward) drawRect(
            Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - fade, size.height),
            Offset(0f, size.height - fade), Size(size.width, fade), blendMode = BlendMode.DstIn,
        )
    }

/** The open/close button, and Post. */
@Composable
private fun SidebarTop(open: () -> Float, expanded: Boolean, onToggle: () -> Unit, onCompose: () -> Unit) {
    val density = LocalDensity.current
    Box(Modifier.padding(start = INSET).size(ITEM), contentAlignment = Alignment.Center) {
        IconButton(onClick = onToggle, shapes = IconButtonDefaults.shapes()) {
            SidebarIcon(open, Modifier.semantics { contentDescription = if (expanded) "Collapse sidebar" else "Expand sidebar" })
        }
    }
    val compose = LocalCompose.current
    val ink = LocalBrandInk.current
    Named("Post", expanded) {
        Row(
            Modifier.padding(start = INSET, top = 4.dp)
                // The composer grows out of the button as it is with the sidebar collapsed: it closes first.
                .onGloballyPositioned {
                    val at = it.positionInWindow()
                    val size = with(density) { ITEM.toPx() }
                    compose.fabBounds = Rect(at, Size(size, size))
                }
                .clip(RoundedCornerShape(16.dp))
                .background(ink?.fab ?: MaterialTheme.colorScheme.primaryContainer)
                .clickable(role = Role.Button, onClick = onCompose)
                .widens(open).height(ITEM).padding(horizontal = Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val content = ink?.onFab ?: MaterialTheme.colorScheme.onPrimaryContainer
            Icon(Icons.Filled.Edit, null, tint = content)
            Label("Post", open, color = content)
        }
    }
}

/** One page: its icon where it always is, and beside it the label that opening uncovers. */
@Composable
private fun Item(
    label: String, open: () -> Float, expanded: Boolean, slot: Dp, selected: Boolean, onClick: () -> Unit,
    count: Int = 0, icon: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Named(label, expanded) {
        Row(
            // The whole slot is the touch area; the pill leaves a little air between two of them.
            Modifier.padding(start = INSET, top = 2.dp, bottom = 2.dp)
                .clip(CircleShape)
                .then(if (selected) Modifier.background(scheme.secondaryContainer) else Modifier)
                .selectable(selected, role = Role.Tab, onClick = onClick)
                .widens(open).height(slot - 4.dp).padding(horizontal = Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant) {
                Box {
                    icon()
                    if (count > 0) Badge(
                        Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-6).dp)
                            .graphicsLayer { alpha = 1f - shown(open()) }.clearAndSetSemantics {},
                    ) { Text(few(count)) }
                }
                Label(label, open, color = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant)
                if (count > 0) Badge(
                    Modifier.padding(start = 8.dp).graphicsLayer { alpha = shown(open()) }.semantics { contentDescription = "$count unread" },
                ) { Text(few(count)) }
            }
        }
    }
}

@Composable
private fun Label(text: String, open: () -> Float, color: Color) = Text(
    text, color = color, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false,
    modifier = Modifier.padding(start = Space.m).graphicsLayer { alpha = shown(open()) },
)

/** Without its label an icon says its name on a long press (or under the mouse). */
@Composable
private fun Named(label: String, expanded: Boolean, content: @Composable () -> Unit) = TooltipBox(
    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.End),
    tooltip = { PlainTooltip { Text(label) } },
    state = rememberTooltipState(),
    enableUserInput = !expanded,
    content = content,
)

private fun few(count: Int) = if (count > 99) "99+" else "$count"

/** Labels come in once there's room for them, and are gone before the edge reaches them. */
private fun shown(open: Float) = ((open - 0.3f) / 0.5f).coerceIn(0f, 1f)

/** As wide as the icon's pill while collapsed, up to its content's own width when open. */
private fun Modifier.widens(open: () -> Float) = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    layout(lerp(minOf(ITEM.roundToPx(), p.width), p.width, open().coerceIn(0f, 1f)), p.height) { p.place(0, 0) }
}

/** A window with its sidebar marked off, and an arrow for the way it goes: out, or back in. */
@Composable
private fun SidebarIcon(open: () -> Float, modifier: Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(24.dp)) {
        val u = size.width / 24f
        val stroke = Stroke(2f * u, cap = StrokeCap.Round)
        drawRoundRect(color, Offset(3 * u, 4 * u), Size(18 * u, 16 * u), CornerRadius(3 * u), style = stroke)
        drawLine(color, Offset(9 * u, 4 * u), Offset(9 * u, 20 * u), 2 * u)
        // The arrow turns over around its middle as the sidebar moves.
        val tip = lerp(1.5f, -1.5f, open().coerceIn(0f, 1f)) * u
        val mid = Offset(15 * u, 12 * u)
        for (y in listOf(-3f, 3f)) drawLine(color, Offset(mid.x + tip, mid.y), Offset(mid.x - tip, mid.y + y * u), 2 * u, StrokeCap.Round)
    }
}

/** Your picture: tap for the accounts, or swipe it up or down and let go to switch. */
@Composable
private fun SidebarAccount(open: () -> Float, onAddAccount: () -> Unit, onSignOut: () -> Unit) {
    val container = LocalAppContainer.current
    val viewer by container.viewer.collectAsStateWithLifecycle()
    val accounts by container.accounts.state.collectAsStateWithLifecycle()
    // The one swiped to. Switching reloads everything, so it only happens on letting go.
    var preview by remember { mutableStateOf<String?>(null) }
    val shown = preview?.let { id -> accounts.accounts.firstOrNull { it.id == id }?.asUser() } ?: viewer ?: accounts.active?.asUser()
    AccountPicture(
        user = shown,
        accounts = accounts,
        onPick = { preview = it },
        onDone = { kept ->
            val to = preview?.takeIf { kept && it != accounts.active?.id }
            // Out of this screen's hands: it's replaced by the other account's as soon as it switches.
            if (to != null) container.appScope.launch { container.switchAccount(to) } else preview = null
        },
        description = { "Account: @${it.handle}" },
        tapLabel = "Accounts",
        pickLabel = { "Switch to @$it" },
        modifier = Modifier.padding(start = INSET, top = 4.dp),
        inner = Modifier.widens(open).heightIn(min = ITEM),
        menuEnd = { close ->
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            DropdownMenuItem(text = { Text("Add account") }, leadingIcon = { Icon(Icons.Outlined.PersonAdd, null) }, onClick = { close(); onAddAccount() })
            DropdownMenuItem(text = { Text("Sign out") }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Logout, null) }, onClick = { close(); onSignOut() })
        },
        pictureModifier = Modifier.padding(horizontal = 8.dp),
        row = true,
    ) {
        if (shown != null) Column(Modifier.padding(start = 4.dp, end = 16.dp).graphicsLayer { alpha = shown(open()) }) {
            Text(shown.name, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("@${shown.handle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Open, wide enough for the longest label at the reader's text size. */
@Composable
internal fun sidebarWidth(): Dp = (240 * LocalDensity.current.fontScale.coerceIn(1f, 1.45f)).dp

/** Material's collapsed rail. */
internal val SIDEBAR_COLLAPSED = 96.dp
/** An icon's pill, and how far in from the edge it sits: centred in the collapsed sidebar. */
private val ITEM = 56.dp
private val INSET = 20.dp
/** One page's height: the pill and the air around it. */
private val SLOT = 56.dp
/** Material's compact height: a window lower than this has no room for three parts. */
private val LOW = 480.dp
