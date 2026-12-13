package com.grabsterstudios.materialx.ui.web

import android.webkit.WebView
import java.util.WeakHashMap

/**
 * Keeps tab-root WebViews (Chat, Grok) alive while their tab isn't showing, so switching back is
 * instant: the page, its scroll position and XChat's decrypted state are all still there instead
 * of reloading from scratch. Keys include the theme, so a theme change builds a fresh page.
 * Cleared when the account changes (the cookies, and so the page, belong to one account).
 * Main thread only.
 */
object WebViewCache {
    private val views = HashMap<String, WebView>()

    /**
     * Each page's history index once its first load settled: entries x.com adds while loading
     * (redirects, a modal pushed over Home) sit at or below it, so back never lands on them.
     */
    val settledIndex = WeakHashMap<WebView, Int>()

    /** Views whose renderer died: never kept or reused, only destroyed. */
    private val dead = WeakHashMap<WebView, Unit>()

    fun markDead(view: WebView) { dead[view] = Unit }

    fun isDead(view: WebView) = view in dead

    fun take(key: String): WebView? = views.remove(key)

    fun put(key: String, view: WebView) {
        views.put(key, view)?.takeIf { it !== view }?.destroy()
        // Same page under an older theme: no longer reachable, free it.
        val page = key.substringBefore('|')
        views.keys.filter { it != key && it.substringBefore('|') == page }.forEach { views.remove(it)?.destroy() }
    }

    fun clear() {
        views.values.forEach { it.destroy() }
        views.clear()
    }
}
