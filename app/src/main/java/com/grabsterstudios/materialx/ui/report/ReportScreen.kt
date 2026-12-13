package com.grabsterstudios.materialx.ui.report

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.graphics.createBitmap
import com.grabsterstudios.materialx.ui.web.WebViewCache
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import com.grabsterstudios.materialx.ui.post.CardPosition
import com.grabsterstudios.materialx.ui.post.cardShape
import com.grabsterstudios.materialx.ui.settings.GroupLabel
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.grabsterstudios.materialx.BuildConfig
import com.grabsterstudios.materialx.LocalAppContainer
import com.grabsterstudios.materialx.network.WebConfigDiscovery
import com.grabsterstudios.materialx.ui.nav.LocalNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import kotlinx.serialization.json.JsonPrimitive

/**
 * "Report a problem" (D38): what's wrong in the person's words, plus what they choose to attach:
 * the app screen they were on, the same page on x.com, recent activity, the last crash. Privacy-
 * sensitive parts start unticked; every part can be previewed exactly as it will be shared.
 * The report is a zip, saved to Downloads, attached to a GitHub issue or shared anywhere.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val report = LocalReport.current
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val viewer by container.viewer.collectAsStateWithLifecycle()
    val snap = remember { report.pending ?: AppSnapshot("", emptyList(), null, null, null, null, 0, 0) }
    val crash = remember { container.diagnostics.lastCrash() }

    var kind by rememberSaveable { mutableStateOf(if (crash != null) Kind.Crash else if (snap.subject != null) Kind.LooksWrong else Kind.Broken) }
    var what by rememberSaveable { mutableStateOf("") }
    var include by remember {
        mutableStateOf(Part.entries.filter { it.default && (it != Part.Crash || crash != null) && (it != Part.SitePage || snap.siteUrl != null) }.toSet())
    }
    var siteUrl by rememberSaveable { mutableStateOf(snap.siteUrl.orEmpty()) }
    var captureUrl by remember { mutableStateOf(snap.siteUrl) }
    var site by remember { mutableStateOf<SiteCapture?>(null) }
    var preview by remember { mutableStateOf<Pair<String, Any>?>(null) }
    var built by remember { mutableStateOf<File?>(null) }
    var building by remember { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    fun files() = ReportBuilder.parts(container, snap, site, include, kind, what, viewer?.handle, viewer?.id)

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Report a problem") },
                subtitle = { Text("Reports are anonymous. You can choose what to include") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            // The x.com page loads invisibly behind the form while it's captured.
            captureUrl?.let { url ->
                SiteCaptureView(url, Modifier.fillMaxSize().graphicsLayer { alpha = 0f }) { site = it; captureUrl = null }
            }
            // Laid out like the settings pages: group labels over tonal cards, the parts to include
            // as a connected group of rows.
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                GroupLabel("What happened?")
                Section {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Kind.entries.forEach { k -> FilterChip(kind == k, { kind = k; built = null }, { Text(k.label) }) }
                    }
                    OutlinedTextField(
                        what, { what = it; built = null },
                        label = { Text("Describe what happened briefly..") },
                        placeholder = {
                            Text(if (kind == Kind.Missing) "What does x.com show that the app doesn't?" else "What you did, what you expected, what you saw")
                        },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                GroupLabel("x.com page")
                Section {
                    Text(
                        "The same screen on x.com, to compare. For something missing, paste the x.com address where you see it.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(siteUrl, { siteUrl = it }, singleLine = true, label = { Text("x.com address") }, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = {
                                val u = siteUrl.trim()
                                if (u.startsWith("https://x.com/") || u.startsWith("https://twitter.com/")) {
                                    site = null; built = null; captureUrl = u.replace("https://twitter.com/", "https://x.com/")
                                    include = include + Part.SitePage
                                } else nav.showMessage("Use an x.com address")
                            },
                            enabled = captureUrl == null, shapes = ButtonDefaults.shapes(),
                            // Level with the text field's outline (which sits below its floating label).
                            modifier = Modifier.padding(top = 8.dp).heightIn(min = 56.dp),
                        ) { Text(if (site == null) "Load" else "Reload") }
                    }
                    when {
                        captureUrl != null -> Column {
                            Text("Loading the page on x.com…", style = MaterialTheme.typography.bodyMedium)
                            LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                        }
                        site?.error != null -> Text("Couldn't load it: ${site?.error}", color = MaterialTheme.colorScheme.error)
                        site != null -> Text("Page captured.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                GroupLabel("Include in the report")
                val parts = Part.entries.filter { p ->
                    when (p) {
                        Part.Crash -> crash != null
                        Part.SitePage, Part.SiteShot -> site != null || captureUrl != null
                        Part.AppShot -> snap.screenshot != null
                        else -> true
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    parts.forEachIndexed { i, p ->
                        val position = when {
                            parts.size == 1 -> CardPosition.Single
                            i == 0 -> CardPosition.First
                            i == parts.lastIndex -> CardPosition.Last
                            else -> CardPosition.Middle
                        }
                        IncludeRow(p, p in include, position, onChange = { on -> include = if (on) include + p else include - p; built = null }) {
                            val all = ReportBuilder.parts(container, snap, site, include + p, kind, what, viewer?.handle, viewer?.id)
                            val name = when (p) {
                                Part.Device -> "device.json"; Part.AppScreen -> "app-screen.json"; Part.SitePage -> "site-page.json"
                                Part.Api -> "api.json"; Part.Crash -> "crash.txt"; Part.AppShot -> "app.png"; Part.SiteShot -> "x.png"
                                Part.RealText -> "app-screen.json"; Part.RawData -> "x-data.json"
                            }
                            all[name]?.let { preview = name to it } ?: nav.showMessage("Nothing to show yet")
                        }
                    }
                }
                Text(
                    "Never included: your cookies or session, and your own handle and account id.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp),
                )
                Button(
                    onClick = {
                        building = true
                        scope.launch {
                            val f = withContext(Dispatchers.IO) { ReportBuilder.zip(context, files()) }
                            val saved = withContext(Dispatchers.IO) { ReportBuilder.saveToDownloads(context, f) }
                            built = f; building = false
                            nav.showMessage(if (saved) "Saved to Downloads/MaterialX" else "Report ready")
                        }
                    },
                    enabled = !building && captureUrl == null && what.isNotBlank(),
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp).heightIn(min = 56.dp),
                ) { Text(if (what.isBlank()) "Describe the problem first" else "Create report") }
                built?.let { file ->
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                val title = "${kind.label}: ${snap.stack.lastOrNull()?.let { it::class.simpleName?.removeSuffix("Key") } ?: "app"}"
                                fun e(s: String) = Uri.encode(s)
                                uri.openUri(
                                    "https://github.com/Grabstertv/MaterialX/issues/new?template=problem-report.yml" +
                                        "&title=${e(title)}&kind=${e(kind.label)}&version=${e(BuildConfig.VERSION_NAME)}" +
                                        "&what=${e(Redactor(false, viewer?.handle, viewer?.id).scrub(what).take(1500))}",
                                )
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                        ) { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null); Spacer(Modifier.width(8.dp)); Text("GitHub issue") }
                        FilledTonalButton(
                            onClick = {
                                val share = FileProvider.getUriForFile(context, context.packageName + ".files", file)
                                context.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, share)
                                            .putExtra(Intent.EXTRA_SUBJECT, "MaterialX problem report").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                        "Share report",
                                    ),
                                )
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                        ) { Icon(Icons.Outlined.Share, null); Spacer(Modifier.width(8.dp)); Text("Share…") }
                    }
                    Text(
                        "On GitHub, drag ${file.name} (in Downloads/MaterialX) into the issue.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp),
                    )
                }
                Spacer(Modifier.height(32.dp).navigationBarsPadding())
            }
        }
    }

    preview?.let { (name, value) ->
        ModalBottomSheet(onDismissRequest = { preview = null }) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                Text(name, style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.padding(bottom = 8.dp))
                if (value is Bitmap) {
                    Image(value.asImageBitmap(), name, Modifier.fillMaxWidth().heightIn(max = 520.dp))
                } else {
                    Box(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                        Text(ReportBuilder.preview(value), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                    }
                }
            }
        }
    }
}

/** One tonal card of the form, 16dp inside with 12dp between its parts. */
@Composable
private fun Section(content: @Composable ColumnScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/** A part of the report as a settings-style row: tick it on or off anywhere, or preview it. */
@Composable
private fun IncludeRow(part: Part, checked: Boolean, position: CardPosition, onChange: (Boolean) -> Unit, onPreview: () -> Unit) {
    Surface(
        checked = checked, onCheckedChange = onChange,
        color = MaterialTheme.colorScheme.surfaceContainer, shape = cardShape(position, 28.dp), modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The box's own 48dp touch area brings it to 16dp from the edge, like the text below.
            Checkbox(checked, null, Modifier.minimumInteractiveComponentSize())
            Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                Text(part.title, style = MaterialTheme.typography.titleMedium)
                Text(part.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(
                onClick = onPreview, shapes = ButtonDefaults.shapes(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.heightIn(min = 40.dp),
            ) { Text("Preview") }
        }
    }
}

/** Records x.com's data requests (operation and the *shape* of the answer, no values). */
private const val RECORDER = """
(function(){
  if (window.__mxOps) return; window.__mxOps = [];
  var KEEP = ['__typename','entryType','itemType','type','displayType','cursorType','tweetDisplayType','moduleDisplayType'];
  function shape(v, d) {
    if (d > 30) return '…';
    if (Array.isArray(v)) { var a = v.slice(0, 3).map(function(x){ return shape(x, d + 1); }); if (v.length > 3) a.push('… ' + (v.length - 3) + ' more'); return a; }
    if (v && typeof v === 'object') { var o = {}; for (var k in v) { o[k] = (KEEP.indexOf(k) >= 0 && typeof v[k] === 'string') ? v[k] : shape(v[k], d + 1); } return o; }
    if (typeof v === 'string') return '<str>';
    if (typeof v === 'number') return '<num>';
    return v;
  }
  function rec(url, body) {
    try {
      var m = String(url).match(/\/i\/api\/(?:graphql\/[^\/]+\/([^?]+)|([^?]+))/); if (!m) return;
      var data = null; try { data = shape(JSON.parse(body), 0); } catch (e) {}
      window.__mxOps.push({ op: m[1] || m[2], shape: data });
      if (window.__mxOps.length > 60) window.__mxOps.shift();
    } catch (e) {}
  }
  var f = window.fetch;
  window.fetch = function(input) {
    var url = (input && input.url) || input;
    return f.apply(this, arguments).then(function(r) { try { r.clone().text().then(function(t){ rec(url, t); }); } catch (e) {} return r; });
  };
  var open = XMLHttpRequest.prototype.open, send = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.open = function(m, u) { this.__mxu = u; return open.apply(this, arguments); };
  XMLHttpRequest.prototype.send = function() { var x = this; x.addEventListener('load', function(){ try { rec(x.__mxu, x.responseText); } catch (e) {} }); return send.apply(this, arguments); };
})();
"""

/** The page's element outline: tags, roles, test ids, labels and leaf text (redacted later). */
private const val OUTLINE = """
(function(){
  var n = 0, SKIP = ['SCRIPT','STYLE','NOSCRIPT','LINK','META','SVG','PATH'];
  function walk(el, d) {
    if (n++ > 3000 || d > 40) return null;
    var o = { t: el.tagName.toLowerCase() };
    var r = el.getAttribute && el.getAttribute('role'); if (r) o.role = r;
    var id = el.getAttribute && el.getAttribute('data-testid'); if (id) o.testid = id;
    var l = el.getAttribute && el.getAttribute('aria-label'); if (l) o.label = l;
    if (el.childElementCount === 0) { var tx = (el.textContent || '').trim(); if (tx) o.text = tx.slice(0, 300); }
    var kids = Array.prototype.slice.call(el.children);
    if (el.shadowRoot) kids = kids.concat(Array.prototype.slice.call(el.shadowRoot.children));
    var c = [];
    for (var i = 0; i < kids.length; i++) { if (SKIP.indexOf(kids[i].tagName.toUpperCase()) >= 0) continue; var w = walk(kids[i], d + 1); if (w) c.push(w); }
    if (c.length) o.c = c;
    return o;
  }
  return JSON.stringify({ path: location.pathname, nodes: 0, tree: walk(document.body, 0), requests: window.__mxOps || [] });
})()
"""

/**
 * Loads [url] in a hidden web view with the signed-in session, waits for it to settle, then
 * reports its outline, the data requests it made, and a picture of it.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SiteCaptureView(url: String, modifier: Modifier, onDone: (SiteCapture) -> Unit) {
    var view by remember { mutableStateOf<WebView?>(null) }
    var finished by remember { mutableStateOf(false) }
    LaunchedEffect(url) {
        // Give up after 30 s; settle 6 s after the page reports it's loaded.
        val start = System.currentTimeMillis()
        while (!finished && System.currentTimeMillis() - start < 30_000) delay(250)
        val w = view
        if (w == null) { onDone(SiteCapture(url, null, null, null, "no web view")); return@LaunchedEffect }
        if (finished) delay(6_000)
        w.evaluateJavascript(OUTLINE) { raw ->
            val parsed = runCatching {
                val s = Json.parseToJsonElement(raw).let { (it as JsonPrimitive).content }
                Json.parseToJsonElement(s) as kotlinx.serialization.json.JsonObject
            }.getOrNull()
            val shot = runCatching {
                createBitmap(w.width.coerceAtLeast(1), w.height.coerceAtLeast(1)).also { w.draw(Canvas(it)) }
            }.getOrNull()
            onDone(
                SiteCapture(
                    url, parsed?.get("tree"), parsed?.get("requests"), shot,
                    error = if (parsed == null) (if (finished) "couldn't read the page" else "timed out") else null,
                ),
            )
        }
    }
    var renderKey by remember { mutableIntStateOf(0) }
    key(renderKey) {
        AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.userAgentString = WebConfigDiscovery.USER_AGENT
                if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                    WebViewCompat.addDocumentStartJavaScript(this, RECORDER, setOf("https://x.com"))
                }
                webViewClient = object : WebViewClient() {
                    // The page's renderer crashed or was killed for memory: a fresh WebView takes its place
                    // (and loads the page again) instead of the whole app going down with it.
                    override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                        WebViewCache.markDead(view)
                        renderKey++
                        return true
                    }
                    override fun onPageFinished(v: WebView?, u: String?) { finished = true }
                }
                loadUrl(url)
                view = this
            }
        },
        onRelease = { it.destroy() },
        modifier = modifier,
    )
    }
}
