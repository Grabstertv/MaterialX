package com.grabsterstudios.materialx.ui.report

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import com.grabsterstudios.materialx.AppContainer
import com.grabsterstudios.materialx.BuildConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale

/** What a report can contain; [default] is what's ticked before the person changes anything. */
enum class Part(val title: String, val detail: String, val default: Boolean) {
    Device("App and device", "App version, Android version, phone model, screen size and app settings", true),
    AppScreen("App screen layout", "The screen's structure: what's where, buttons and their roles. Text becomes placeholders", true),
    SitePage("Same page on x.com", "How x.com builds this page, and which data it loads (shapes only, no content)", true),
    Api("Recent activity", "Which requests the app made to X, how long they took and any errors, plus the shape of their data", true),
    Crash("Last crash", "Where the app crashed last time", true),
    AppShot("Screenshot of the app", "A picture of the screen as you saw it", false),
    SiteShot("Screenshot of x.com", "A picture of the same page on x.com", false),
    RealText("Real text and names", "Keep posts' text, names and handles instead of placeholders (your own handle is still removed)", false),
    RawData("Full X data", "The complete data X sent for this screen, not just its shape", false),
}

/** What the person tells us. */
enum class Kind(val label: String) { Broken("Something's broken"), LooksWrong("Looks wrong"), Missing("Missing screen or feature"), Crash("Crash") }

/** The x.com side, captured in a hidden web view: the page outline, its data requests, a picture. */
data class SiteCapture(val url: String, val outline: JsonElement?, val requests: JsonElement?, val screenshot: Bitmap?, val error: String? = null)

/**
 * Builds a problem report (D38) into a zip: a manifest, then only the parts the person chose,
 * each anonymised by [Redactor]. Cookies, tokens and the account's own handle and id never go in.
 */
object ReportBuilder {
    private val pretty = Json { prettyPrint = true }

    fun parts(
        container: AppContainer, snap: AppSnapshot, site: SiteCapture?, include: Set<Part>, kind: Kind, what: String,
        ownHandle: String?, ownId: String?,
    ): LinkedHashMap<String, Any> {
        val keep = Part.RealText in include
        val r = Redactor(keep, ownHandle, ownId)
        val files = LinkedHashMap<String, Any>()
        val stackText = snap.stack.map { Redactor.key(it, keep, r) }
        files["report.json"] = buildJsonObject {
            put("kind", kind.name)
            put("what", r.scrub(what))
            put("screen", stackText.lastOrNull() ?: "?")
            put("tab", snap.tab)
            put("created", Instant.now().toString())
            putJsonArray("included") { include.sortedBy { it.ordinal }.forEach { add(JsonPrimitive(it.name)) } }
        }
        if (Part.Device in include) files["device.json"] = buildJsonObject {
            put("app", BuildConfig.VERSION_NAME); put("build", BuildConfig.VERSION_CODE); put("debug", BuildConfig.DEBUG)
            put("android", Build.VERSION.RELEASE); put("sdk", Build.VERSION.SDK_INT)
            put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            put("window", "${snap.widthDp}x${snap.heightDp} dp")
            put("layout", if (snap.widthDp >= 600) "wide (rail)" else "compact (bottom bar)")
            put("zeroSlop", container.zeroSlopSettings.value.enabled)
        }
        if (Part.AppScreen in include) files["app-screen.json"] = buildJsonObject {
            putJsonArray("stack") { stackText.forEach { add(JsonPrimitive(it)) } }
            snap.subject?.let { put("subjectPost", if (keep) r.scrub(it.id) else "<id>") }
            put("tree", snap.tree?.let { tree(it, r) } ?: JsonPrimitive("unavailable"))
        }
        if (Part.SitePage in include && site != null) files["site-page.json"] = buildJsonObject {
            put("url", if (keep) r.scrub(site.url) else Redactor.placeholder(site.url))
            site.error?.let { put("error", it) }
            // Every request is listed (only each answer's shape is trimmed).
            put("requests", (site.requests as? kotlinx.serialization.json.JsonArray)?.let { list -> kotlinx.serialization.json.JsonArray(list.map { r.json(it) }) } ?: JsonPrimitive("none"))
            put("outline", site.outline?.let { outline(it, r) } ?: JsonPrimitive("none"))
        }
        if (Part.Api in include) {
            val d = container.diagnostics
            files["api.json"] = buildJsonObject {
                put("calls", buildJsonArray {
                    d.recentCalls().forEach { c ->
                        add(buildJsonObject {
                            put("at", c.at); put("method", c.method); put("op", c.op); put("code", c.code); put("ms", c.ms)
                            c.error?.let { put("error", r.scrub(it)) }
                        })
                    }
                })
                put("shapes", buildJsonObject {
                    d.recentBodies().forEach { (op, bodies) ->
                        bodies.lastOrNull()?.let { b -> runCatching { Json.parseToJsonElement(b) }.getOrNull()?.let { put(op, Redactor(false, ownHandle, ownId).json(it)) } }
                    }
                })
            }
        }
        if (Part.RawData in include) files["x-data.json"] = buildJsonObject {
            container.diagnostics.recentBodies().forEach { (op, bodies) ->
                put(op, buildJsonArray { bodies.forEach { b -> runCatching { Json.parseToJsonElement(b) }.getOrNull()?.let { add(Redactor(true, ownHandle, ownId).json(it)) } } })
            }
        }
        if (Part.Crash in include) container.diagnostics.lastCrash()?.let { files["crash.txt"] = r.scrub(it) }
        if (Part.AppShot in include) snap.screenshot?.let { files["app.png"] = it }
        if (Part.SiteShot in include) site?.screenshot?.let { files["x.png"] = it }
        files["README.txt"] = buildString {
            appendLine("MaterialX problem report")
            appendLine()
            appendLine("Made by the app's \"Report a problem\". The person chose what went in:")
            include.sortedBy { it.ordinal }.forEach { appendLine("- ${it.title}") }
            appendLine()
            appendLine("Never included: cookies, session tokens, the account's own handle and id.")
            if (!keep) appendLine("Text, names, handles, ids and links are placeholders like <text 42>, <id> and <url host/path>.")
        }
        return files
    }

