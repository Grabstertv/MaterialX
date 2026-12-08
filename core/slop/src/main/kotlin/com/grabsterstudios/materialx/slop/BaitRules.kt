package com.grabsterstudios.materialx.slop

/** One highlighted phrase: where it is, what kind of bait it is, and why that matters. */
data class BaitSpan(val start: Int, val end: Int, val label: String, val why: String, val strong: Boolean)

/**
 * MaterialX's own bait-phrase rules (written for this app; same idea as Zero Slop's "Hunter
 * Vision", none of its list). Strong rules are tactics that rarely appear in ordinary posts;
 * weak ones are hype that's only suspicious in numbers. Matching is local; nothing is sent anywhere.
 */
object BaitRules {
    private class Rule(pattern: String, val label: String, val why: String, val strong: Boolean = true, ignoreCase: Boolean = true) {
        val regex = if (ignoreCase) Regex(pattern, RegexOption.IGNORE_CASE) else Regex(pattern)
    }

    private const val NUM = """\d{1,3}"""

    private val RULES = listOf(
        // Engagement gates: do something for the algorithm before you get anything.
        Rule("""\b(?:like|repost|retweet|follow)\b[^.\n]{0,24}?(?:\band\b|&|\+)\s*(?:comment|reply|follow|repost|retweet|bookmark)\b""",
            "Engagement gate", "Asks for likes, reposts or follows in exchange for something, to game the ranking."),
        Rule("""\b(?:comment|reply)\s+(?:with\s+)?["“'‘]?(?-i:[A-Z][A-Z0-9]{1,15})["”'’]?(?=\s|$|[.!,])""",
            "Comment funnel", "\"Comment a keyword and I'll send it\": comments are farmed to boost the post."),
        Rule("""\b(?:dm\s+me|message\s+me|check\s+(?:your|my)\s+dms?|i'?ll\s+(?:dm|send)\s+(?:it|you|the\s+\w+))\b""",
            "DM funnel", "Moves you into private messages, usually toward a sale."),
        Rule("""\b(?:bookmark|save)\s+(?:this|it)(?:\s+(?:post|thread|now|for\s+later))?\b""",
            "Save bait", "Asking for saves makes the post rank higher, whatever its value."),
        // Money promises.
        Rule("""\$\s?\d[\d,.]*\s?[km]?\s*(?:/|\bper\b|\ba\b|\ban\b|\bevery\b)\s*(?:day|week|month|mo|hour|hr|year)\b""",
            "Income claim", "An unverifiable earnings figure, used to switch off scepticism."),
        Rule("""\b(?:make|made|making|earn|earned|earning|generate|generating)\s+(?:over\s+|up\s+to\s+|an\s+extra\s+)?\$\s?\d""",
            "Income claim", "Promises money without showing how."),
        Rule("""\b(?:normally|usually|worth|sells?\s+for)\s+\$\s?\d[\d,]*[^.\n]{0,30}\bfree\b""",
            "Fake discount", "A made-up price makes a giveaway look valuable."),
        // Formulaic lists.
        Rule("""\bhere\s+(?:are|is)\s+(?:the\s+|my\s+)?$NUM\b""",
            "List formula", "\"Here are N…\": a template that holds attention below the fold."),
        Rule("""\b$NUM\s+(?:free\s+|insane\s+|powerful\s+|best\s+)?(?:ai\s+)?(?:tools|prompts|websites|sites|apps|hacks|secrets|ways|tips|repos|skills|courses|extensions)\b""",
            "List formula", "Numbered tool and prompt lists are the slop factory's staple."),
        Rule("""\b(?:steal|copy|use|try|grab)\s+(?:these|this|my)\s+(?:$NUM\s+)?prompts?\b""",
            "Prompt bait", "Copy-paste prompt collections with little real use."),
        // Replacement and doom hype.
        Rule("""\b(?:replaces?|replacing|replaced|kills?|killed|destroys?|destroyed)\s+(?:your\s+|every\s+|a\s+)?(?:\$[\d,]+\s+)?(?:agency|lawyer|designer|developer|copywriter|consultant|editor|marketing\s+team|photographer|accountant|job)s?\b""",
            "Replacement hype", "Claims a tool replaces a whole profession, to get clicks."),
        Rule("""(?-i:\b(?:BREAKING|GAME\s?OVER|IT'?S\s+OVER|GOODBYE)\b)""",
            "Clickbait opener", "A shouted opener that creates urgency out of nothing.", ignoreCase = false),
        Rule("""\b(?:nobody|no\s+one)\s+(?:is\s+)?talking\s+about\b|\b9\d\s?%\s+of\s+(?:people|you|users|developers)\b|\bmost\s+people\s+(?:don'?t|won'?t|will\s+never)\s+(?:know|realize|notice)\b""",
            "Fake consensus", "Suggests everyone else is ahead of you, so you keep reading."),
        // Lead magnets and scarcity.
        Rule("""\bfor\s+free\b|\b100\s?%\s+free\b|\bfree\s+(?:guide|course|ebook|e-book|pdf|template|playbook|blueprint|cheat\s?sheet|access)\b""",
            "Lead magnet", "\"Free\" bait that leads to a course, list or referral link."),
        Rule("""\bonly\s+\d+\s+(?:spots|seats|copies|places)\b|\bfirst\s+\d+\s+people\b|\bfree\s+for\s+(?:the\s+next\s+)?\d+\s+hours?\b|\blimited\s+time\b""",
            "Scarcity", "A fake deadline or limit to rush you."),
        Rule("""\bgiveaway\b|\bgiving\s+away\b""",
            "Giveaway", "Giveaways are often a way to grow bot networks."),
        // Hustle language.
        Rule("""\bpassive\s+income\b|\bside\s+hustle\b|\bfaceless\s+(?:channel|account|page|business)\b|\bfinancial\s+freedom\b|\bquit\s+(?:my|your)\s+(?:9\s?-\s?5|job)\b""",
            "Hustle buzzword", "Sells an easy-money fantasy."),
        Rule("""\bno\s+(?:experience|skills?|coding|code|camera|degree|audience)\s+(?:needed|required)\b""",
            "Too easy", "Makes success sound effortless so you don't ask questions."),
        // Weaker signals: hype that only means something in bulk.
        Rule("""\bthis\s+is\s+(?:insane|wild|crazy|unreal)\b|\bmind[\s-]?blowing\b|\bgame[\s-]?changer\b|\bchanged\s+my\s+life\b""",
            "Hype", "Superlatives standing in for substance.", strong = false),
        Rule("""\bhere'?s\s+(?:how|why)\b|\blet\s+that\s+sink\s+in\b|\bread\s+(?:that|this)\s+again\b""",
            "Curiosity gap", "Teases a payoff to keep you scrolling.", strong = false),
        Rule("""🧵|👇+""",
            "Thread bait", "Points you down the thread to raise time spent on it.", strong = false),
        Rule("""[\x{1D400}-\x{1D7FF}]+""",
            "Styled letters", "Maths-alphabet letters used to stand out and dodge filters.", strong = false),
    )

    /** The bait phrases in [text]: non-overlapping, strong rules and longer matches first. */
    fun match(text: String): List<BaitSpan> {
        if (text.isBlank()) return emptyList()
        val all = RULES.flatMap { r ->
            r.regex.findAll(text).map { m -> BaitSpan(m.range.first, m.range.last + 1, r.label, r.why, r.strong) }.toList()
        }
        val kept = ArrayList<BaitSpan>()
        all.sortedWith(compareByDescending<BaitSpan> { it.strong }.thenByDescending { it.end - it.start }).forEach { s ->
            if (kept.none { it.start < s.end && s.start < it.end }) kept += s
        }
        return kept.sortedBy { it.start }
    }
}
