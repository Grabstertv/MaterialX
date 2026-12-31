package com.grabsterstudios.materialx.ui.post

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import com.grabsterstudios.materialx.AppContainer
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.network.EmbedLinks
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.Navigator
import kotlinx.coroutines.launch

/** Every way to take a post's link out of the app, for its share button and a screen reader's actions. */
internal class PostShare(
    private val container: AppContainer, private val context: Context, private val nav: Navigator, private val clip: (String) -> Unit,
) {
    private fun link(post: Post) = container.cleanLink(post.url())
    /** A link that unfurls with the post's media in Discord, Telegram… (host chosen in App Settings). */
    private fun embed(post: Post) = EmbedLinks.link(post.author.handle, post.id, container.embedHost.value)

    fun copyLink(post: Post) { clip(link(post)); nav.showMessage("Link copied") }
    fun copyEmbed(post: Post) { clip(embed(post)); nav.showMessage("Embed link copied") }
    fun shareLink(post: Post) = send(link(post))
    fun shareEmbed(post: Post) = send(embed(post))

    private fun send(text: String) = context.startActivity(
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null),
    )
}

@Composable
internal fun rememberPostShare(): PostShare {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val nav = LocalNavigator.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return remember(container, context, nav, clipboard) {
        PostShare(container, context, nav) { text -> scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("link", text))) } }
    }
}

/** The share button's menu: copy or send the post's link, or its embed link. */
@Composable
internal fun ShareMenu(post: Post, open: Boolean, onDismiss: () -> Unit) {
    val share = rememberPostShare()
    DropdownMenu(open, onDismissRequest = onDismiss, shape = MaterialTheme.shapes.large) {
        DropdownMenuItem(
            text = { Text("Copy link") }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
            onClick = { onDismiss(); share.copyLink(post) },
        )
        DropdownMenuItem(
            text = { Text("Copy embed link") }, leadingIcon = { Icon(Icons.Outlined.Link, null) },
            onClick = { onDismiss(); share.copyEmbed(post) },
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Share link…") }, leadingIcon = { Icon(Icons.Outlined.Share, null) },
            onClick = { onDismiss(); share.shareLink(post) },
        )
        DropdownMenuItem(
            text = { Text("Share embed link…") }, leadingIcon = { Icon(Icons.Outlined.Share, null) },
            onClick = { onDismiss(); share.shareEmbed(post) },
        )
    }
}
