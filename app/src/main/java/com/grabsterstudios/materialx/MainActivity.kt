package com.grabsterstudios.materialx

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import android.graphics.Color
import com.grabsterstudios.materialx.designsystem.isDark
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.grabsterstudios.materialx.designsystem.MaterialXTheme
import com.grabsterstudios.materialx.designsystem.ThemeSettings
import com.grabsterstudios.materialx.ui.shell.AppShell
import com.grabsterstudios.materialx.ui.media.MediaWindow
import androidx.compose.runtime.CompositionLocalProvider
import com.grabsterstudios.materialx.ui.login.LoginScreen
import com.grabsterstudios.materialx.ui.login.restoreWebCookies
import com.grabsterstudios.materialx.ui.login.syncWebCookies
import androidx.compose.runtime.key
import kotlinx.coroutines.launch
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.content.ContextCompat
import androidx.navigation3.runtime.NavKey
import com.grabsterstudios.materialx.data.XNotifications
import com.grabsterstudios.materialx.model.XLink
import com.grabsterstudios.materialx.model.XLinks
import com.grabsterstudios.materialx.ui.nav.CommunityKey
import com.grabsterstudios.materialx.ui.nav.ListKey
import com.grabsterstudios.materialx.ui.nav.HomeKey
import com.grabsterstudios.materialx.ui.nav.NotificationsKey
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.nav.ProfileKey
import com.grabsterstudios.materialx.ui.nav.SearchKey
import com.grabsterstudios.materialx.ui.nav.WebKey
import com.grabsterstudios.materialx.ui.web.WebViewCache

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun applySystemBars(dark: Boolean) {
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        window.isNavigationBarContrastEnforced = false
    }

    /** The play / pause button of the picture-in-picture window (D57). */
    private val pipToggle = object : BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent) { MediaWindow.toggle?.invoke() }
    }

    override fun onDestroy() {
        unregisterReceiver(pipToggle)
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as MaterialXApp).container
        if (savedInstanceState == null) handleDeepLink(intent)
        addOnPictureInPictureModeChangedListener { MediaWindow.inPip = it.isInPictureInPictureMode }
        ContextCompat.registerReceiver(
            this, pipToggle, IntentFilter(MediaWindow.ACTION_TOGGLE), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        setContent {
            val theme by container.settings.theme.collectAsStateWithLifecycle(ThemeSettings())
            // A full-screen photo or video wants light icons over its black backdrop (D57).
            val dark = theme.isDark() || MediaWindow.lightIcons
            // Bars stay transparent; icon contrast follows the app's own dark mode, not the system's.
            // Folding or unfolding moves the window to the other screen, and the system then resets
            // the icon colours to the phone's own mode: apply them again on every configuration
            // change, and once more a moment later in case the reset lands after it.
            val configuration = LocalConfiguration.current
            LaunchedEffect(dark, configuration) {
                applySystemBars(dark)
                kotlinx.coroutines.delay(BAR_REAPPLY_MS)
                applySystemBars(dark)
            }
            MaterialXTheme(theme) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    CompositionLocalProvider(LocalAppContainer provides container) { AppRoot(container) }
                }
            }
        }
    }
}

/**
 * A tapped system notification: open its post, profile or the Notifications tab, once. The extras
 * are removed after use, and a relaunch from Recents (which replays the activity's first intent)
 * is ignored, so reopening the app never jumps back to an old notification's page.
 */
private fun ComponentActivity.handleDeepLink(intent: Intent?) {
    val container = (application as MaterialXApp).container
    val i = intent ?: return
    val n = XNotifications
    val key = deepLinkTarget(i.flags, i.getStringExtra(n.EXTRA_POST), i.getStringExtra(n.EXTRA_PROFILE), i.getStringExtra(n.EXTRA_TAB))
        ?: i.data?.takeIf { i.action == Intent.ACTION_VIEW && i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0 }
            ?.let { linkTarget(it.toString()) }
    i.removeExtra(n.EXTRA_POST); i.removeExtra(n.EXTRA_PROFILE); i.removeExtra(n.EXTRA_TAB)
    i.data = null
    setIntent(i)
    if (key != null) container.deepLinks.tryEmit(key)
}

/** The screen for an X link opened from another app (D53). */
internal fun linkTarget(url: String): NavKey? {
    return when (val link = XLinks.parse(url) ?: return null) {
        is XLink.Post -> PostKey(link.id)
        is XLink.Profile -> ProfileKey(link.handle)
        is XLink.Search -> SearchKey(link.query)
        is XLink.Community -> CommunityKey(link.id)
        is XLink.XListLink -> ListKey(link.id)
        is XLink.SpaceLink -> com.grabsterstudios.materialx.ui.nav.SpaceKey(link.id)
        XLink.Notifications -> NotificationsKey
        XLink.Home -> HomeKey
        is XLink.Web -> WebKey(link.url, "X")
    }
}

/** Where a launch intent points, or null (none, or a replay from Recents). */
internal fun deepLinkTarget(flags: Int, post: String?, profile: String?, tab: String?): NavKey? {
    if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    return post?.let { PostKey(it) }
        ?: profile?.let { ProfileKey(it) }
        ?: tab?.let { NotificationsKey }
}

private enum class Root { Loading, Login, AddAccount, Main }

@Composable
private fun AppRoot(container: AppContainer) {
    var root by rememberSaveable { mutableStateOf(Root.Loading) }
    val scope = rememberCoroutineScope()
    val accounts by container.accounts.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        val session = container.api.session()?.takeIf { it.isValid }
        if (session != null && root != Root.AddAccount) restoreWebCookies(session)
        if (root == Root.Loading) root = if (session != null) Root.Main else Root.Login
    }

    // The last account signed out (from the drawer, Accounts, or an expired session): log in again.
    LaunchedEffect(accounts.accounts.isEmpty(), root) {
        if (root == Root.Main && accounts.accounts.isEmpty() && container.api.session() == null) root = Root.Login
    }

    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = root,
        transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
        label = "root",
    ) { r ->
        when (r) {
            Root.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ContainedLoadingIndicator() }
            Root.Login, Root.AddAccount -> LoginScreen(
                onLoggedIn = { session ->
                    scope.launch {
                        container.interactions.reset()
                        WebViewCache.clear()
                        container.viewer.value = null
                        container.api.setSession(session)
                        root = Root.Main
                    }
                },
                // Cancelling an add puts the active account's cookies back in the WebView.
                onCancel = if (r == Root.AddAccount) {
                    {
                        scope.launch {
                            container.api.session()?.let { syncWebCookies(it) }
                            root = Root.Main
                        }
                    }
                } else null,
            )
            // Everything under the shell (stacks, timelines, scroll) belongs to one account.
            Root.Main -> key(accounts.activeId) {
                AppShell(
                    onLogout = { scope.launch { accounts.active?.id?.let { container.signOut(it) } } },
                    onAddAccount = { root = Root.AddAccount },
                )
            }
        }
    }
}

/** Second pass after a configuration change: the system can reset the bar colours just after it. */
private const val BAR_REAPPLY_MS = 400L
