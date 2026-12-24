package com.grabsterstudios.materialx.adblock.web

/** What a web request is for. Android doesn't say, so a request can be several (see [guess]). */
object WebType {
    const val SCRIPT = 1
    const val IMAGE = 2
    const val STYLE = 4
    const val FONT = 8
    const val MEDIA = 16
    const val XHR = 32
    const val FRAME = 64
    const val OTHER = 128
    const val ALL = 255

    /** The types a request may be, from its Accept header and its address. */
    fun guess(url: String, accept: String?): Int {
        val a = accept.orEmpty().lowercase()
        if (a.startsWith("text/html")) return FRAME
        if (a.startsWith("text/css")) return STYLE
        if (a.startsWith("image/")) return IMAGE
        return when (url.substringBefore('?').substringBefore('#').substringAfterLast('/').substringAfterLast('.', "").lowercase()) {
            "js", "mjs" -> SCRIPT
            "css" -> STYLE
            "png", "jpg", "jpeg", "gif", "webp", "svg", "ico", "avif" -> IMAGE
            "woff", "woff2", "ttf", "otf" -> FONT
            "mp4", "webm", "m3u8", "m4s", "ts", "mp3", "aac" -> MEDIA
            "json" -> XHR
            else -> SCRIPT or XHR or OTHER
        }
    }
}

/**
 * Blocklists in the Adblock Plus / EasyList syntax, for the X pages the app shows (D77).
 *
 * Only X's own pages load here, so rules meant for other sites are dropped while parsing, and
 * hiding rules are used only when written for x.com or twitter.com. Rules with options we can't
 * honour are skipped (and counted), never half-applied.
 */
