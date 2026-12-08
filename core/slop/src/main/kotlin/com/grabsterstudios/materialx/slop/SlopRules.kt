package com.grabsterstudios.materialx.slop

/** The thresholds and choices behind every label (same meaning as the Zero Slop extension). */
object SlopRules {
    /** Post scores at or below this are not shown. */
    const val SCORE_MIN = 15
    /** Image scores below this are not shown. */
    const val IMAGE_MIN = 50

    /** A label the community has voted down clearly (more than 2 net down votes) is hidden. */
    fun votedDown(up: Long, down: Long) = down > up + 2

    fun showScore(s: PostScore) = s.percent > SCORE_MIN && !votedDown(s.upvotes, s.downvotes)
    fun showImage(s: ImageScore) = s.percent >= IMAGE_MIN && !votedDown(s.upvotes, s.downvotes)

    fun scoreTone(p: Int) = when { p >= 70 -> Tone.Red; p > SCORE_MIN -> Tone.Amber; else -> Tone.Green }
    fun imageTone(p: Int) = when { p >= 70 -> Tone.Red; p >= IMAGE_MIN -> Tone.Amber; else -> Tone.Green }

    fun scoreVerdict(p: Int) = when {
        p >= 70 -> "Likely AI-generated"
        p >= 30 -> "Mixed signals"
        p > SCORE_MIN -> "Some AI signals"
        else -> "Likely human-written"
    }

    fun imageVerdict(p: Int) = when {
        p >= 70 -> "Likely AI-generated"
        p >= 50 -> "Possibly AI-generated"
        p >= 30 -> "Hard to tell"
        else -> "Likely real"
    }

    /** The label a post shows: the highest-priority one among [candidates]. */
    fun pick(candidates: List<SlopBadge>): SlopBadge? = candidates.maxByOrNull { it.priority }

    /**
     * Whether a post should be blurred / hidden at [threshold] %: a known slop factory always is
     * (it counts as 100 %), and so is a post whose score reaches the threshold.
     */
    fun veil(threshold: Int, factory: Boolean, score: PostScore?): Veil? = when {
        factory -> Veil(100, "Slop factory")
        score != null && showScore(score) && score.percent >= threshold -> Veil(score.percent, "${score.percent}% AI")
        else -> null
    }

    private val UNSAFE = Regex("[^A-Za-z0-9_.-]+")
    private val EXT = Regex("""\.(jpe?g|png|webp)$""", RegexOption.IGNORE_CASE)

    /**
     * The registry's id for an image on X's image server: its path without the leading slash or
     * extension, other characters folded to `_` (`/media/AbC.jpg` → `media_AbC`). Null for other hosts.
     */
    fun mediaIdFor(url: String): String? {
        val m = Regex("""^https?://pbs\.twimg\.com(/[^?#]*)""").find(url) ?: return null
        val path = m.groupValues[1].removePrefix("/").replace(EXT, "")
        val id = path.replace(UNSAFE, "_")
        return id.takeIf { it.length in 3..300 }
    }

    /** Account documents are keyed by the handle in lower case, without the @. */
    fun accountId(handle: String) = handle.removePrefix("@").lowercase()
}
