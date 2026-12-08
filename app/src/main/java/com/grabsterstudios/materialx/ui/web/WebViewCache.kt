package com.grabsterstudios.materialx.ui.web

import android.webkit.WebView

/**
 * Keeps tab-root WebViews (Chat, Grok) alive while their tab isn't showing, so switching back is
 * instant: the page, its scroll position and XChat's decrypted state are all still there instead
 * of reloading from scratch. Keys include the theme, so a theme change builds a fresh page.
 * Cleared when the account changes (the cookies, and so the page, belong to one account).
 * Main thread only.
 */
object WebViewCache {
    private val views = HashMap<String, WebView>()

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
