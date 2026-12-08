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

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as MaterialXApp).container
        if (savedInstanceState == null) handleDeepLink(intent)
        setContent {
            val theme by container.settings.theme.collectAsStateWithLifecycle(ThemeSettings())
            val dark = theme.isDark()
            // Bars stay transparent; icon contrast follows the app's own dark mode, not the system's.
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }
            MaterialXTheme(theme) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    CompositionLocalProvider(LocalAppContainer provides container) { AppRoot(container) }
                }
            }
        }
    }
}

/** A tapped system notification: open its post, profile or the Notifications tab. */
private fun ComponentActivity.handleDeepLink(intent: android.content.Intent?) {
    val container = (application as MaterialXApp).container
    val extras = intent ?: return
    val key: androidx.navigation3.runtime.NavKey = extras.getStringExtra(com.grabsterstudios.materialx.data.XNotifications.EXTRA_POST)
        ?.let { com.grabsterstudios.materialx.ui.nav.PostKey(it) }
        ?: extras.getStringExtra(com.grabsterstudios.materialx.data.XNotifications.EXTRA_PROFILE)?.let { com.grabsterstudios.materialx.ui.nav.ProfileKey(it) }
        ?: extras.getStringExtra(com.grabsterstudios.materialx.data.XNotifications.EXTRA_TAB)?.let { com.grabsterstudios.materialx.ui.nav.NotificationsKey }
        ?: return
    container.deepLinks.tryEmit(key)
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
