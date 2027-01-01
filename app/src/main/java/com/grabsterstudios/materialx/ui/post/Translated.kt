package com.grabsterstudios.materialx.ui.post

import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.data.Translator
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.Translation
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import kotlinx.coroutines.launch

/**
 * A post's translation as shown (D67): what came back, and whether the original is showing. One
 * per post and language, shared by the header badge, the text and the ⋮ menu (see [Translator.ui]).
 */
@Stable
class TranslationUi(val post: Post) {
    var result by mutableStateOf<Translation?>(null)
    var showOriginal by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var failed by mutableStateOf(false)
    val showing: Boolean get() = result != null && !showOriginal
}

/**
 * The translation state for [post], or null when it's already in your language. With
 * "Translate automatically" on (the default) it's fetched as soon as the post shows.
 */
@Composable
fun rememberTranslation(post: Post): TranslationUi? {
    val translator = LocalAppContainer.current.translator
    val auto by translator.auto.collectAsStateWithLifecycle()
    val engine by translator.engine.collectAsStateWithLifecycle()
    val target by translator.target.collectAsStateWithLifecycle()
    // Read after a fetch too: a post that turned out to be in your language drops out.
    val same = translator.sameLanguage.contains(post.id)
    if (same || !translator.needed(post)) return null
    val ui = translator.ui(post)
    LaunchedEffect(post.id, auto, engine, target) {
        if (!auto || ui.result != null || ui.loading) return@LaunchedEffect
        ui.loading = true
        ui.result = runCatching { translator.translate(post) }.getOrNull()
        ui.failed = ui.result == null
        ui.loading = false
    }
    return ui
}

/**
 * The header badge of a translated post: "Translated", or "Original" while the original shows.
 * Tapping it flips between the two. Takes no room of its own (it sits beside the ⋮ menu).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TranslationBadge(post: Post, compact: Boolean = false, modifier: Modifier = Modifier) {
    val ui = rememberTranslation(post) ?: return
    val r = ui.result
    AnimatedVisibility(
        r != null, modifier,
        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) + scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale = 0.8f),
        exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()) + scaleOut(targetScale = 0.8f),
    ) {
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val from = r?.let { it.sourceName ?: Translator.languageName(it.sourceLanguage ?: post.lang) }
        val original = ui.showOriginal
        // On the highlighted card the usual tones are the card's own (D89).
        val scheme = MaterialTheme.colorScheme
        val card = com.grabsterstudios.materialx.designsystem.LocalActionColors.current?.takeIf { it.selected }
        Surface(
            onClick = { ui.showOriginal = !ui.showOriginal },
            shape = CircleShape,
            color = if (original) card?.rest ?: scheme.surfaceContainerHighest else card?.repostOn ?: scheme.secondaryContainer,
            contentColor = if (original) card?.onRest ?: scheme.onSurfaceVariant else card?.onRepostOn ?: scheme.onSecondaryContainer,
            modifier = Modifier.semantics {
                contentDescription = if (original) "Showing the original. Show the translation" else "Translated" + (from?.let { " from $it" } ?: "") + ". Show the original"
            },
        ) {
            Row(
                Modifier.height(28.dp).padding(horizontal = Space.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                Icon(Icons.Outlined.Translate, null, Modifier.size(16.dp))
                if (!compact) AnimatedContent(
                    original, label = "badge",
                    transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
                ) { Text(if (it) "Original" else "Translated", style = MaterialTheme.typography.labelMedium) }
            }
        }
    }
}

/** The post menu's translation entries: show original / translation, the other translator, or translate now. */
@Composable
fun TranslationMenuItems(post: Post, close: () -> Unit) {
    val translator = LocalAppContainer.current.translator
    val engine by translator.engine.collectAsStateWithLifecycle()
    val ui = rememberTranslation(post) ?: return
    val scope = rememberCoroutineScope()
    val nav = LocalNavigator.current
    val other = if (engine == Translator.ENGINE_DEVICE) Translator.ENGINE_X else Translator.ENGINE_DEVICE
    fun fetch(with: String) {
        ui.loading = true; ui.failed = false; ui.showOriginal = false
        scope.launch {
            val r = runCatching { translator.translate(ui.post, with) }
                .onFailure { android.util.Log.w("MXTranslate", "translate with $with failed", it) }
            r.getOrNull()?.let { ui.result = it } ?: run {
                ui.failed = true
                nav.showMessage(r.exceptionOrNull()?.message ?: if (translator.sameLanguage.contains(post.id)) "This post is already in your language" else "Couldn't translate this post")
            }
            ui.loading = false
        }
    }
    val icon: @Composable () -> Unit = { Icon(Icons.Outlined.Translate, null) }
    val r = ui.result
    if (r == null) {
        DropdownMenuItem(text = { Text(if (ui.loading) "Translating…" else "Translate post") }, leadingIcon = icon, enabled = !ui.loading, onClick = { close(); fetch(engine) })
        return
    }
    DropdownMenuItem(
        text = { Text(if (ui.showOriginal) "Show translation" else "Show original") }, leadingIcon = icon,
        onClick = { close(); ui.showOriginal = !ui.showOriginal },
    )
    DropdownMenuItem(
        text = { Text(if (other == Translator.ENGINE_DEVICE) "Translate on this phone" else "Translate with X") },
        leadingIcon = { Icon(Icons.Outlined.Translate, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        onClick = { close(); fetch(other) },
    )
}
