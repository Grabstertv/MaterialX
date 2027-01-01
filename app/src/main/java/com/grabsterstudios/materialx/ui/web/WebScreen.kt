package com.grabsterstudios.materialx.ui.web

import com.grabsterstudios.materialx.designsystem.Space
import androidx.core.net.toUri
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.toArgb
import com.grabsterstudios.materialx.model.XLink
import com.grabsterstudios.materialx.model.XLinks
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation3.runtime.NavKey
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.grabsterstudios.materialx.network.WebConfigDiscovery
import com.grabsterstudios.materialx.ui.nav.LocalBottomInset
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import com.grabsterstudios.materialx.ui.nav.CommunityKey
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.nav.ProfileKey
import com.grabsterstudios.materialx.ui.nav.WebKey
import android.content.MutableContextWrapper
import android.os.Handler
import android.os.Looper
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceResponse
import androidx.compose.ui.platform.LocalDensity
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.network.TrackerBlocklist
import com.grabsterstudios.materialx.ui.nav.LocalChromeHost
import java.io.ByteArrayInputStream

private val STATUS_URL = Regex("""^https://(?:mobile\.)?(?:x|twitter)\.com/\w{1,15}/status/(\d+)""")
private val COMMUNITY_URL = Regex("""^https://(?:mobile\.)?(?:x|twitter)\.com/i/communities/(\d+)/?(?:\?.*)?$""")
private val PROFILE_URL = Regex("""^https://(?:mobile\.)?(?:x|twitter)\.com/(\w{1,15})/?(?:\?.*)?$""")

/** First path segments that are X app routes, not handles. */
private val RESERVED = setOf(
    "home", "explore", "notifications", "messages", "search", "settings", "i", "compose", "hashtag",
    "login", "logout", "signup", "tos", "privacy", "jobs", "premium", "lists", "communities", "bookmarks", "share",
)

/** The native screen for an x.com URL, or null to stay in the WebView. */
fun nativeRouteFor(url: String): NavKey? {
    STATUS_URL.find(url)?.let { return PostKey(it.groupValues[1]) }
    COMMUNITY_URL.find(url)?.let { return CommunityKey(it.groupValues[1]) }
    (XLinks.parse(url) as? XLink.SpaceLink)?.let { return com.grabsterstudios.materialx.ui.nav.SpaceKey(it.id) }
    PROFILE_URL.find(url)?.let { m -> val h = m.groupValues[1]; if (h.lowercase() !in RESERVED) return ProfileKey(h) }
    return null
}

/**
 * X's own navigation is hidden in every WebView so only the app's bars show (D20): the bottom tab
 * bar and the profile/drawer button always; on pushed pages also X's top header, whose back
 * button and title our TopAppBar replaces.
 */
private fun chromeCss(root: Boolean): String = buildString {
    append("[data-testid=BottomBar]{display:none!important}")
    append("[data-testid=DashButton_ProfileIcon_Link]{visibility:hidden!important}")
    // Pushed pages lose X's header entirely. Root pages (Grok, Chat) keep their own top controls
    // on narrow screens, but from X's 500px breakpoint the banner is X's left nav column: hide it.
    // On narrow layouts the per-page header (back + title) is a fixed TopNavBar; ours replaces it.
    if (!root) append("header[role=banner],[data-testid=TopNavBar]{display:none!important}")
    else append("@media (min-width:500px){header[role=banner]{display:none!important}}")
}

/**
 * XChat (x.com/i/chat) is styled entirely through `--x-*` design tokens, so pointing them at the
 * app's colour scheme makes encrypted chat look native while X's own code keeps the keys (D23).
 * Other X pages don't use these tokens, so this is harmless there.
 */
