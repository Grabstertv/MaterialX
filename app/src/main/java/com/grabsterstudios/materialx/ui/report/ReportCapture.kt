package com.grabsterstudios.materialx.ui.report

import java.net.URLEncoder
import androidx.core.graphics.createBitmap
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.navigation3.runtime.NavKey
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.ui.nav.BookmarksKey
import com.grabsterstudios.materialx.ui.nav.CommunitiesKey
import com.grabsterstudios.materialx.ui.nav.CommunityKey
import com.grabsterstudios.materialx.ui.nav.FollowListKey
import com.grabsterstudios.materialx.ui.nav.HomeKey
import com.grabsterstudios.materialx.ui.nav.ListsKey
import com.grabsterstudios.materialx.ui.nav.NotificationsKey
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.nav.ProfileKey
import com.grabsterstudios.materialx.ui.nav.SearchKey
import com.grabsterstudios.materialx.ui.nav.SelfProfileKey
import com.grabsterstudios.materialx.ui.nav.WebKey
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import androidx.compose.ui.node.RootForTest

/** One node of the app screen's accessibility (semantics) tree, with its real text. */
data class ScreenNode(
    val role: String?, val tag: String?, val text: String?, val description: String?, val input: String?,
    val clickable: Boolean, val selected: Boolean?, val bounds: String, val children: List<ScreenNode>,
)

/** The app side of a report, taken the moment it's summoned (before the report screen opens). */
data class AppSnapshot(
    val tab: String,
    val stack: List<NavKey>,
    val tree: ScreenNode?,
    val screenshot: Bitmap?,
    /** The same screen on x.com, if it has one. */
    val siteUrl: String?,
    /** The post the report is about (from its menu). */
    val subject: Post?,
    val widthDp: Int,
    val heightDp: Int,
)

/** Where reports come from: the shell keeps [current] up to date; summoning takes a [AppSnapshot]. */
@Stable
class ReportController {
    /** The current tab and its back stack, kept by the shell. */
    var current: () -> Pair<String, List<NavKey>> = { "" to emptyList() }

    /** The snapshot the report screen is building from. */
    var pending: AppSnapshot? = null

    /** Opens the report for what's on screen now (optionally about one post). */
    var start: (Post?) -> Unit = {}

    /** The viewer's handle, for site URLs of their own pages. */
    var ownHandle: String? = null

    /** Takes the app side of the screen in [view] now (tree and picture), then [then]. */
    suspend fun capture(view: View, subject: Post? = null): AppSnapshot {
        val (tab, stack) = current()
        val tree = runCatching { semanticsTree(view) }.getOrNull()
        val shot = runCatching { screenshot(view) }.getOrNull()
        val d = view.resources.displayMetrics.density
        return AppSnapshot(
            tab, stack, tree, shot,
            subject?.let { "https://x.com/i/status/${it.id}" } ?: siteUrlFor(stack.lastOrNull(), ownHandle),
            subject, (view.rootView.width / d).toInt(), (view.rootView.height / d).toInt(),
        ).also { pending = it }
    }

    companion object {
        /** The x.com page matching an app screen (null for the app's own screens, like settings). */
        fun siteUrlFor(key: NavKey?, ownHandle: String?): String? = when (key) {
            null, HomeKey -> "https://x.com/home"
            is PostKey -> "https://x.com/i/status/${key.id}"
            is ProfileKey -> "https://x.com/${key.handle}"
            is SearchKey -> key.query?.let { "https://x.com/search?q=" + URLEncoder.encode(it, "UTF-8") } ?: "https://x.com/explore"
            NotificationsKey -> "https://x.com/notifications"
            BookmarksKey -> "https://x.com/i/bookmarks"
            CommunitiesKey -> "https://x.com/i/communities"
            is CommunityKey -> "https://x.com/i/communities/${key.id}"
            is FollowListKey -> "https://x.com/${key.handle}/" + when (key.kind) { "Followers" -> "followers"; "Verified" -> "verified_followers"; "Known" -> "followers_you_follow"; else -> "following" }
            SelfProfileKey -> ownHandle?.let { "https://x.com/$it" }
            ListsKey -> ownHandle?.let { "https://x.com/$it/lists" }
            is com.grabsterstudios.materialx.ui.nav.ListKey -> "https://x.com/i/lists/${key.id}"
            is com.grabsterstudios.materialx.ui.nav.SpaceKey -> "https://x.com/i/spaces/${key.id}"
            is com.grabsterstudios.materialx.ui.nav.SpacesKey -> "https://x.com/i/spaces"
            is com.grabsterstudios.materialx.ui.nav.ListMembersKey -> "https://x.com/i/lists/${key.id}/" + if (key.kind == "Followers") "followers" else "members"
            is com.grabsterstudios.materialx.ui.nav.HiddenRepliesKey -> "https://x.com/i/status/${key.postId}/hidden"
            is WebKey -> key.url
            else -> null
        }

        private fun semanticsTree(view: View): ScreenNode? {
            val owner = (view as? RootForTest)?.semanticsOwner ?: return null
            var count = 0
            fun node(n: SemanticsNode, depth: Int): ScreenNode {
                count++
                val c = n.config
                val b = n.boundsInRoot
                return ScreenNode(
                    role = c.getOrNull(SemanticsProperties.Role)?.toString(),
                    tag = c.getOrNull(SemanticsProperties.TestTag),
                    text = c.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }?.takeIf { it.isNotBlank() },
                    description = c.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")?.takeIf { it.isNotBlank() },
                    input = c.getOrNull(SemanticsProperties.EditableText)?.text,
                    clickable = c.contains(SemanticsActions.OnClick),
                    selected = c.getOrNull(SemanticsProperties.Selected),
                    bounds = "${b.left.toInt()},${b.top.toInt()} ${b.width.toInt()}x${b.height.toInt()}",
                    children = if (depth > 60 || count > 4000) emptyList() else n.children.map { node(it, depth + 1) },
                )
            }
            return node(owner.unmergedRootSemanticsNode, 0)
        }

        private suspend fun screenshot(view: View): Bitmap? {
            val window = view.context.findActivity()?.window ?: return null
            val root = view.rootView
            if (root.width <= 0 || root.height <= 0) return null
            val bmp = createBitmap(root.width, root.height)
            return suspendCancellableCoroutine { cont ->
                PixelCopy.request(window, bmp, { result -> cont.resume(if (result == PixelCopy.SUCCESS) bmp else null) }, Handler(Looper.getMainLooper()))
            }
        }

        private tailrec fun Context.findActivity(): Activity? = when (this) {
            is Activity -> this
            is ContextWrapper -> baseContext.findActivity()
            else -> null
        }
    }
}

val LocalReport = staticCompositionLocalOf { ReportController() }

/** The screen the app was on (for the crash note), kept by the shell. */
object CurrentScreen { @Volatile var route: String = "" }