class WebFilter private constructor(
    private val block: Index,
    private val allow: Index,
    /** CSS selectors to hide on X's pages. */
    val hide: List<String>,
    /** Rules in use, and ones skipped because they need something unsupported. */
    val used: Int,
    val skipped: Int,
) {
    val isEmpty: Boolean get() = used == 0

    /** Should this request, made by a page on [pageHost], be stopped? [types]: see [WebType.guess]. */
    fun blocks(url: String, pageHost: String, types: Int): Boolean {
        val req = Request(url, pageHost.lowercase(), types)
        block.find(req, null) ?: return false
        return allow.find(req, null) == null || block.find(req, true) != null
    }

    private class Request(val url: String, val pageHost: String, val types: Int) {
        val lower = url.lowercase()
        val hostStart = lower.indexOf("://").let { if (it < 0) 0 else it + 3 }
        val hostEnd = lower.indexOfAny(charArrayOf('/', '?', '#', ':'), hostStart).let { if (it < 0) lower.length else it }
        val thirdParty = !sameParty(lower.substring(hostStart, hostEnd), pageHost)
        /** The host and each domain above it, hashed ("a.b.com", "b.com", "com"). */
        val hosts: LongArray by lazy(LazyThreadSafetyMode.NONE) {
            val out = ArrayList<Long>(4)
            var at = hostStart
            while (at in 0..<hostEnd) {
                out += hash(lower, at, hostEnd)
                at = lower.indexOf('.', at).let { if (it < 0 || it >= hostEnd) -1 else it + 1 }
            }
            out.toLongArray()
        }
    }

    private class Rule(
        val pattern: String, val hostAnchor: Boolean, val startAnchor: Boolean, val endAnchor: Boolean,
        val matchCase: Boolean, val types: Int, /** null = either. */ val thirdParty: Boolean?,
        val onlyOn: List<String>?, val notOn: List<String>?, val important: Boolean,
    ) {
        /** Just "||host^", as most rules are: kept as a number instead of an object. */
        val plainHost: String?
            get() = if (!hostAnchor || endAnchor || matchCase || important || types != WebType.ALL || onlyOn != null || notOn != null || thirdParty == false) null
            else pattern.removeSuffix("^").takeIf { it.length == pattern.length - 1 && it.isNotEmpty() && it.all { c -> c.isLetterOrDigit() || c == '-' || c == '.' } }

        fun matches(r: Request): Boolean {
            if (types and r.types == 0) return false
            if (thirdParty != null && thirdParty != r.thirdParty) return false
            if (onlyOn != null && onlyOn.none { onDomain(r.pageHost, it) }) return false
            if (notOn != null && notOn.any { onDomain(r.pageHost, it) }) return false
            val text = if (matchCase) r.url else r.lower
            if (startAnchor) return glob(text, 0, floating = false)
            if (!hostAnchor) return glob(text, 0, floating = true)
            // "||": at the host's start or right after one of its dots.
            var at = r.hostStart
            while (at in 0..<r.hostEnd) {
                if (glob(text, at, floating = false)) return true
                at = text.indexOf('.', at).let { if (it < 0 || it >= r.hostEnd) -1 else it + 1 }
            }
            return false
        }

        /** "*" = anything, "^" = a separator or the end. Backtracks to the last star only, so it stays fast. */
        private fun glob(s: String, from: Int, floating: Boolean): Boolean {
            var i = from
            var p = 0
            var starP = if (floating) 0 else -1
            var starI = from
            while (true) {
                if (p == pattern.length) {
                    if (!endAnchor || i == s.length) return true
                } else {
                    val c = pattern[p]
                    if (c == '*') { p++; starP = p; starI = i; continue }
                    if (i < s.length && (c == s[i] || c == '^' && isSeparator(s[i]))) { p++; i++; continue }
                    if (i == s.length && c == '^') { p++; continue }
                }
                if (starP < 0 || starI >= s.length) return false
                starI++; i = starI; p = starP
            }
        }
    }

    /** Rules by one word they need in the address, so a request only checks the few that could match. */
    private class Index(rules: List<Rule>) {
        private val byToken = HashMap<String, MutableList<Rule>>()
        private val rest = ArrayList<Rule>()
        /** Hashes of plain host rules, sorted: always, and only from other sites. */
        private val hosts: LongArray
        private val thirdPartyHosts: LongArray

        init {
            val (plain, others) = rules.partition { it.plainHost != null }
            fun hashes(of: List<Rule>) = of.map { it.plainHost!!.let { h -> hash(h, 0, h.length) } }.toLongArray().also { it.sort() }
            hosts = hashes(plain.filter { it.thirdParty == null })
            thirdPartyHosts = hashes(plain.filter { it.thirdParty == true })
            for (rule in others) {
                val token = tokens(rule).minByOrNull { (byToken[it]?.size ?: 0) * 100 - it.length }
                if (token == null) rest += rule else byToken.getOrPut(token) { ArrayList(1) } += rule
            }
        }

        fun find(r: Request, important: Boolean?): Rule? {
            fun ok(rule: Rule) = (important == null || rule.important == important) && rule.matches(r)
            if (important != true) {
                if (r.hosts.any { hosts.binarySearch(it) >= 0 || r.thirdParty && thirdPartyHosts.binarySearch(it) >= 0 }) return PLAIN_HOST
            }
            rest.firstOrNull(::ok)?.let { return it }
            if (byToken.isEmpty()) return null
            var start = -1
            for (i in 0..r.lower.length) {
                if (i < r.lower.length && isWord(r.lower[i])) { if (start < 0) start = i; continue }
                if (start >= 0) {
                    if (i - start >= MIN_TOKEN) byToken[r.lower.substring(start, i)]?.firstOrNull(::ok)?.let { return it }
                    start = -1
                }
            }
            return null
        }

        /** Whole words only: one touching a "*" or an open end may be part of a longer word in the address. */
        private fun tokens(rule: Rule): List<String> {
            val p = rule.pattern.lowercase()
            val out = ArrayList<String>()
            var start = -1
            for (i in 0..p.length) {
                if (i < p.length && isWord(p[i])) { if (start < 0) start = i; continue }
                if (start >= 0) {
                    val left = if (start == 0) rule.hostAnchor || rule.startAnchor else p[start - 1] != '*'
                    val right = if (i == p.length) rule.endAnchor else p[i] != '*'
                    val word = p.substring(start, i)
                    if (left && right && word.length >= MIN_TOKEN && word !in COMMON) out += word
                    start = -1
                }
            }
            return out
        }
    }

    companion object {
        /** Where the app's web pages live. One company: requests between these are never "third-party". */
        private val X_PAGES = listOf("x.com", "twitter.com")
        private val X_PARTY = X_PAGES + listOf("twimg.com", "t.co", "pscp.tv", "video.pscp.tv")
        private const val MIN_TOKEN = 3
        private val COMMON = setOf("http", "https", "www", "com")

        private val PLAIN_HOST = Rule("", true, false, false, false, WebType.ALL, null, null, null, false)

        /** FNV-1a, 64 bits: with 100,000 hosts a clash is a one in billions chance. */
        private fun hash(s: String, from: Int, to: Int): Long {
            var h = -3750763034362895579L
            for (i in from..<to) h = (h xor s[i].code.toLong()) * 1099511628211L
            return h
        }

        private fun isWord(c: Char) = c in 'a'..'z' || c in '0'..'9' || c == '%'
        private fun isSeparator(c: Char) = !(c.isLetterOrDigit() || c == '_' || c == '-' || c == '.' || c == '%')
        private fun onDomain(host: String, domain: String) = host == domain || host.endsWith(".$domain")
        private fun site(host: String): String =
            if (X_PARTY.any { onDomain(host, it) }) "x.com" else host.split('.').takeLast(2).joinToString(".")
        private fun sameParty(a: String, b: String) = site(a) == site(b)
        /** A rule for [domain] can matter on X's pages. */
        private fun onX(domain: String) = X_PAGES.any { onDomain(domain, it) || onDomain(it, domain) }

        fun parse(lists: List<String>): WebFilter {
            val block = ArrayList<Rule>()
            val allow = ArrayList<Rule>()
            val hide = LinkedHashSet<String>()
            val unhide = HashSet<String>()
            var skipped = 0
            for (list in lists) for (raw in list.lineSequence()) {
                val line = raw.trim()
                if (line.isEmpty() || line[0] == '!' || line.startsWith("[Adblock")) continue
                // The regex only runs on lines that can be hiding rules for X (there are 100,000 others).
                val css = if (HIDE_MARKS.any { it in line }) COSMETIC.find(line) else null
                if (css != null) {
                    val (domains, except, special, selector) = css.destructured
                    val names = domains.split(',').filter { it.isNotEmpty() }
                    if (names.none { !it.startsWith("~") && onX(it.lowercase()) } || names.any { it.startsWith("~") && onX(it.drop(1).lowercase()) }) continue
                    if (special.isNotEmpty() || !safeSelector(selector)) { skipped++; continue }
                    if (except.isNotEmpty()) unhide += selector else hide += selector
                    continue
                }
                val host = if (line[0] == '0' || line[0] == '1') HOSTS_LINE.find(line)?.groupValues?.get(1) else null
                if (host == null && line[0] == '#') continue // a hosts file's comment
                when (val r = network(if (host != null) "||$host^" else line.removePrefix("@@"))) {
                    is Parsed.Use -> if (host == null && line.startsWith("@@")) allow += r.rule else block += r.rule
                    Parsed.Unsupported -> skipped++
                    Parsed.NotForX -> Unit
                }
            }
            hide -= unhide
            return WebFilter(Index(block), Index(allow), hide.toList(), block.size + allow.size + hide.size, skipped)
        }

        /** How many rules a downloaded list holds, before leaving out the ones for other sites. */
        fun countRules(list: String): Int = list.lineSequence().count { l -> l.trim().let { it.isNotEmpty() && it[0] != '!' && it[0] != '[' && it[0] != '<' && (it[0] != '#' || it.startsWith("##")) } }

        /** The list's own name ("! Title: EasyList"). */
        fun title(list: String): String? = list.lineSequence().take(40)
            .firstNotNullOfOrNull { TITLE.find(it)?.groupValues?.get(1)?.trim() }?.take(60)?.takeIf { it.isNotEmpty() }

        private val TITLE = Regex("""^[!#]\s*Title:\s*(.+)$""", RegexOption.IGNORE_CASE)
        private val HIDE_MARKS = listOf("##", "#@", "#?#", "#$#", "#%#")
        private val COSMETIC = Regex("""^([^#\s/|]*)#(@?)([?$%]?)#(.+)$""")
        private val HOSTS_LINE = Regex("""^(?:0\.0\.0\.0|127\.0\.0\.1)\s+([A-Za-z0-9.-]+\.[A-Za-z0-9-]+)(?:\s*#.*)?$""")

        /** Plain CSS only, and nothing that could break out of the rule it's put in. */
        private fun safeSelector(s: String) = s.none { it in "{}<;\\@" } && "/*" !in s &&
            UNSUPPORTED_CSS.none { it in s }
        private val UNSUPPORTED_CSS = listOf(":-abp-", ":has-text(", ":matches-", ":upward(", ":xpath(", ":style(", ":remove(", ":min-text-length(", ":others(", ":watch-attr(", "+js(", "^script")

        private sealed interface Parsed {
            class Use(val rule: Rule) : Parsed
            data object NotForX : Parsed
            data object Unsupported : Parsed
        }

        private val TYPES = mapOf(
            "script" to WebType.SCRIPT, "image" to WebType.IMAGE, "stylesheet" to WebType.STYLE, "css" to WebType.STYLE,
            "font" to WebType.FONT, "media" to WebType.MEDIA, "xmlhttprequest" to WebType.XHR, "xhr" to WebType.XHR,
            "subdocument" to WebType.FRAME, "frame" to WebType.FRAME, "other" to WebType.OTHER, "ping" to WebType.OTHER,
            "beacon" to WebType.OTHER, "object" to WebType.OTHER,
        )
        /** Kinds the app never sees as requests (popups open in the browser; WebSockets aren't reported). */
        private val NEVER = setOf("popup", "popunder", "websocket", "webrtc", "document", "doc", "elemhide", "ehide", "generichide", "ghide", "specifichide", "shide", "genericblock", "object-subrequest")

        private fun network(line: String): Parsed {
            if (line.startsWith("/") && line.any { it in "\\[(+" } && REGEX_RULE.matches(line)) return Parsed.Unsupported
            val cut = line.lastIndexOf('$').takeIf { it >= 0 && OPTIONS.matches(line.substring(it + 1)) } ?: line.length
            var pattern = line.substring(0, cut)
            if (pattern.any { it.isWhitespace() }) return Parsed.Unsupported
            var only = 0
            var not = 0
            var never = false
            var third: Boolean? = null
            var matchCase = false
            var important = false
            var onlyOn: List<String>? = null
            var notOn: List<String>? = null
            if (cut < line.length) for (o in line.substring(cut + 1).split(',')) {
                val off = o.startsWith("~")
                val name = o.removePrefix("~").substringBefore('=').lowercase()
                val type = TYPES[name]
                when {
                    type != null -> if (off) not = not or type else only = only or type
                    name in NEVER -> if (!off) never = true
                    name == "all" -> only = WebType.ALL
                    name == "third-party" || name == "3p" -> third = !off
                    name == "first-party" || name == "1p" -> third = off
                    name == "match-case" -> matchCase = !off
                    name == "important" -> important = true
                    name.isNotEmpty() && name.all { it == '_' } -> Unit
                    name == "domain" || name == "from" -> {
                        val (no, yes) = o.substringAfter('=').lowercase().split('|').filter { it.isNotEmpty() }.partition { it.startsWith("~") }
                        if (yes.isNotEmpty()) onlyOn = yes.filter(::onX).ifEmpty { return Parsed.NotForX }
                        notOn = no.map { it.drop(1) }.filter(::onX).ifEmpty { null }
                    }
                    else -> return Parsed.Unsupported
                }
            }
            if (only == 0 && never) return Parsed.NotForX
            val types = (if (only == 0) WebType.ALL else only) and not.inv()
            if (types == 0) return Parsed.NotForX
            val host = pattern.startsWith("||")
            val start = !host && pattern.startsWith("|")
            pattern = pattern.removePrefix(if (host) "||" else if (start) "|" else "")
            val end = pattern.endsWith("|")
            pattern = pattern.removeSuffix("|")
            if (!matchCase) pattern = pattern.lowercase()
            // Needs something to go on, unless it's limited to X's pages on purpose.
            if (pattern.count { it.isLetterOrDigit() } < 2 && onlyOn == null) return Parsed.Unsupported
            return Parsed.Use(Rule(pattern, host, start, end, matchCase, types, third, onlyOn, notOn, important))
        }

        private val REGEX_RULE = Regex("""^/.+/(\$[\w~,=|.-]+)?$""")
        private val OPTIONS = Regex("""^~?[\w-]+(=[^,\s]*)?(,~?[\w-]+(=[^,\s]*)?)*$""")

        val EMPTY = parse(emptyList())
    }
}