private fun xchatThemeCss(c: androidx.compose.material3.ColorScheme): String {
    fun hex(color: androidx.compose.ui.graphics.Color) = "#%06x".format(color.toArgb() and 0xFFFFFF)
    val tokens = mapOf(
        "--x-bg-primary" to c.surface, "--x-bg-secondary" to c.surfaceContainer, "--x-bg-modal" to c.surfaceContainer,
        "--x-bg-sheets" to c.surfaceContainerLow, "--x-bg-tertiary" to c.surfaceContainerHigh,
        "--x-bg-inputs" to c.surfaceContainerHighest, "--x-bg-quaternary" to c.surfaceContainerLow,
        "--x-fg-primary" to c.onSurface, "--x-fg-secondary" to c.onSurfaceVariant, "--x-fg-tertiary" to c.outline,
        "--x-fg-brand" to c.primary, "--x-fg-on-brand" to c.onPrimary, "--x-fg-inverted" to c.onPrimary,
        "--x-btn-brand" to c.primary, "--x-btn-primary" to c.primary, "--x-btn-inverted" to c.onPrimary,
        "--x-btn-secondary" to c.secondaryContainer, "--x-btn-tertiary" to c.surfaceContainerHighest,
        "--x-btn-tertiary-opaque" to c.surfaceContainerHighest,
        "--x-border-divider" to c.outlineVariant, "--x-border-normal" to c.outlineVariant,
        "--x-border-elevated" to c.outlineVariant, "--x-border-hover" to c.outline,
        "--x-bg-destructive" to c.errorContainer, "--x-fg-destructive" to c.error,
    )
    // XChat renders inside shadow roots that redefine the tokens on a [data-theme] element, so the
    // script puts this sheet inside every shadow root; the page itself takes the surface colour.
    // Sent bubbles: X hard-codes white text on --chat-accent-color, so pick a tone white reads on.
    val dark = c.surface.luminance() < 0.5f
    val accent = if (dark) c.primaryContainer else c.primary
    val decls = tokens.entries.joinToString("") { (k, v) -> "$k:${hex(v)}!important;" } +
        "--chat-accent-color:${hex(accent)}!important;--radius-chat-bubble:22px!important;"
    return ":host,[data-theme]{$decls}" + SHADOW_MARK +
        "html.mx-chat,html.mx-chat body,html.mx-chat [data-testid=primaryColumn]{background:${hex(c.surface)}!important}" +
        "html.mx-chat [data-testid=primaryColumn]{border-color:transparent!important}" +
        // Wide panes (unfolded Fold): X centres a fixed-width column with a sidebar; let chat take
        // the whole pane instead.
        "html.mx-chat [data-testid=sidebarColumn]{display:none!important}" +
        "html.mx-chat main[role=main]{align-items:stretch!important}" +
        "html.mx-chat main[role=main]>div,html.mx-chat main[role=main]>div>div," +
        "html.mx-chat [data-testid=primaryColumn]{width:100%!important;max-width:none!important;flex-basis:auto!important}"
}

/**
 * Shadow-root rules beyond the colours (D34): the inbox scrolls under the floating toolbar, padded
 * by `--mx-bottom` (set from the shell's inset; custom properties inherit into shadow trees), and
 * XChat's dialogs (new chat...) rise and fade in with an emphasized curve instead of popping up.
 */
private const val XCHAT_LAYOUT_CSS =
    "[data-testid=dm-conversation-scroller]{padding-bottom:var(--mx-bottom,0px)!important;scroll-padding-bottom:var(--mx-bottom,0px)}" +
        "@keyframes mx-rise{from{opacity:0;transform:translateY(28px) scale(.97)}to{opacity:1;transform:none}}" +
        "[role=dialog]{animation:mx-rise .34s cubic-bezier(.05,.7,.1,1) both}"

/** Separates the shadow-root sheet from the page sheet in [xchatThemeCss]'s result. */
private const val SHADOW_MARK = "/*mx-shadow*/"

/**
 * Injects [css]. On pushed pages it also hides X's in-column sticky headers (the wide layout puts
 * a back button + title above each column): any sticky ancestor of an h2, re-checked as X renders.
 */
