package com.grabsterstudios.materialx.ui.slop

import androidx.compose.foundation.layout.PaddingValues
import com.grabsterstudios.materialx.designsystem.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.designsystem.scrimColor
import com.grabsterstudios.materialx.designsystem.revealIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.draw.clip
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.data.SlopAction
import com.grabsterstudios.materialx.data.ZeroSlopRegistry
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.slop.AccountLabel
import com.grabsterstudios.materialx.slop.AccountRecord
import com.grabsterstudios.materialx.slop.BaitSpan
import com.grabsterstudios.materialx.slop.SlopBadge
import com.grabsterstudios.materialx.slop.SlopRules
import com.grabsterstudios.materialx.slop.Tone
import com.grabsterstudios.materialx.slop.Veil
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.PostKey
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.scaleOut
import com.grabsterstudios.materialx.slop.ProfileStats

/** Where the registry lives (and its network map for an account). */
const val REGISTRY_URL = "https://woodrock.github.io/zero-slop"

/** A tone's colour, readable on the current surface (light or dark). */
@Composable
fun Tone.color(): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return when (this) {
        Tone.Red -> if (dark) Color(0xFFFF8A9B) else Color(0xFFC62845)
        Tone.Amber -> if (dark) Color(0xFFFFC163) else Color(0xFF9A5B00)
        Tone.Blue -> if (dark) Color(0xFF86C2FF) else Color(0xFF1B6FC2)
        Tone.Green -> if (dark) Color(0xFF6EDB9F) else Color(0xFF1E7D4F)
    }
}

/** Everything Zero Slop knows about a post, as shown on its card. */
data class SlopInfo(val badges: List<SlopBadge>, val top: SlopBadge?, val veil: Veil?)

/** The post's labels, or null when Zero Slop is off. Asks the registry about it as it appears. */
@Composable
fun rememberSlopInfo(post: Post): SlopInfo? {
    val c = LocalAppContainer.current
    val cfg by c.zeroSlopSettings.collectAsStateWithLifecycle()
    if (!cfg.enabled) return null
    LaunchedEffect(post.id) { c.zeroSlop.lookup(listOf(post)) }
    val accounts by c.zeroSlop.accounts.collectAsStateWithLifecycle()
    val suspects by c.zeroSlop.suspects.collectAsStateWithLifecycle()
    val posts by c.zeroSlop.posts.collectAsStateWithLifecycle()
    val images by c.zeroSlop.images.collectAsStateWithLifecycle()
    val mine by c.zeroSlop.mine.collectAsStateWithLifecycle()
    return remember(post.id, accounts, suspects, posts, images, mine, cfg) {
        val handle = SlopRules.accountId(post.author.handle)
        val badges = buildList {
            mine.marks[post.id]?.let { add(SlopBadge.Mine(it)) }
            accounts[handle]?.let { r -> r.label?.let { add(SlopBadge.Account(handle, r, it)) } }
            suspects[handle]?.let { add(SlopBadge.Account(handle, it, AccountLabel.Suspicious)) }
            posts[post.id]?.takeIf { SlopRules.showScore(it) }?.let { add(SlopBadge.Score(post.id, it)) }
            if (cfg.imageLabels) post.media.forEach { m ->
                val id = SlopRules.mediaIdFor(m.previewUrl) ?: return@forEach
                images[id]?.takeIf { SlopRules.showImage(it) }?.let { add(SlopBadge.Image(id, it)) }
            }
        }
        val factory = badges.any { it is SlopBadge.Account && it.kind == AccountLabel.Factory }
        val veil = if (cfg.action == SlopAction.Label) null
        else SlopRules.veil(cfg.threshold, factory, posts[post.id])
        SlopInfo(badges, SlopRules.pick(badges), veil)
    }
}

