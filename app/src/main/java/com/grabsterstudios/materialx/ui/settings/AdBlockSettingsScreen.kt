package com.grabsterstudios.materialx.ui.settings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.adblock.FilterSettings
import kotlinx.coroutines.launch

/** Ad blocking and muting (v1: timeline-level). Filter lists for the WebView arrive in Phase 7. */
@Composable
fun AdBlockSettingsScreen(onBack: () -> Unit) {
    val settings = LocalAppContainer.current.settings
    val filters by settings.filters.collectAsStateWithLifecycle(FilterSettings())
    val scope = rememberCoroutineScope()
    fun update(f: (FilterSettings) -> FilterSettings) { scope.launch { settings.updateFilters(f) } }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Content & Ad Blocking") },
                subtitle = { Text("Promoted content and mutes") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Group("Hide from timelines") {
                Toggle("Promoted posts", "Ads in Home, search, profiles and replies", filters.blockPromotedPosts) { v -> update { it.copy(blockPromotedPosts = v) } }
                Toggle("Promoted accounts", "Sponsored \"Who to follow\" suggestions", filters.blockPromotedAccounts) { v -> update { it.copy(blockPromotedAccounts = v) } }
                Toggle("Promoted trends", "Sponsored trends in Explore", filters.blockPromotedTrends) { v -> update { it.copy(blockPromotedTrends = v) } }
                Toggle("Who to follow", "All follow suggestions inserted in feeds", filters.blockWhoToFollow) { v -> update { it.copy(blockWhoToFollow = v) } }
                Toggle("Other inserts", "Premium upsells, carousels and modules", filters.blockUnsupportedInserts) { v -> update { it.copy(blockUnsupportedInserts = v) } }
            }
            WordList(
                "Muted words", "Posts containing these are hidden", "Add a word or phrase", filters.mutedKeywords,
                onAdd = { w -> update { it.copy(mutedKeywords = (it.mutedKeywords + w).distinct()) } },
                onRemove = { w -> update { it.copy(mutedKeywords = it.mutedKeywords - w) } },
            )
            WordList(
                "Muted accounts", "Hidden locally, without muting on X", "@handle", filters.mutedHandles,
                onAdd = { w -> update { it.copy(mutedHandles = (it.mutedHandles + w.removePrefix("@")).distinct()) } },
                onRemove = { w -> update { it.copy(mutedHandles = it.mutedHandles - w) } },
            )
            WordList(
                "Muted domains", "Hide posts linking to these sites", "example.com", filters.mutedDomains,
                onAdd = { w -> update { it.copy(mutedDomains = (it.mutedDomains + w.lowercase()).distinct()) } },
                onRemove = { w -> update { it.copy(mutedDomains = it.mutedDomains - w) } },
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            content()
        }
    }
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked, onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.padding(horizontal = 4.dp),
    ) { Text(title) }
}

@Composable
private fun WordList(title: String, subtitle: String, hint: String, words: List<String>, onAdd: (String) -> Unit, onRemove: (String) -> Unit) {
    var input by rememberSaveable(title) { mutableStateOf("") }
    fun add() { input.trim().takeIf { it.isNotEmpty() }?.let(onAdd); input = "" }
    Group(title) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                OutlinedTextField(
                    input, { input = it }, placeholder = { Text(hint) }, singleLine = true, modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }),
                )
                IconButton(onClick = ::add) { Icon(Icons.Filled.Add, "Add") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                words.forEach { w ->
                    InputChip(selected = false, onClick = { onRemove(w) }, label = { Text(w) }, trailingIcon = { Icon(Icons.Filled.Close, "Remove") })
                }
            }
        }
    }
}