private fun styleScript(css: String, root: Boolean, shadowCss: String) = """
    (function(){
      var add=function(){ if(document.getElementById('mx-chrome')) return;
        var s=document.createElement('style'); s.id='mx-chrome'; s.textContent=${org.json.JSONObject.quote(css)};
        (document.head||document.documentElement).appendChild(s); };
      add(); document.addEventListener('DOMContentLoaded', add);
      // XChat: theme every shadow root (open or closed) as it's created, and keep the sheet there.
      var shadowCss=${org.json.JSONObject.quote(shadowCss)};
      var roots=window.__mxRoots||(window.__mxRoots=[]);
      var patch=function(r){ try{ if(!r||r.getElementById('mx-x')) return; if(roots.indexOf(r)<0) roots.push(r);
        var st=document.createElement('style'); st.id='mx-x'; st.textContent=shadowCss; r.appendChild(st); }catch(e){} };
      if (!Element.prototype.__mxShadow){
        var orig=Element.prototype.attachShadow; Element.prototype.__mxShadow=true;
        Element.prototype.attachShadow=function(o){ var r=orig.call(this,o);
          setTimeout(function(){ patch(r); new MutationObserver(function(){ patch(r); }).observe(r,{childList:true}); },0);
          return r; };
      }
      var sweep=function(){ document.querySelectorAll('*').forEach(function(e){ if(e.shadowRoot) patch(e.shadowRoot); }); };
      var mark=function(){ var on=location.pathname.indexOf('/i/chat')===0||location.pathname.indexOf('/messages')===0;
        document.documentElement.classList.toggle('mx-chat',on); };
      mark(); setInterval(mark,400); document.addEventListener('DOMContentLoaded', sweep);
      // Tell the app when one of XChat's sheets is open, so its toolbar can step aside (D34).
      if (window.MXChrome && !window.__mxDlg){ window.__mxDlg=true; var was=false;
        // Only sheets count: a dialog that fills the page (the passcode screen) keeps the bar, or
        // Chat would be left with no way to another tab.
        var sheet=function(d){ var b=d.getBoundingClientRect(); return b.height>0 && b.height<innerHeight*0.85; };
        setInterval(function(){ var open=roots.some(function(r){ return Array.prototype.some.call(r.querySelectorAll('[role=dialog]'),sheet); });
          if (open!==was){ was=open; try{ MXChrome.dialog(open); }catch(e){} } },250); }
      if (${!root}) {
        var hide=function(){ document.querySelectorAll('h2').forEach(function(h){
          var e=h; for (var i=0;i<9&&e&&e!==document.body;i++){
            if (getComputedStyle(e).position==='sticky'){ e.style.setProperty('display','none','important'); break; }
            e=e.parentElement; } }); };
        var t=0; var obs=new MutationObserver(function(){ clearTimeout(t); t=setTimeout(hide,60); });
        var start=function(){ hide(); obs.observe(document.body,{childList:true,subtree:true}); };
        if (document.body) start(); else document.addEventListener('DOMContentLoaded', start);
      }
    })();
""".trimIndent()

/**
 * The one thing a Chat page may tell the app: whether one of its sheets is open. Exposed to x.com
 * as `MXChrome` on the Chat WebView only; it takes a boolean and nothing else.
 */
object WebChromeBridge {
    val dialogOpen = mutableStateOf(false)
    private val main = Handler(Looper.getMainLooper())
    @JavascriptInterface
    fun dialog(open: Boolean) { main.post { dialogOpen.value = open } }
}

/** The colour roles [XPalette] maps X's palette onto. */
private fun androidx.compose.material3.ColorScheme.paletteRoles() = XPalette.Roles(
    surface = surface.toArgb(), surfaceContainerLow = surfaceContainerLow.toArgb(), surfaceContainer = surfaceContainer.toArgb(),
    surfaceContainerHigh = surfaceContainerHigh.toArgb(), onSurface = onSurface.toArgb(), onSurfaceVariant = onSurfaceVariant.toArgb(),
    outlineVariant = outlineVariant.toArgb(), primary = primary.toArgb(), primaryContainer = primaryContainer.toArgb(),
)