/** A coloured dot and label: one per post (next to its time), larger on a profile. */
@Composable
fun SlopPill(label: String, tone: Tone, onClick: () -> Unit, modifier: Modifier = Modifier, large: Boolean = false) {
    val c = tone.color()
    Row(
        modifier
            // The large (profile) pill keeps a full touch target around its 32dp shape.
            .then(if (large) Modifier.minimumInteractiveComponentSize() else Modifier)
            .heightIn(min = if (large) 32.dp else 24.dp)
            .clip(CircleShape)
            .background(c.copy(alpha = 0.14f))
            .clickable(role = Role.Button, onClickLabel = "About this label", onClick = onClick)
            .padding(horizontal = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(if (large) 8.dp else 6.dp).background(c, CircleShape))
        Spacer(Modifier.width(Space.xs))
        Text(
            label, color = c, maxLines = 1,
            style = (if (large) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium).copy(fontWeight = FontWeight.SemiBold),
        )
        if (large) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp), tint = c)
    }
}

/** What the Zero Slop sheet is about. */
sealed interface SlopTarget {
    data class OfPost(val post: Post) : SlopTarget
    data class OfAccount(val user: User) : SlopTarget
    data class OfBait(val span: BaitSpan) : SlopTarget
}

@Stable
class SlopSheetState { var target by mutableStateOf<SlopTarget?>(null) }

val LocalSlopSheet = staticCompositionLocalOf { SlopSheetState() }

/** Posts the person chose to see anyway (this session). */
private val revealed = mutableStateListOf<String>()

/** Why [post] is covered right now, or null when it can be read. */
internal fun coveredBy(post: Post, info: SlopInfo?): String? = info?.veil?.takeIf { post.id !in revealed }?.reason
internal fun reveal(post: Post) { if (post.id !in revealed) revealed += post.id }

/**
 * A post's body under Zero Slop's blur or hide: blurred with a "Show" pill, or folded into a
 * one-line note. Shows the body as is when the post isn't flagged or was revealed.
 */
@Composable
fun SlopVeiled(post: Post, info: SlopInfo?, content: @Composable () -> Unit) {
    val veil = info?.veil
    val c = LocalAppContainer.current
    val action = c.zeroSlopSettings.collectAsStateWithLifecycle().value.action
    if (veil == null) { content(); return }
    // Revealing animates in place, from the same layout, so nothing jumps: the note folds away as
    // the post unfolds (Hide), or the blur clears and the pill fades (Blur).
    val open = post.id in revealed
    val motion = MaterialTheme.motionScheme
    when (action) {
        SlopAction.Hide -> Column {
            AnimatedVisibility(!open, enter = expandVertically(motion.defaultSpatialSpec()), exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec())) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Hidden by Zero Slop · ${veil.reason}", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { revealed += post.id }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Show") }
                }
            }
            AnimatedVisibility(open, enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()), exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec())) { content() }
        }
        else -> Box {
            val blur by animateDpAsState(if (open) 0.dp else 14.dp, motion.slowEffectsSpec(), label = "unblur")
            val dim by animateFloatAsState(if (open) 1f else 0.55f, motion.slowEffectsSpec(), label = "undim")
            Box(Modifier.then(if (blur > 0.dp) Modifier.blur(blur) else Modifier).graphicsLayer { alpha = dim }) { content() }
            // The blurred body ignores taps; the pill reveals it.
            AnimatedVisibility(!open, Modifier.matchParentSize(), enter = fadeIn(motion.fastEffectsSpec()), exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.8f)) {
                Box(Modifier.fillMaxSize().clickable(enabled = true, onClick = { revealed += post.id }), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 2.dp,
                    ) {
                        Text(
                            "Hidden · ${veil.reason} · Show", style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = Space.m, vertical = Space.s),
                        )
                    }
                }
            }
        }
    }
}

