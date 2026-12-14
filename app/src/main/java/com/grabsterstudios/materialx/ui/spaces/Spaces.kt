package com.grabsterstudios.materialx.ui.spaces

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.data.spaces.SpacePlayer
import com.grabsterstudios.materialx.model.Space
import com.grabsterstudios.materialx.model.SpaceParticipant
import com.grabsterstudios.materialx.model.SpaceState
import com.grabsterstudios.materialx.network.followedLiveSpaceIds
import com.grabsterstudios.materialx.network.searchSpaceIds
import com.grabsterstudios.materialx.ui.common.compactCount
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.SpaceKey
import com.grabsterstudios.materialx.ui.nav.WebKey
import com.grabsterstudios.materialx.ui.post.Avatar
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// --- the card on a post ---------------------------------------------------------------------

/**
 * A Space shared in a post (D72): a tonal card with its state, title, hosts and a Listen button,
 * loaded from X the first time it shows. Tapping opens the Space page.
 */
@Composable
fun SpaceCard(id: String, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val space by produceState(container.spaces.cached(id), id) { value = container.spaces.load(id) ?: value }
    val now by container.spaces.now.collectAsStateWithLifecycle()
    val s = space
    val live = s?.state == SpaceState.Live
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = { nav.open(SpaceKey(id)) },
        shape = RoundedCornerShape(24.dp),
        color = if (live) scheme.tertiaryContainer else scheme.surfaceContainerHighest,
        contentColor = if (live) scheme.onTertiaryContainer else scheme.onSurface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StateChip(s)
                Spacer(Modifier.weight(1f))
                if (s != null && s.listenerCount > 0) {
                    Icon(Icons.Outlined.Headphones, null, Modifier.size(16.dp))
                    Text(" " + compactCount(s.listenerCount, true), style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                s?.title ?: "Space", style = MaterialTheme.typography.titleLargeEmphasized,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Facepile(s?.hosts.orEmpty().map { it.user } + s?.speakers.orEmpty().map { it.user }, 32.dp)
                Spacer(Modifier.weight(1f))
                if (s?.playable == true) {
                    val playing = now?.space?.id == id && now?.playing == true
                    FilledIconButton(
                        onClick = { if (now?.space?.id == id) container.spaces.toggle() else container.spaces.play(s) },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(48.dp),
                    ) { Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Listen") }
                }
            }
        }
    }
}

