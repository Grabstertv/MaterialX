package com.grabsterstudios.materialx.ui.settings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Gif
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.data.Translator
import com.grabsterstudios.materialx.model.PhotoQuality
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.ViewSidebar
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.GTranslate
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import com.grabsterstudios.materialx.ui.post.CardPosition
import kotlinx.coroutines.launch

/** A settings sub-page: large collapsing title over a list of grouped cards (same look as App Settings). */
@Composable
internal fun SettingsPage(title: String, subtitle: String?, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title) },
                subtitle = subtitle?.let { { Text(it) } },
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
            content()
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

/** Settings for what the feeds show: how posts read and how media plays. */
@Composable
fun FeedSettingsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val shortenLong by container.shortenLongPosts.collectAsStateWithLifecycle()
    val newPosts by container.settings.newPostsButton.collectAsStateWithLifecycle(true)
    val autoplayGifs by container.autoplayGifs.collectAsStateWithLifecycle()
    val carousel by container.mediaCarousel.collectAsStateWithLifecycle()
    val actual by container.mediaActual.collectAsStateWithLifecycle()
    val pip by container.videoPip.collectAsStateWithLifecycle()
    val translator = container.translator
    val translateAuto by translator.auto.collectAsStateWithLifecycle()
    val engine by translator.engine.collectAsStateWithLifecycle()
    val translateTo by translator.target.collectAsStateWithLifecycle()
    var enginePicker by remember { mutableStateOf(false) }
    val photoQuality by container.photoQuality.collectAsStateWithLifecycle()
    val sideColumn by container.sideColumn.collectAsStateWithLifecycle()
    var qualityPicker by remember { mutableStateOf(false) }
    val phoneLanguage = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    var languagePicker by remember { mutableStateOf(false) }
    val nav = com.grabsterstudios.materialx.ui.nav.LocalNavigator.current
    // Offline posts (D70): how many, how much room, and a way to free it.
    val kept by container.offline.kept.collectAsStateWithLifecycle()
    val saving by container.offline.saving.collectAsStateWithLifecycle()
    var usage by remember { mutableStateOf(0 to 0L) }
    LaunchedEffect(kept, saving.isEmpty()) { usage = container.offline.usage() }
    var clearing by remember { mutableStateOf(false) }
    SettingsPage("Feed", "What you see while scrolling", onBack) {
        item { GroupLabel("Posts") }
        item {
            SwitchRow(
                Icons.AutoMirrored.Outlined.ShortText, "Shorten long posts", null,
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.First,
                checked = shortenLong,
            ) { v -> scope.launch { container.settings.setShortenLongPosts(v) } }
        }
        item {
            SwitchRow(
                Icons.Outlined.ArrowUpward, "New posts button", null,
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                checked = newPosts,
            ) { v -> scope.launch { container.settings.setNewPostsButton(v) } }
        }
        item {
            SwitchRow(
                Icons.Outlined.ViewSidebar, "Trends beside Home", "On the unfolded screen, until you open a post",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last,
                checked = sideColumn,
            ) { v -> scope.launch { container.settings.setSideColumn(v) } }
        }
        item { GroupLabel("Translation") }
        item {
            SwitchRow(
                Icons.Outlined.Translate, "Translate automatically", "Posts in other languages show translated, with the original a tap away",
                scheme.tertiaryContainer, scheme.onTertiaryContainer, CircleShape, CardPosition.First,
                checked = translateAuto,
            ) { v -> scope.launch { container.settings.setTranslateAuto(v) } }
        }
        item {
            SettingsRow(
                Icons.Outlined.GTranslate, "Translator",
                if (engine == Translator.ENGINE_DEVICE) "On this phone (private, works offline)" else "X's translator",
                scheme.tertiaryContainer, scheme.onTertiaryContainer, CircleShape, CardPosition.Middle,
            ) { enginePicker = true }
        }
        item {
            SettingsRow(
                Icons.Outlined.Language, "Translate to",
                translateTo.takeIf { it.isNotBlank() }?.let { Translator.languageName(it) } ?: "Phone language (${Translator.languageName(phoneLanguage)})",
                scheme.tertiaryContainer, scheme.onTertiaryContainer, CircleShape,
                if (engine == Translator.ENGINE_DEVICE) CardPosition.Middle else CardPosition.Last,
            ) { languagePicker = true }
        }
        if (engine == Translator.ENGINE_DEVICE) item {
            SettingsRow(
                Icons.Outlined.DeleteSweep, "Delete downloaded languages", "They download again when needed",
                scheme.tertiaryContainer, scheme.onTertiaryContainer, CircleShape, CardPosition.Last,
            ) {
                container.appScope.launch {
                    runCatching { translator.deleteModels() }
                        .onSuccess { n -> nav.showMessage(if (n == 0) "No languages downloaded" else "Deleted $n language${if (n == 1) "" else "s"}") }
                        .onFailure { nav.showMessage("Couldn't delete the languages") }
                }
            }
        }
        item { GroupLabel("Media") }
        item {
            SwitchRow(
                Icons.Outlined.Gif, "Autoplay GIFs", null,
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.First,
                checked = autoplayGifs,
            ) { v -> scope.launch { container.settings.setAutoplayGifs(v) } }
        }
        item {
            SwitchRow(
                Icons.Outlined.ViewCarousel, "Photo carousel", null,
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                checked = carousel,
            ) { v -> scope.launch { container.settings.setMediaCarousel(v) } }
        }
        item {
            SwitchRow(
                Icons.Outlined.AspectRatio, "Uncropped media", "Photos and videos keep their real shape; the grid still crops",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
                checked = actual,
            ) { v -> scope.launch { container.settings.setMediaActual(v) } }
        }
        item {
            SettingsRow(
                Icons.Outlined.HighQuality, "Photo quality", photoQualityLabel(photoQuality),
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Middle,
            ) { qualityPicker = true }
        }
        item {
            SwitchRow(
                Icons.Outlined.PictureInPictureAlt, "Picture-in-picture", "Continue playing videos in a miniature player on top of other apps",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last,
                checked = pip,
            ) { v -> scope.launch { container.settings.setVideoPip(v) } }
        }
        item { GroupLabel("Offline posts") }
        item {
            SettingsRow(
                Icons.Outlined.OfflinePin, "Kept on this phone",
                if (kept.isEmpty()) "None yet. Pick Keep offline in a post's menu"
                else "${kept.size} post${if (kept.size == 1) "" else "s"} · ${android.text.format.Formatter.formatShortFileSize(context, usage.second)}",
                scheme.primaryContainer, scheme.onPrimaryContainer, CircleShape,
                if (kept.isEmpty()) CardPosition.Single else CardPosition.First,
            ) { nav.open(com.grabsterstudios.materialx.ui.nav.BookmarksKey) }
        }
        if (kept.isNotEmpty()) item {
            SettingsRow(
                Icons.Outlined.DeleteSweep, "Remove all", "They stay in your bookmarks",
                scheme.primaryContainer, scheme.onPrimaryContainer, CircleShape, CardPosition.Last,
            ) { clearing = true }
        }
    }
    if (clearing) AlertDialog(
        onDismissRequest = { clearing = false },
        icon = { Icon(Icons.Outlined.DeleteSweep, null) },
        title = { Text("Remove every offline copy?") },
        text = { Text("The posts stay in your bookmarks; only what this phone stored goes.") },
        confirmButton = {
            TextButton(onClick = {
                clearing = false
                container.appScope.launch { container.offline.clear(); nav.showMessage("Offline copies removed") }
            }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { clearing = false }) { Text("Cancel") } },
    )
    if (enginePicker) ChoiceDialog(
        "Translator",
        listOf(Translator.ENGINE_X to "X's translator", Translator.ENGINE_DEVICE to "On this phone"),
        engine,
        note = "On this phone uses Google's ML Kit: each language downloads once (about 30 MB), then translating is private and works offline.",
        onDismiss = { enginePicker = false },
    ) { scope.launch { container.settings.setTranslator(it) } }
    if (qualityPicker) ChoiceDialog(
        "Photo quality",
        PhotoQuality.entries.map { it.name to photoQualityLabel(it) },
        photoQuality.name,
        note = "How photos load while you scroll. Opening one always loads the full picture.",
        onDismiss = { qualityPicker = false },
    ) { scope.launch { container.settings.setPhotoQuality(PhotoQuality.valueOf(it)) } }
    if (languagePicker) ChoiceDialog(
        "Translate to",
        listOf("" to "Phone language") + TRANSLATE_TARGETS.map { it to (Translator.languageName(it) ?: it) },
        translateTo,
        onDismiss = { languagePicker = false },
    ) { scope.launch { container.settings.setTranslateTo(it) } }
}

private fun photoQualityLabel(q: PhotoQuality) = when (q) {
    PhotoQuality.Auto -> "Sharp on Wi-Fi, smaller on mobile data"
    PhotoQuality.Sharp -> "Always sharp"
    PhotoQuality.Saver -> "Data saver"
}

/** Languages offered as a translation target (both translators know them). */
internal val TRANSLATE_TARGETS = listOf(
    "en", "es", "pt", "fr", "de", "it", "nl", "pl", "tr", "ru", "uk", "ar", "hi", "bn", "ur", "id", "ms", "th", "vi",
    "ja", "ko", "zh", "fa", "he", "el", "sv", "da", "no", "fi", "cs", "ro", "hu",
)

/** Pick one of [options] (key to label); saves at once. */
@Composable
internal fun ChoiceDialog(
    title: String, options: List<Pair<String, String>>, current: String, note: String? = null,
    onDismiss: () -> Unit, onPick: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp)) }
                options.forEach { (key, label) ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium)
                            .selectable(current == key, role = Role.RadioButton) { onPick(key); onDismiss() },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = current == key, onClick = null)
                        Text(label, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