/** A profile's Zero Slop notice: what the community knows about this account, once per visit. */
@Composable
fun ProfileSlopAlert(user: User, modifier: Modifier = Modifier) {
    val c = LocalAppContainer.current
    val cfg by c.zeroSlopSettings.collectAsStateWithLifecycle()
    if (!cfg.enabled || !cfg.profileAlerts) return
    val nav = LocalNavigator.current
    val uri = LocalUriHandler.current
    val sheet = LocalSlopSheet.current
    val handle = SlopRules.accountId(user.handle)
    var dismissed by rememberSaveable(handle) { mutableStateOf(handle in dismissedAlerts) }
    LaunchedEffect(handle) { c.zeroSlop.lookupAccount(user.handle) }
    val accounts by c.zeroSlop.accounts.collectAsStateWithLifecycle()
    val suspects by c.zeroSlop.suspects.collectAsStateWithLifecycle()
    val stats by produceState<ProfileStats?>(null, handle) { value = c.zeroSlop.profileStats(user.handle) }
    val account = accounts[handle]?.label
    val suspect = suspects[handle]
    val (tone, title, text) = when {
        account == AccountLabel.Factory -> Triple(Tone.Red, "@${user.handle} is a known slop factory", "People flagged this account for churning out engagement bait.")
        account == AccountLabel.HighAi -> Triple(Tone.Blue, "@${user.handle} posts a lot of AI content", "People flagged this account for heavy AI use.")
        stats != null -> Triple(Tone.Red, "${stats!!.heavyPosts} AI-heavy posts from @${user.handle}", "Their posts in the registry average ${stats!!.averagePercent}% AI.")
        suspect != null -> Triple(Tone.Amber, "@${user.handle} may be an amplifier", "It recently reposted or quoted a known slop factory.")
        else -> return
    }
    AnimatedVisibility(
        !dismissed,
        enter = revealIn(),
        exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
    ) {
        Surface(
            color = tone.color().copy(alpha = 0.12f), shape = RoundedCornerShape(24.dp),
            modifier = modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(start = Space.m, top = Space.s, end = Space.xs, bottom = Space.xs)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f).padding(top = Space.s)) {
                        Text("Zero Slop", style = MaterialTheme.typography.labelMedium, color = tone.color())
                        Text(title, style = MaterialTheme.typography.titleSmallEmphasized)
                        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { dismissed = true; dismissedAlerts += handle }) { Icon(Icons.Outlined.Close, "Dismiss") }
                }
                Row {
                    if (account == AccountLabel.Factory) TextButton(onClick = { uri.openUri("$REGISTRY_URL?search=$handle") }) { Text("View network map") }
                    if (account == null && suspect?.reasonTweetId != null) TextButton(onClick = { nav.open(PostKey(suspect.reasonTweetId!!)) }) { Text("See the post") }
                    TextButton(onClick = { sheet.target = SlopTarget.OfAccount(user) }) { Text("Details") }
                }
            }
        }
    }
}

private val dismissedAlerts = HashSet<String>()

/** The Zero Slop sheet: what's known, votes, and "Is this slop?". Lives once in the shell. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlopSheetHost(state: SlopSheetState) {
    val target = state.target ?: return
    ModalBottomSheet(scrimColor = scrimColor(), onDismissRequest = { state.target = null }) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = Space.l).padding(bottom = Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Text("Zero Slop", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            when (target) {
                is SlopTarget.OfBait -> BaitSection(target.span)
                is SlopTarget.OfPost -> PostSection(target.post) { state.target = null }
                is SlopTarget.OfAccount -> AccountSection(target.user) { state.target = null }
            }
            RegistryFooter()
        }
    }
}

@Composable
private fun BaitSection(span: BaitSpan) {
    LabelHeader(span.label, if (span.strong) Tone.Red else Tone.Amber)
    Text(span.why, style = MaterialTheme.typography.bodyLarge)
    Text(
        "Bait phrases are spotted on your phone by MaterialX's own rules; nothing is sent anywhere.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun LabelHeader(title: String, tone: Tone) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(tone.color(), CircleShape))
        Spacer(Modifier.width(Space.s))
        Text(title, style = MaterialTheme.typography.titleLargeEmphasized)
    }
}

/**
 * Sends a contribution with an Undo in the snackbar, and says if it couldn't be sent. The sheet
 * closes first, so the snackbar (and its Undo) isn't hidden behind it.
 */