@Composable
private fun StateChip(s: Space?) {
    val scheme = MaterialTheme.colorScheme
    val (label, icon) = when (s?.state) {
        SpaceState.Live -> "Live" to Icons.Filled.GraphicEq
        SpaceState.Scheduled -> "Scheduled" to Icons.Outlined.Schedule
        SpaceState.Ended -> (if (s.replayAvailable) "Ended · Replay" else "Ended") to Icons.Outlined.Mic
        SpaceState.Canceled -> "Canceled" to Icons.Outlined.MicOff
        else -> "Space" to Icons.Outlined.Mic
    }
    val live = s?.state == SpaceState.Live
    val pulse = rememberInfiniteTransition(label = "live")
    val glow by pulse.animateFloat(0.55f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "glow")
    Surface(
        shape = CircleShape,
        color = if (live) scheme.tertiary else scheme.secondaryContainer,
        contentColor = if (live) scheme.onTertiary else scheme.onSecondaryContainer,
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(16.dp).graphicsLayer { alpha = if (live) glow else 1f })
            Text(" $label", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun Facepile(users: List<com.grabsterstudios.materialx.model.User>, size: Dp) {
    Box {
        users.distinctBy { it.id }.take(4).forEachIndexed { i, u ->
            Avatar(u, size, Modifier.offset(x = size * 0.7f * i), clickable = false)
        }
    }
}

// --- the Space page ---------------------------------------------------------------------------

/**
 * A Space (D72): big title and state, a morphing play button, the replay's seek bar, then hosts,
 * speakers and listeners as shaped avatars. Live Spaces refresh every 20 s while open.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun SpaceScreen(id: String) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val uri = LocalUriHandler.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var space by remember(id) { mutableStateOf(container.spaces.cached(id)) }
    var failed by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) {
        while (true) {
            val fresh = container.spaces.load(id, fresh = true)
            if (fresh != null) space = fresh else if (space == null) failed = true
            if (fresh?.state != SpaceState.Live) break
            delay(20_000)
        }
    }
    val now by container.spaces.now.collectAsStateWithLifecycle()
    val mine = now?.takeIf { it.space.id == id }
    val scheme = MaterialTheme.colorScheme
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Space", style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = { IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = {
                        context.startActivity(
                            android.content.Intent.createChooser(
                                android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(android.content.Intent.EXTRA_TEXT, "https://x.com/i/spaces/$id"),
                                null,
                            ),
                        )
                    }) { Icon(Icons.Outlined.Share, "Share") }
                    IconButton(onClick = { uri.openUri("https://x.com/i/spaces/$id") }) { Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Open on x.com") }
                },
            )
        },
    ) { padding ->
        val s = space
        if (s == null) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                if (failed) Text("This Space couldn't load.", style = MaterialTheme.typography.bodyLarge) else LoadingIndicator()
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = LocalBottomInset.current + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item("head") {
                Surface(
                    color = if (s.state == SpaceState.Live) scheme.tertiaryContainer else scheme.surfaceContainerHigh,
                    contentColor = if (s.state == SpaceState.Live) scheme.onTertiaryContainer else scheme.onSurface,
                    shape = RoundedCornerShape(32.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        StateChip(s)
                        Spacer(Modifier.height(14.dp))
                        Text(s.title, style = MaterialTheme.typography.headlineMediumEmphasized, textAlign = TextAlign.Center)
                        s.host?.let {
                            Spacer(Modifier.height(6.dp))
                            Text("Hosted by ${it.name}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(subtitle(s), style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(18.dp))
                        when {
                            s.playable -> PlayControls(s, mine, container.spaces) { haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
                            s.state == SpaceState.Scheduled -> Text("It hasn't started yet.", style = MaterialTheme.typography.bodyLarge)
                            else -> Text("This Space has ended. There's no recording.", style = MaterialTheme.typography.bodyLarge)
                        }
                        mine?.error?.let { Spacer(Modifier.height(10.dp)); Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.error) }
                    }
                }
            }
            val hosts = s.hosts
            if (hosts.isNotEmpty()) item("hosts") { People("Hosts", hosts, 72.dp) }
            if (s.speakers.isNotEmpty()) item("speakers") { People("Speakers", s.speakers, 64.dp) }
            val listeners = s.participants.filter { it.role == SpaceParticipant.Role.Listener }
            if (listeners.isNotEmpty()) item("listeners") { People("Listening", listeners.take(60), 52.dp) }
        }
    }
}

private fun subtitle(s: Space): String = when (s.state) {
    SpaceState.Live -> "${compactCount(s.listenerCount, true)} listening"
    SpaceState.Ended -> if (s.replayViews > 0) "${compactCount(s.replayViews, true)} replay plays" else "${compactCount(s.totalParticipated, true)} tuned in"
    SpaceState.Scheduled -> s.scheduledStartMs?.let {
        "Starts " + android.text.format.DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS)
    } ?: "Scheduled"
    else -> ""
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlayControls(s: Space, mine: SpacePlayer.Now?, player: SpacePlayer, haptic: () -> Unit) {
    val playing = mine?.playing == true
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        val replay = mine != null && !mine.live
        if (replay) FilledTonalIconButton(onClick = { player.seekBy(-10_000) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
            Icon(Icons.Outlined.Replay10, "Back 10 seconds")
        }
        // Morphs round → cookie while playing (MaterialShapes), the M3E way to show state.
        val shape = if (playing) MaterialShapes.Cookie9Sided.toShape() else MaterialShapes.Circle.toShape()
        Surface(
            onClick = { haptic(); if (mine == null) player.play(s) else player.toggle() },
            shape = shape, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(96.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (mine?.loading == true && !playing) LoadingIndicator(color = MaterialTheme.colorScheme.onPrimary)
                else Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Listen", Modifier.size(44.dp))
            }
        }
        if (replay) FilledTonalIconButton(onClick = { player.seekBy(10_000) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
            Icon(Icons.Outlined.Forward10, "Forward 10 seconds")
        }
    }
    if (mine != null && !mine.live) ReplaySeek(player)
}

@Composable
private fun ReplaySeek(player: SpacePlayer) {
    var pos by remember { mutableFloatStateOf(0f) }
    var len by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            if (!dragging) { pos = player.position.toFloat(); len = player.duration.toFloat() }
            delay(500)
        }
    }
    if (len <= 0f) return
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Slider(
            value = pos.coerceIn(0f, len), valueRange = 0f..len,
            onValueChange = { dragging = true; pos = it },
            onValueChangeFinished = { player.seekTo(pos.toLong()); dragging = false },
        )
        Row {
            Text(clock(pos.toLong()), style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.weight(1f))
            Text(clock(len.toLong()), style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun clock(ms: Long): String {
    val t = ms / 1000
    return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun People(label: String, people: List<SpaceParticipant>, size: Dp) {
    val nav = LocalNavigator.current
    Column {
        Text(label, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            people.forEach { p ->
                Column(
                    Modifier.widthIn(max = size + 16.dp).clip(RoundedCornerShape(16.dp))
                        .then(Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        Avatar(
                            p.user, size,
                            shape = when (p.role) {
                                SpaceParticipant.Role.Host -> MaterialShapes.Cookie9Sided.toShape()
                                SpaceParticipant.Role.Cohost -> MaterialShapes.Cookie7Sided.toShape()
                                SpaceParticipant.Role.Speaker -> MaterialShapes.Clover4Leaf.toShape()
                                SpaceParticipant.Role.Listener -> CircleShape
                            },
                        )
                        if (p.muted) Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.align(Alignment.BottomEnd).size(22.dp)) {
                            Icon(Icons.Outlined.MicOff, "Muted", Modifier.padding(3.dp))
                        }
                    }
                    Text(p.user.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

// --- the Spaces page (drawer) ------------------------------------------------------------------

/**
 * Spaces (drawer): live Spaces from people you follow (x.com's Spaces bar), and a search over
 * all Spaces (Top or Live). Starting a Space still opens x.com.
 */
@Composable
fun SpacesScreen() {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var liveOnly by rememberSaveable { mutableStateOf(true) }
    // The result ids stay with the page (back from a Space shows the same list at once); the
    // Spaces themselves come from the player's cache.
    var loadedFor by rememberSaveable { mutableStateOf<String?>(null) }
    var savedIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val key = "$submitted|$liveOnly"
    var spaces by remember { mutableStateOf(if (loadedFor == key) savedIds.mapNotNull { container.spaces.cached(it) } else null) }
    LaunchedEffect(key) {
        if (loadedFor == key && spaces != null) return@LaunchedEffect
        spaces = null
        val ids = runCatching {
            if (submitted.isBlank()) container.repo.followedLiveSpaceIds()
            else container.repo.searchSpaceIds(submitted, if (liveOnly) "Live" else "Top")
        }.getOrDefault(emptyList()).take(20)
        spaces = ids.map { id -> async { container.spaces.load(id) } }.awaitAll().filterNotNull()
        savedIds = spaces.orEmpty().map { it.id }; loadedFor = key
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Spaces", style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = { IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    TextButton(onClick = { nav.open(WebKey("https://x.com/i/spaces/start", "Start a Space")) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Outlined.Mic, null, Modifier.size(18.dp)); Text(" Start")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = LocalBottomInset.current + 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item("search") {
                TextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("Search Spaces") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = if (query.isNotEmpty()) ({ IconButton(onClick = { query = ""; submitted = "" }) { Icon(Icons.Filled.Close, "Clear") } }) else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitted = query.trim() }),
                    shape = CircleShape,
                    colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (submitted.isNotBlank()) item("filter") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(true to "Live", false to "Top").forEach { (live, label) ->
                        val on = liveOnly == live
                        Surface(
                            onClick = { liveOnly = live },
                            shape = RoundedCornerShape(if (on) 12.dp else 20.dp),
                            color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) { Box(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) { Text(label, style = MaterialTheme.typography.labelLarge) } }
                    }
                }
            }
            item("label") {
                Text(
                    if (submitted.isBlank()) "Live from people you follow" else "Results for \"$submitted\"",
                    style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
            val list = spaces
            when {
                list == null -> item("loading") { Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { LoadingIndicator() } }
                list.isEmpty() -> item("empty") {
                    Text(
                        if (submitted.isBlank()) "Nobody you follow is live right now. Search to find other Spaces."
                        else "No Spaces found.",
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                else -> items(list, key = { it.id }) { SpaceCard(it.id) }
            }
        }
    }
}

// --- the mini-player ----------------------------------------------------------------------------

/**
 * The Space playing, as a floating bar above the navigation (D72): host, title, play/pause and
 * close. Tapping it opens the Space page. Hidden on that page itself.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpaceMiniPlayer(onSpacePage: Boolean, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val now by container.spaces.now.collectAsStateWithLifecycle()
    val n = now
    AnimatedVisibility(
        n != null && !onSpacePage,
        enter = slideInVertically { it * 2 }, exit = slideOutVertically { it * 2 },
        modifier = modifier,
    ) {
        val cur = n ?: return@AnimatedVisibility
        Surface(
            onClick = { nav.open(SpaceKey(cur.space.id)) },
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            shadowElevation = 6.dp,
            modifier = Modifier.padding(horizontal = 12.dp).widthIn(max = 560.dp).fillMaxWidth(),
        ) {
            Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                cur.space.host?.let { Avatar(it, 40.dp, clickable = false, shape = MaterialShapes.Cookie9Sided.toShape()) }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(cur.space.title, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        cur.error ?: if (cur.live) "Live · ${compactCount(cur.space.listenerCount, true)} listening" else "Replay",
                        style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (cur.loading && !cur.playing) LoadingIndicator(Modifier.size(48.dp))
                else IconButton(onClick = { container.spaces.toggle() }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp)) {
                    Icon(if (cur.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (cur.playing) "Pause" else "Play")
                }
                IconButton(onClick = { container.spaces.stop() }, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Close, "Stop listening") }
            }
        }
    }
}