/** Hides what the blocklists name, one rule each (a selector the browser doesn't know spoils only itself). */
private fun hideScript(selectors: List<String>): String {
    val css = selectors.joinToString("\n") { "$it{display:none!important}" }
    return "(function(){if(document.getElementById('mx-hide'))return;var s=document.createElement('style');s.id='mx-hide';" +
        "s.textContent=${org.json.JSONObject.quote(css)};(document.head||document.documentElement).appendChild(s);})()"
}

/** Reads the page's background so the status-bar area and our bar can match it. */
private const val BG_SCRIPT = "getComputedStyle(document.body).backgroundColor"

private fun parseCssColor(raw: String?): Color? {
    val m = Regex("""rgba?\((\d+),\s*(\d+),\s*(\d+)""").find(raw ?: return null) ?: return null
    val (r, g, b) = m.destructured
    return Color(r.toInt(), g.toInt(), b.toInt())
}

/**
 * WebView fallback for surfaces that aren't native yet (Grok, Chat, Lists, X settings...). Uses the
 * login session's cookies and the app's dark mode (X's `night_mode` cookie). Posts and profiles
 * open natively; other sites go to the browser.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebScreen(key: WebKey, first: Boolean = false) {
    val nav = LocalNavigator.current
    val uri = LocalUriHandler.current
    val container = LocalAppContainer.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var progress by remember { mutableFloatStateOf(0f) }
    var canGoBack by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(key.title) }
    var pageBg by remember { mutableStateOf<Color?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    val scheme = MaterialTheme.colorScheme
    val chatKey = key.url.contains("/i/chat") || key.url.contains("/messages")
    val css = remember(key.root, scheme, chatKey) {
        val (shadow, page) = xchatThemeCss(scheme).split(SHADOW_MARK)
        // Every other page (Grok, Premium, X settings…) takes the app's colours too (D73): X's
        // design tokens on the page itself, and its fixed palette rewritten by [XPalette].
        val tokens = if (chatKey) "" else shadow.replace(":host,[data-theme]", ":root,:root[data-theme],[data-theme]")
        (chromeCss(key.root) + page + tokens) to (shadow + XCHAT_LAYOUT_CSS)
    }
    val palette = remember(scheme, dark, chatKey) {
        if (chatKey) "" else XPalette.script(XPalette.json(XPalette.entries(scheme.paletteRoles(), dark)))
    }
    val pageScript = remember(css, palette, key.root) { styleScript(css.first, key.root, css.second) + "\n" + palette }

    // Your blocklists (D77): loading starts with the page; what they hide on X's pages is added once known.
    val pageHost = remember { arrayOf(key.url.toUri().host ?: "x.com") }
    var hideJs by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(webView) {
        val view = webView ?: return@LaunchedEffect
        hideJs = container.filters.hideSelectors().takeIf { it.isNotEmpty() }?.let(::hideScript)
        hideJs?.let { view.evaluateJavascript(it, null) }
    }

    // Back walks the page's own history, but only what the person did there: entries x.com adds
    // while a page loads (a redirect, a modal pushed over Home) count as the page itself, so back
    // leaves instead of reopening the same thing.
    val touched = remember { booleanArrayOf(false) }
    fun backable(v: WebView): Boolean = v.copyBackForwardList().currentIndex > (WebViewCache.settledIndex[v] ?: 0)
    BackHandler(canGoBack) { webView?.goBack() }
    val cacheKey = remember(key.url, pageScript, dark) { "${key.url}|${pageScript.hashCode()}|$dark" }

    val surface = MaterialTheme.colorScheme.surface
    val isChat = key.url.contains("/i/chat") || key.url.contains("/messages")
    val bg by animateColorAsState(if (isChat) surface else pageBg ?: surface, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "pageBg")
    val onBg = if (bg.luminance() < 0.5f) Color.White else Color.Black
    // Chat on a tab root: the WebView runs full height and XChat pads its own list (D34). Inside a
    // conversation the shell hides its toolbar so X's message box sits at the bottom.
    val chromeHost = LocalChromeHost.current
    val fullHeightChat = key.root && isChat
    // A conversation's id starts with a digit (g + digits for groups); XChat's other pages under
    // /i/chat (passcode, settings, new message...) keep the bar.
    fun isConversation(url: String?) = url != null && Regex("""^https://(x|twitter)\.com/(i/chat|messages)/g?\d[\w-]*(?:[/?#]|$)""").containsMatchIn(url)
    val inset = LocalBottomInset.current
    val imeBottom = with(LocalDensity.current) { WindowInsets.ime.getBottom(this).toDp() }
    val insetJs = "document.documentElement.style.setProperty('--mx-bottom','${inset.value.toInt()}px')"
    LaunchedEffect(webView, inset) { if (fullHeightChat) webView?.evaluateJavascript(insetJs, null) }
    val dialogOpen by WebChromeBridge.dialogOpen
    // Cached Chat pages keep running off screen: only a page that's on screen may hide the bar.
    val alive = remember { booleanArrayOf(true) }
    LaunchedEffect(dialogOpen) { if (fullHeightChat && alive[0]) chromeHost.dialog = dialogOpen }
    DisposableEffect(Unit) { onDispose { alive[0] = false; if (fullHeightChat) { chromeHost.immersive = false; chromeHost.dialog = false } } }

    Column(Modifier.fillMaxSize().background(bg).then(if (key.root) Modifier.statusBarsPadding() else Modifier)) {
        if (!key.root) {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    if (!first || canGoBack) IconButton(onClick = { if (canGoBack) webView?.goBack() else nav.back() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = bg, titleContentColor = onBg, navigationIconContentColor = onBg,
                ),
                contentPadding = Space.bar,
            )
        }
        // Root pages stop above the floating toolbar so X's composer and buttons stay reachable. The
        // strip behind the toolbar takes the chat surface (XChat is themed to it) rather than the
        // page's own background, which read as a black band under the bar.
        val chat = key.url.contains("/i/chat") || key.url.contains("/messages")
        Box(
            Modifier.fillMaxSize()
                .then(if (key.root && chat) Modifier.background(surface) else Modifier)
                // The page shrinks above the keyboard rather than being panned under it (X's
                // sheets otherwise slide their header off the top).
                .padding(bottom = maxOf(imeBottom, if (fullHeightChat) (if (chromeHost.immersive) inset else 0.dp) else if (key.root || first) inset else 0.dp)),
        ) {
            var renderKey by remember { mutableIntStateOf(0) }
            // Never a page signed in as another account than the app.
            val signedIn by androidx.compose.runtime.produceState(false) {
                container.api.session()?.let { com.grabsterstudios.materialx.ui.login.matchWebCookies(it) }
                value = true
            }
            if (signedIn) key(renderKey) {
                AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    // X's theme follows the app: 0 = light, 2 = lights out.
                    CookieManager.getInstance().setCookie("https://x.com", "night_mode=${if (dark) 2 else 0}; Domain=.x.com; Path=/; Secure")
                    // Tab roots (Chat, Grok) come back from the cache already loaded; the clients are
                    // re-bound below so callbacks reach this composition.
                    val docStart = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
                    val cached = if (key.root) WebViewCache.take(cacheKey) else null
                    val view = cached ?: WebView(MutableContextWrapper(ctx)).apply {
                        // Must be MATCH_PARENT or X's pages measure a 0px viewport (D11).
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.userAgentString = WebConfigDiscovery.USER_AGENT
                        if (fullHeightChat) addJavascriptInterface(WebChromeBridge, "MXChrome")
                        @android.annotation.SuppressLint("RequiresFeature") // docStart is that check
                        if (docStart) WebViewCompat.addDocumentStartJavaScript(this, pageScript, setOf("https://x.com", "https://twitter.com"))
                    }
                    (view.context as? MutableContextWrapper)?.baseContext = ctx
                    (view.parent as? ViewGroup)?.removeView(view)
                    view.apply {
                        // The first touch ends the page's own loading: history from then on is the person's.
                        // It only watches (returns false), so the page still gets the click.
                        @android.annotation.SuppressLint("ClickableViewAccessibility")
                        setOnTouchListener { _, _ -> touched[0] = true; false }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, p: Int) { progress = p / 100f }
                            // Page errors are kept (in memory) for problem reports.
                            override fun onConsoleMessage(m: ConsoleMessage?): Boolean {
                                if (m?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                    container.diagnostics.console("${m.sourceId()?.substringAfterLast('/')?.take(60)}:${m.lineNumber()} ${m.message()}")
                                }
                                return false
                            }
                            override fun onReceivedTitle(view: WebView?, t: String?) {
                                // The page keeps the name it was opened with until the person moves on
                                // (a note opens over x.com's Home and would otherwise be titled "Home").
                                if (!touched[0] && !key.root) return
                                t?.substringBeforeLast(" / X")?.trim()?.takeIf { it.isNotBlank() && it != "X" && !it.startsWith("http") && !it.contains("x.com") }?.let { title = it }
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
                            // Tracker blocking (on by default): X's telemetry and ad beacons get an
                            // empty 204 instead of reaching the network.
                            override fun shouldInterceptRequest(view: WebView, req: WebResourceRequest): WebResourceResponse? {
                                val url = req.url.toString()
                                val blocked = (container.privacy.value.blockTrackers && TrackerBlocklist.isTracker(url)) ||
                                    // Your blocklists (D77): anything the page asks for, never the page itself.
                                    (!req.isForMainFrame && req.url.scheme == "https" && container.filters.blocksWeb(url, pageHost[0], req.requestHeaders["Accept"]))
                                if (!blocked) return null
                                container.filters.stats.webBlocked()
                                return WebResourceResponse("text/plain", "utf-8", 204, "No Content", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                            }
                            override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                                val url = req.url.toString()
                                nativeRouteFor(url)?.let { nav.open(it); return true }
                                val host = req.url.host.orEmpty()
                                if (!host.endsWith("x.com") && !host.endsWith("twitter.com") && !host.endsWith("twimg.com")) {
                                    uri.openUri(container.cleanLink(url)); return true
                                }
                                return false
                            }
                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                url?.toUri()?.host?.let { pageHost[0] = it }
                                if (!docStart) view.evaluateJavascript(pageScript, null)
                            }
                            override fun onPageCommitVisible(view: WebView, url: String?) {
                                if (!docStart) view.evaluateJavascript(pageScript, null)
                                view.evaluateJavascript(BG_SCRIPT) { pageBg = parseCssColor(it) ?: pageBg }
                                hideJs?.let { view.evaluateJavascript(it, null) }
                            }
                            override fun onPageFinished(view: WebView, url: String?) {
                                view.evaluateJavascript(BG_SCRIPT) { pageBg = parseCssColor(it) ?: pageBg }
                                if (fullHeightChat) view.evaluateJavascript(insetJs, null)
                                hideJs?.let { view.evaluateJavascript(it, null) }
                            }
                            // X is a single-page app: in-page link taps change history without a
                            // navigation, so posts and profiles are caught here and opened natively.
                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                                val route = url?.let(::nativeRouteFor)
                                if (route != null && url != key.url && view.canGoBack()) {
                                    view.goBack()
                                    nav.open(route)
                                }
                                if (!touched[0]) WebViewCache.settledIndex[view] = view.copyBackForwardList().currentIndex
                                canGoBack = backable(view)
                                if (fullHeightChat && alive[0]) chromeHost.immersive = isConversation(url)
                            }
                        }
                        if (cached == null) loadUrl(key.url) else {
                            progress = 1f
                            touched[0] = true
                            canGoBack = backable(this)
                            evaluateJavascript(BG_SCRIPT) { pageBg = parseCssColor(it) ?: pageBg }
                            if (fullHeightChat) chromeHost.immersive = isConversation(url)
                        }
                        webView = this
                    }
                },
                onRelease = { if (key.root && !WebViewCache.isDead(it)) WebViewCache.put(cacheKey, it) else it.destroy() },
            )
            }
            if (progress < 1f) LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
    }
}