@Composable
private fun rememberContribute(): ((onFailed: () -> Unit) -> Long) -> Unit {
    val nav = LocalNavigator.current
    val c = LocalAppContainer.current
    val sheet = LocalSlopSheet.current
    return remember(nav, sheet) {
        { send ->
            sheet.target = null
            val id = send { nav.showMessage("Couldn't reach Zero Slop. Nothing was sent.") }
            nav.showMessage("Thanks! Sending to Zero Slop in 5 s", action = "Undo" to { c.zeroSlop.undo(id) })
        }
    }
}

@Composable
private fun VoteRow(key: String, up: Long, down: Long, vote: (Boolean) -> Unit) {
    val mine by LocalAppContainer.current.zeroSlop.mine.collectAsStateWithLifecycle()
    val voted = mine.votes[key]
    Text(
        if (up + down == 0L) "No community votes yet" else "Community: $up agree · $down disagree",
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (voted != null) {
        Text(
            if (voted) "✓ You said this looks right" else "✓ You said this looks wrong",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
        )
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vote(true) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.ThumbUp, null); Spacer(Modifier.width(8.dp)); Text("Looks right")
            }
            OutlinedButton(onClick = { vote(false) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.ThumbDown, null); Spacer(Modifier.width(8.dp)); Text("Looks wrong")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostSection(post: Post, close: () -> Unit) {
    val c = LocalAppContainer.current
    val info = rememberSlopInfo(post)
    val contribute = rememberContribute()
    val mine by c.zeroSlop.mine.collectAsStateWithLifecycle()
    val badges = info?.badges.orEmpty().filter { it !is SlopBadge.Mine }
    if (badges.isEmpty()) {
        Text("Nothing known about this post yet.", style = MaterialTheme.typography.bodyLarge)
    }
    badges.forEach { b ->
        when (b) {
            is SlopBadge.Account -> {
                LabelHeader("@${post.author.handle}: ${b.kind.title}", b.tone)
                Text(b.kind.description, style = MaterialTheme.typography.bodyLarge)
                if (b.kind != AccountLabel.Suspicious) {
                    VoteRow("acct:${b.handle}", b.record.upvotes, b.record.downvotes) { up ->
                        contribute { f -> c.zeroSlop.vote(ZeroSlopRegistry.Target.Account, b.handle, up, f) }
                    }
                }
            }
            is SlopBadge.Score -> {
                LabelHeader("${b.score.percent}% AI · ${SlopRules.scoreVerdict(b.score.percent)}", b.tone)
                Text("An estimate of how much of this post was machine-written.", style = MaterialTheme.typography.bodyLarge)
                VoteRow("post:${b.tweetId}", b.score.upvotes, b.score.downvotes) { up ->
                    contribute { f -> c.zeroSlop.vote(ZeroSlopRegistry.Target.Post, b.tweetId, up, f) }
                }
            }
            is SlopBadge.Image -> {
                LabelHeader("${if (b.score.video) "Video" else "Image"}: ${SlopRules.imageVerdict(b.score.percent).lowercase()} (${b.score.percent}%)", b.tone)
                Text(
                    "Checked ${b.score.checks} time${if (b.score.checks == 1L) "" else "s"} by the community. Detectors can be wrong, especially with screenshots.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                VoteRow("img:${b.mediaId}", b.score.upvotes, b.score.downvotes) { up ->
                    contribute { f -> c.zeroSlop.vote(ZeroSlopRegistry.Target.Image, b.mediaId, up, f) }
                }
            }
            is SlopBadge.Mine -> Unit
        }
    }

    // Your answer.
    val answer = mine.marks[post.id]
    var tactic by remember { mutableStateOf(ZeroSlopRegistry.TACTICS.first().first) }
    var flag by remember { mutableStateOf(false) }
    var changing by remember { mutableStateOf(false) }
    Text("Is this post slop?", style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.padding(top = 8.dp))
    if (answer != null && !changing) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (answer) "You said: slop" else "You said: not slop", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { changing = true }) { Text("Change") }
        }
    } else {
        Text("What's the trick?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ZeroSlopRegistry.TACTICS.forEach { (id, label) ->
                FilterChip(selected = tactic == id, onClick = { tactic = id }, label = { Text(label) })
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { flag = !flag }.semantics { role = Role.Checkbox },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(flag, null)
            Spacer(Modifier.width(8.dp))
            Text("Also flag @${post.author.handle} as a slop factory", style = MaterialTheme.typography.bodyLarge)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { contribute { f -> c.zeroSlop.markPost(post, true, tactic, flag, f) }; close() },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Yes, it's slop") }
            OutlinedButton(
                onClick = { contribute { f -> c.zeroSlop.markPost(post, false, tactic, false, f) }; close() },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("No") }
        }
        Text(
            "Your answer is public and anonymous: the post's text and author go to the registry, nothing about you.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountSection(user: User, close: () -> Unit) {
    val c = LocalAppContainer.current
    val uri = LocalUriHandler.current
    val contribute = rememberContribute()
    val handle = SlopRules.accountId(user.handle)
    LaunchedEffect(handle) { c.zeroSlop.lookupAccount(user.handle) }
    val accounts by c.zeroSlop.accounts.collectAsStateWithLifecycle()
    val suspects by c.zeroSlop.suspects.collectAsStateWithLifecycle()
    val mine by c.zeroSlop.mine.collectAsStateWithLifecycle()
    val record: AccountRecord? = accounts[handle]
    val label = record?.label
    if (label != null) {
        LabelHeader("@${user.handle}: ${label.title}", label.tone)
        Text(label.description, style = MaterialTheme.typography.bodyLarge)
        VoteRow("acct:$handle", record.upvotes, record.downvotes) { up ->
            contribute { f -> c.zeroSlop.vote(ZeroSlopRegistry.Target.Account, handle, up, f) }
        }
        if (label == AccountLabel.Factory) {
            TextButton(onClick = { uri.openUri("$REGISTRY_URL?search=$handle") }, contentPadding = PaddingValues(0.dp)) { Text("View network map") }
        }
    } else {
        Text("No label for @${user.handle} yet.", style = MaterialTheme.typography.bodyLarge)
    }
    suspects[handle]?.let {
        LabelHeader(AccountLabel.Suspicious.title, Tone.Amber)
        Text(AccountLabel.Suspicious.description, style = MaterialTheme.typography.bodyLarge)
    }
    if (label == null) {
        val answered = mine.marks["acct:$handle"]
        Text("What is @${user.handle}?", style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.padding(top = 8.dp))
        if (answered != null) {
            Text("Thanks, you answered this one.", style = MaterialTheme.typography.bodyLarge)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(AccountLabel.Factory to "Slop factory", AccountLabel.HighAi to "High AI use", AccountLabel.Human to "Real person").forEach { (l, text) ->
                    OutlinedButton(
                        onClick = { contribute { f -> c.zeroSlop.markAccount(user, l, f) }; close() },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(text) }
                }
            }
            Text(
                "Your answer is public and anonymous: the account's name and handle go to the registry, nothing about you.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RegistryFooter() {
    val uri = LocalUriHandler.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Text(
            "Labels come from people and can be wrong. Votes improve them.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        TextButton(onClick = { uri.openUri(REGISTRY_URL) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.padding(start = Space.m)) {
            Text("Registry"); Spacer(Modifier.width(4.dp)); Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp))
        }
    }
}

/** "NN% AI" on a photo or video the community scored as likely AI (Zero Slop image labels). */
@Composable
fun SlopMediaChip(previewUrl: String, modifier: Modifier = Modifier) {
    val c = LocalAppContainer.current
    val cfg by c.zeroSlopSettings.collectAsStateWithLifecycle()
    if (!cfg.enabled || !cfg.imageLabels) return
    val id = remember(previewUrl) { SlopRules.mediaIdFor(previewUrl) } ?: return
    val score = c.zeroSlop.images.collectAsStateWithLifecycle().value[id]?.takeIf { SlopRules.showImage(it) } ?: return
    val tone = SlopRules.imageTone(score.percent)
    Row(
        modifier.padding(8.dp).background(Color.Black.copy(alpha = 0.7f), CircleShape).padding(horizontal = Space.s, vertical = Space.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(tone.color(), CircleShape))
        Spacer(Modifier.width(Space.xs))
        Text("${score.percent}% AI", color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}
