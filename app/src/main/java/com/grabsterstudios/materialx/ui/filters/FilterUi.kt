package com.grabsterstudios.materialx.ui.filters

import com.grabsterstudios.materialx.ui.common.pageCard
import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.designsystem.scrimColor
import com.grabsterstudios.materialx.AppContainer
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.adblock.FilterRule
import com.grabsterstudios.materialx.adblock.RuleAction
import com.grabsterstudios.materialx.adblock.RuleKind
import com.grabsterstudios.materialx.designsystem.ChoiceChipsRow
import com.grabsterstudios.materialx.designsystem.ConnectedChoiceGroup
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.Navigator
import kotlinx.coroutines.launch
import java.util.UUID

/** How a rule reads in a sentence: “cat”, @bob, example.com. */
internal fun FilterRule.label(): String = when (kind) {
    RuleKind.Word -> "“$value”"
    RuleKind.Account -> "@$value"
    RuleKind.Pattern, RuleKind.Website -> value
}

internal val RuleKind.icon: ImageVector
    get() = when (this) {
        RuleKind.Word -> Icons.Outlined.TextFields
        RuleKind.Pattern -> Icons.Outlined.DataObject
        RuleKind.Account -> Icons.Outlined.AlternateEmail
        RuleKind.Website -> Icons.Outlined.Language
    }

/** "3 days left", "Ended", or null for a rule without an end. */
internal fun FilterRule.timeLeft(now: Long): String? {
    val left = (expiresAt ?: return null) - now
    val hours = left / HOUR
    return when {
        left <= 0 -> "Ended"
        hours >= 48 -> "${hours / 24} days left"
        hours >= 2 -> "$hours hours left"
        hours == 1L -> "1 hour left"
        else -> "Under an hour left"
    }
}

/**
 * [content], or a slim row in its place while one of the user's rules collapses [post].
 * "Show" springs it open for as long as the app runs.
 */
@Composable
fun Collapsible(post: Post, rule: FilterRule?, inSheet: Boolean = false, content: @Composable () -> Unit) {
    if (rule == null) { content(); return }
    val filters = LocalAppContainer.current.filters
    val revealed by filters.revealed.collectAsStateWithLifecycle()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntSize>()
    AnimatedContent(
        post.id in revealed, label = "collapsed",
        transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) using SizeTransform(clip = false) { _, _ -> spatial } },
    ) { shown -> if (shown) content() else CollapsedRow(rule, inSheet) { filters.reveal(post.id) } }
}

/** What's left of a collapsed post: which rule it was, and a way to see it. */
@Composable
private fun CollapsedRow(rule: FilterRule, inSheet: Boolean, onShow: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = if (inSheet) androidx.compose.ui.graphics.Color.Transparent else scheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = if (inSheet) Modifier.fillMaxWidth().padding(vertical = Space.xs) else Modifier.pageCard(),
    ) {
        Row(Modifier.heightIn(min = 56.dp).padding(start = Space.m, end = Space.s, top = Space.xs, bottom = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.VisibilityOff, null, tint = scheme.onSurfaceVariant)
            Spacer(Modifier.width(Space.m))
            Text(
                if (rule.kind == RuleKind.Pattern) "Hidden by your pattern" else "Hidden: ${rule.label()}",
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onShow, modifier = Modifier.heightIn(min = 48.dp)) { Text("Show") }
        }
    }
}

/** What a post offers to filter by: its author, the website it links to, its hashtags. */
internal fun filterSuggestions(post: Post): List<Pair<RuleKind, String>> {
    val p = post.repostOf ?: post
    val site = p.card?.domain?.let { FilterRule.clean(RuleKind.Website, it) }
    val tags = Regex("""#[\p{L}\p{N}_]+""").findAll(p.text).map { it.value }.distinctBy { it.lowercase() }.take(5)
    return buildList {
        add(RuleKind.Account to p.author.handle)
        post.takeIf { it.repostOf != null }?.let { add(RuleKind.Account to it.author.handle) }
        p.quoted?.let { add(RuleKind.Account to it.author.handle) }
        site?.let { add(RuleKind.Website to it) }
        tags.forEach { add(RuleKind.Word to it) }
    }.distinct()
}

internal fun saveRule(container: AppContainer, nav: Navigator, rule: FilterRule) {
    container.appScope.launch {
        val before = container.settings.filtersNow().rules
        container.filters.update { it.withRule(rule) }
        nav.showMessage(
            (if (rule.action == RuleAction.Hide) "Hiding " else "Collapsing ") + (if (rule.kind == RuleKind.Pattern) "posts that match" else rule.label()),
            action = "Undo" to { container.appScope.launch { container.filters.update { it.copy(rules = before) } } },
        )
    }
}

internal fun deleteRule(container: AppContainer, nav: Navigator, rule: FilterRule) {
    container.appScope.launch {
        val before = container.settings.filtersNow().rules
        container.filters.update { s -> s.copy(rules = s.rules.filter { it.id != rule.id }) }
        nav.showMessage("Filter deleted", action = "Undo" to { container.appScope.launch { container.filters.update { it.copy(rules = before) } } })
    }
}

private const val HOUR = 60 * 60 * 1000L

