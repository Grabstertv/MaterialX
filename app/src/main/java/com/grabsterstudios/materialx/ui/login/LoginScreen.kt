package com.grabsterstudios.materialx.ui.login

import com.grabsterstudios.materialx.designsystem.Space
import com.grabsterstudios.materialx.ui.web.WebViewCache
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import android.annotation.SuppressLint
import android.webkit.CookieManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.grabsterstudios.materialx.network.WebConfigDiscovery
import com.grabsterstudios.materialx.network.XSession
import kotlinx.coroutines.delay
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.grabsterstudios.materialx.BuildConfig
import java.net.URLDecoder
import kotlinx.coroutines.suspendCancellableCoroutine

private const val LOGIN_URL = "https://x.com/i/flow/login"

/**
 * Sign-in happens on X's own login page inside a WebView (we never see the password).
 * As soon as the session cookies exist we capture them and leave.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginScreen(onLoggedIn: (XSession) -> Unit, onCancel: (() -> Unit)? = null) {
    var loading by remember { mutableStateOf(true) }
    var done by remember { mutableStateOf(false) }
    // Adding an account starts from an empty cookie jar, or we'd just recapture the current one.
    var ready by remember { mutableStateOf(onCancel == null) }
    if (onCancel != null) BackHandler(onBack = onCancel)

    // Poll cookies: the login flow is an SPA, so page-finished callbacks aren't reliable.
    LaunchedEffect(Unit) {
        if (!ready) {
            suspendCancellableCoroutine { c ->
                CookieManager.getInstance().removeAllCookies { c.resume(Unit) { _, _, _ -> } }
            }
            ready = true
        }
        while (!done) {
            captureSession()?.let { done = true; onLoggedIn(it) }
            delay(700)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (onCancel != null) "Add an account" else "Sign in to X") },
                navigationIcon = {
                    if (onCancel != null) {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Cancel")
                        }
                    }
                },
                contentPadding = Space.bar,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            var renderKey by remember { mutableIntStateOf(0) }
            if (ready) key(renderKey) {
                AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        // AndroidView defaults to WRAP_CONTENT, which makes Chromium resolve
                        // vh/dvh/% heights to 0 and the onboarding page renders off-screen.
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        // Look like regular mobile Chrome (the default WebView UA contains "; wv").
                        settings.userAgentString = WebConfigDiscovery.USER_AGENT
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                                Log.d("MXWeb", "${m.messageLevel()} ${m.message()} @${m.sourceId()}:${m.lineNumber()}")
                                return true
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            // The page's renderer crashed or was killed for memory: a fresh WebView takes its place
                            // (and loads the page again) instead of the whole app going down with it.
                            override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                                WebViewCache.markDead(view)
                                renderKey++
                                return true
                            }
                            override fun onReceivedHttpError(v: WebView?, r: WebResourceRequest?, e: WebResourceResponse?) {
                                Log.d("MXWeb", "HTTP ${e?.statusCode} ${r?.url}")
                            }
                            override fun onPageFinished(view: WebView?, url: String?) {
                                loading = false
                            }
                        }
                        // Load only once we have a real size: the onboarding app reads the viewport
                        // height on boot and lays out at 0px if it loads during the enter animation.
                        addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
                            override fun onLayoutChange(v: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
                                if (b - t > 0 && url == null) { removeOnLayoutChangeListener(this); loadUrl(LOGIN_URL) }
                            }
                        })
                    }
                },
            )
            }
            AnimatedVisibility(loading, enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()), exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()), modifier = Modifier.align(Alignment.Center)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) { ContainedLoadingIndicator() }
            }
        }
    }
}

private fun captureSession(): XSession? {
    val cookies = CookieManager.getInstance().getCookie("https://x.com") ?: return null
    val session = XSession(cookies)
    if (!session.isValid) return null
    val twid = session.cookie("twid")?.let { URLDecoder.decode(it, "UTF-8") } // "u=123"
    return session.copy(userId = twid?.substringAfter("u=")?.trim('"'))
}

/** Puts [session]'s cookies in the WebView jar so the Grok/Chat/web screens act as that account. */
fun syncWebCookies(session: XSession, done: () -> Unit = {}) {
    val cm = CookieManager.getInstance()
    cm.removeAllCookies { _ ->
        session.cookies.split(';').map { it.trim() }.filter { '=' in it }.forEach { kv ->
            cm.setCookie("https://x.com", "$kv; Domain=.x.com; Path=/; Secure")
        }
        cm.flush()
        done()
    }
}

/**
 * Makes sure the WebView is signed in as the app's active account before a web page opens, and at
 * startup: its cookies are missing (closed during "Add account") or another account's (seen on
 * 2026-12-24 after switching), and then X's pages would act as the wrong person.
 */
suspend fun matchWebCookies(session: XSession) {
    if (!isWebSessionOf(CookieManager.getInstance().getCookie("https://x.com"), session)) suspendCancellableCoroutine { c ->
        syncWebCookies(session) { c.resume(Unit) { _, _, _ -> } }
    }
}

/** Whether the cookies in [jar] sign in as [session]'s account. X may renew that account's tokens there, so its id decides when known. */
internal fun isWebSessionOf(jar: String?, session: XSession): Boolean {
    val web = XSession(jar ?: return false)
    if (!web.isValid) return false
    val webId = web.cookie("twid")?.let { URLDecoder.decode(it, "UTF-8") }?.substringAfter("u=")?.trim('"')
    return if (webId != null && session.userId != null) webId == session.userId else web.authToken == session.authToken
}

/** Logging out clears the WebView's cookies too, so the next login starts clean. */
fun clearWebCookies() {
    CookieManager.getInstance().removeAllCookies(null)
    CookieManager.getInstance().flush()
}
