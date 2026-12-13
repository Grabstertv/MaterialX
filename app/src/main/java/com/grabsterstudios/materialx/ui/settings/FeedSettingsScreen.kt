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
    val shortenLong by container.shortenLongPosts.collectAsStateWithLifecycle()
    val newPosts by container.settings.newPostsButton.collectAsStateWithLifecycle(true)
    val autoplayGifs by container.autoplayGifs.collectAsStateWithLifecycle()
    val carousel by container.mediaCarousel.collectAsStateWithLifecycle()
    val actual by container.mediaActual.collectAsStateWithLifecycle()
    val pip by container.videoPip.collectAsStateWithLifecycle()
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
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last,
                checked = newPosts,
            ) { v -> scope.launch { container.settings.setNewPostsButton(v) } }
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
            SwitchRow(
                Icons.Outlined.PictureInPictureAlt, "Picture-in-picture", "Continue playing videos in a miniature player on top of other apps",
                scheme.secondaryContainer, scheme.onSecondaryContainer, CircleShape, CardPosition.Last,
                checked = pip,
            ) { v -> scope.launch { container.settings.setVideoPip(v) } }
        }
    }
}