private data class Lasts(val label: String, val ms: Long?, val keep: Boolean = false)
private val LASTS = listOf(Lasts("Forever", null), Lasts("24 hours", 24 * HOUR), Lasts("7 days", 7 * 24 * HOUR), Lasts("30 days", 30 * 24 * HOUR))

/** Adds a filter, or edits [rule]. [suggestions] fill it in with a tap (from a post's menu). */
@Composable
fun RuleEditorSheet(
    rule: FilterRule?,
    startKind: RuleKind = RuleKind.Word,
    suggestions: List<Pair<RuleKind, String>> = emptyList(),
    onDismiss: () -> Unit,
) {
    val container = LocalAppContainer.current
    val nav = LocalNavigator.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val first = suggestions.firstOrNull()
    var kind by remember { mutableStateOf(rule?.kind ?: first?.first ?: startKind) }
    var value by remember { mutableStateOf(rule?.value ?: first?.second.orEmpty()) }
    var action by remember { mutableStateOf(rule?.action ?: RuleAction.Hide) }
    val opened = remember { System.currentTimeMillis() }
    val lasts = remember {
        val left = rule?.timeLeft(opened)?.takeIf { (rule.expiresAt ?: 0) > opened }
        if (left != null) listOf(Lasts(left, null, keep = true)) + LASTS else LASTS
    }
    var last by remember { mutableStateOf(lasts.first()) }
    var sample by remember { mutableStateOf("") }

    val clean = FilterRule.clean(kind, value)
    val error = when {
        value.isBlank() -> null
        clean == null -> when (kind) {
            RuleKind.Account -> "Type one @handle"
            RuleKind.Website -> "Type an address like example.com"
            else -> "That's too long"
        }
        kind == RuleKind.Pattern -> FilterRule.patternError(clean)
        else -> null
    }
    fun close() { scope.launch { sheet.hide(); onDismiss() } }

    ModalBottomSheet(scrimColor = scrimColor(), onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).imePadding().padding(horizontal = Space.l).padding(bottom = Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Text(if (rule == null) "New filter" else "Edit filter", style = MaterialTheme.typography.headlineSmallEmphasized)
            if (suggestions.isNotEmpty()) {
                Text("From this post", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    suggestions.forEach { (k, v) ->
                        SuggestionChip(
                            onClick = { kind = k; value = v }, label = { Text(if (k == RuleKind.Account) "@$v" else v, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            icon = { Icon(k.icon, null) },
                        )
                    }
                }
            }
            ChoiceChipsRow(
                RuleKind.entries, kind, { kind = it }, { it.name }, contentPadding = PaddingValues(0.dp),
            )
            OutlinedTextField(
                value, { value = it.replace("\n", " ") },
                label = {
                    Text(when (kind) {
                        RuleKind.Word -> "Word, phrase or #hashtag"
                        RuleKind.Pattern -> "Pattern (regular expression)"
                        RuleKind.Account -> "@handle"
                        RuleKind.Website -> "Website"
                    })
                },
                supportingText = {
                    Text(error ?: when (kind) {
                        RuleKind.Word -> "Matches whole words, in any case"
                        RuleKind.Pattern -> "For example: crypto\\s?giveaway"
                        RuleKind.Account -> "Their posts, reposts of them and quotes. They aren't muted on X."
                        RuleKind.Website -> "Posts that link to it"
                    })
                },
                isError = error != null, singleLine = kind != RuleKind.Pattern, maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None, autoCorrectEnabled = kind == RuleKind.Word,
                    keyboardType = if (kind == RuleKind.Website) KeyboardType.Uri else KeyboardType.Text, imeAction = ImeAction.Done,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            if (kind == RuleKind.Pattern) {
                val hit = clean != null && error == null && sample.isNotEmpty() && FilterRule.matches(clean, sample)
                OutlinedTextField(
                    sample, { sample = it }, label = { Text("Try it on some text") }, maxLines = 4,
                    supportingText = { Text(if (sample.isEmpty() || clean == null || error != null) "" else if (hit) "Matches: this post would be filtered" else "Doesn't match") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text("When a post matches", style = MaterialTheme.typography.titleSmall)
            ConnectedChoiceGroup(RuleAction.entries, action, { action = it }, { if (it == RuleAction.Hide) "Hide it" else "Collapse it" })
            Text(
                if (action == RuleAction.Hide) "The post is gone from your feeds and replies." else "A small row says why, and Show opens it.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("For how long", style = MaterialTheme.typography.titleSmall)
            ChoiceChipsRow(lasts, last, { last = it }, { it.label }, contentPadding = PaddingValues(0.dp))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (rule != null) TextButton(onClick = { deleteRule(container, nav, rule); close() }, contentPadding = PaddingValues(0.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Delete, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Delete")
                }
                Spacer(Modifier.weight(1f))
                Button(
                    enabled = clean != null && error == null,
                    onClick = {
                        val v = clean ?: return@Button
                        val ends = if (last.keep) rule?.expiresAt else last.ms?.let { System.currentTimeMillis() + it }
                        saveRule(container, nav, FilterRule(rule?.id ?: UUID.randomUUID().toString(), kind, v, action, ends))
                        close()
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text(if (rule == null) "Add filter" else "Save") }
            }
        }
    }
}
