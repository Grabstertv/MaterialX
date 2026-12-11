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
import androidx.compose.runtime.remember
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
import com.grabsterstudios.materialx.ui.login.syncWebCookies
import androidx.compose.runtime.key
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun applySystemBars(dark: Boolean) {
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        window.isNavigationBarContrastEnforced = false
        window.isStatusBarContrastEnforced = false
    }

    /** The play / pause button of the picture-in-picture window (D57). */
    private val pipToggle = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: android.content.Intent) { MediaWindow.toggle?.invoke() }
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
        androidx.core.content.ContextCompat.registerReceiver(
            this, pipToggle, android.content.IntentFilter(MediaWindow.ACTION_TOGGLE), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        setContent {
            val theme by container.settings.theme.collectAsStateWithLifecycle(ThemeSettings())
            // A full-screen photo or video wants light icons over its black backdrop (D57).
            val dark = theme.isDark() || MediaWindow.lightIcons
            // Bars stay transparent; icon contrast follows the app's own dark mode, not the system's.
            // Folding or unfolding moves the window to the other screen, and the system then resets
            // the icon colours to the phone's own mode: apply them again on every configuration
            // change, and once more a moment later in case the reset lands after it.
            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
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
private fun ComponentActivity.handleDeepLink(intent: android.content.Intent?) {
    val container = (application as MaterialXApp).container
    val i = intent ?: return
    val n = com.grabsterstudios.materialx.data.XNotifications
    val key = deepLinkTarget(i.flags, i.getStringExtra(n.EXTRA_POST), i.getStringExtra(n.EXTRA_PROFILE), i.getStringExtra(n.EXTRA_TAB))
        ?: i.data?.takeIf { i.action == android.content.Intent.ACTION_VIEW && i.flags and android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0 }
            ?.let { linkTarget(it.toString()) }
    i.removeExtra(n.EXTRA_POST); i.removeExtra(n.EXTRA_PROFILE); i.removeExtra(n.EXTRA_TAB)
    i.data = null
    setIntent(i)
    if (key != null) container.deepLinks.tryEmit(key)
}

/** The screen for an X link opened from another app (D53). */
internal fun linkTarget(url: String): androidx.navigation3.runtime.NavKey? {
    return when (val link = com.grabsterstudios.materialx.model.XLinks.parse(url) ?: return null) {
        is com.grabsterstudios.materialx.model.XLink.Post -> com.grabsterstudios.materialx.ui.nav.PostKey(link.id)
        is com.grabsterstudios.materialx.model.XLink.Profile -> com.grabsterstudios.materialx.ui.nav.ProfileKey(link.handle)
        is com.grabsterstudios.materialx.model.XLink.Search -> com.grabsterstudios.materialx.ui.nav.SearchKey(link.query)
        is com.grabsterstudios.materialx.model.XLink.Community -> com.grabsterstudios.materialx.ui.nav.CommunityKey(link.id)
        com.grabsterstudios.materialx.model.XLink.Notifications -> com.grabsterstudios.materialx.ui.nav.NotificationsKey
        com.grabsterstudios.materialx.model.XLink.Home -> com.grabsterstudios.materialx.ui.nav.HomeKey
        is com.grabsterstudios.materialx.model.XLink.Web -> com.grabsterstudios.materialx.ui.nav.WebKey(link.url, "X")
    }
}

/** Where a launch intent points, or null (none, or a replay from Recents). */
internal fun deepLinkTarget(flags: Int, post: String?, profile: String?, tab: String?): androidx.navigation3.runtime.NavKey? {
    if (flags and android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    return post?.let { com.grabsterstudios.materialx.ui.nav.PostKey(it) }
        ?: profile?.let { com.grabsterstudios.materialx.ui.nav.ProfileKey(it) }
        ?: tab?.let { com.grabsterstudios.materialx.ui.nav.NotificationsKey }
}

private enum class Root { Loading, Login, AddAccount, Main }

@Composable
private fun AppRoot(container: AppContainer) {
    var root by rememberSaveable { mutableStateOf(Root.Loading) }
    val scope = rememberCoroutineScope()
    val accounts by container.accounts.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (root == Root.Loading) root = if (container.api.session()?.isValid == true) Root.Main else Root.Login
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
                        com.grabsterstudios.materialx.ui.web.WebViewCache.clear()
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
                    onLogout = { scope.launch { if (!container.signOutActive()) root = Root.Login } },
                    onAddAccount = { root = Root.AddAccount },
                )
            }
        }
    }
}

/** Second pass after a configuration change: the system can reset the bar colours just after it. */
private const val BAR_REAPPLY_MS = 400L