    /** Renders [value] for the preview sheet. */
    fun preview(value: Any): String = when (value) {
        is JsonElement -> pretty.encodeToString(JsonElement.serializer(), value).let { if (it.length > 40_000) it.take(40_000) + "\n…" else it }
        is String -> value
        else -> ""
    }

    fun zip(context: Context, files: Map<String, Any>): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "materialx-report-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())}.zip")
        ZipOutputStream(out.outputStream()).use { zip ->
            files.forEach { (name, v) ->
                zip.putNextEntry(ZipEntry(name))
                when (v) {
                    is JsonElement -> zip.write(pretty.encodeToString(JsonElement.serializer(), v).toByteArray())
                    is String -> zip.write(v.toByteArray())
                    is Bitmap -> ByteArrayOutputStream().use { b -> v.compress(Bitmap.CompressFormat.PNG, 100, b); zip.write(b.toByteArray()) }
                }
                zip.closeEntry()
            }
        }
        return out
    }

    /** Saves a copy in Downloads/MaterialX. */
    fun saveToDownloads(context: Context, file: File): Boolean = runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, file.name)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/MaterialX")
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
        context.contentResolver.openOutputStream(uri)?.use { o -> file.inputStream().use { it.copyTo(o) } }
        true
    }.getOrDefault(false)

    private fun ScreenNode.bare() = role == null && tag == null && text == null && description == null && input == null && !clickable && selected == null

    /** Wrapper nodes that carry nothing (one child, no role or text) are skipped; empty leaves dropped. */
    private fun tree(node: ScreenNode, r: Redactor): JsonObject {
        var n = node
        while (n.bare() && n.children.size == 1) n = n.children[0]
        return treeNode(n, r)
    }

    private fun treeNode(n: ScreenNode, r: Redactor): JsonObject = buildJsonObject {
        n.role?.let { put("role", it) }
        n.tag?.let { put("tag", it) }
        n.text?.let { put("text", r.text(it)) }
        n.description?.let { put("description", r.text(it)) }
        n.input?.let { put("input", r.text(it)) }
        if (n.clickable) put("clickable", true)
        n.selected?.let { put("selected", it) }
        put("bounds", n.bounds)
        val kids = n.children.filterNot { it.bare() && it.children.isEmpty() }
        if (kids.isNotEmpty()) put("children", buildJsonArray { kids.forEach { add(tree(it, r)) } })
    }

    /** The x.com outline: element names, roles and test ids stay; text and labels are redacted. */
    private fun JsonObject.bareElement() = keys.all { it == "t" || it == "c" }

    private fun outline(e: JsonElement, r: Redactor): JsonElement = when (e) {
        // Plain wrappers with a single child are skipped, empty ones dropped.
        is JsonObject -> if (e.bareElement() && (e["c"] as? kotlinx.serialization.json.JsonArray)?.size == 1) outline((e["c"] as kotlinx.serialization.json.JsonArray)[0], r)
        else JsonObject(e.filterNot { (k, v) -> k == "c" && (v as? kotlinx.serialization.json.JsonArray)?.isEmpty() == true }.mapValues { (k, v) ->
            if (k == "c" && v is kotlinx.serialization.json.JsonArray) return@mapValues kotlinx.serialization.json.JsonArray(
                v.filterNot { it is JsonObject && it.bareElement() && it["c"] == null }.map { outline(it, r) },
            )
            if ((k == "text" || k == "label" || k == "title") && v is JsonPrimitive && v.isString) JsonPrimitive(r.text(v.content)) else outline(v, r)
        })
        is kotlinx.serialization.json.JsonArray -> kotlinx.serialization.json.JsonArray(e.map { outline(it, r) })
        else -> e
    }
}
