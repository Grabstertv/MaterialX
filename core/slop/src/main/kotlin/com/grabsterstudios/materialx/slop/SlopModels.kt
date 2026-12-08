package com.grabsterstudios.materialx.slop

import kotlinx.serialization.Serializable

/** The four colours labels come in. */
enum class Tone { Red, Amber, Blue, Green }

/** What the Zero Slop community says about an account. */
enum class AccountLabel(val label: String, val tone: Tone, val title: String, val description: String, val priority: Int) {
    Factory(
        "Slop factory", Tone.Red, "Known slop factory",
        "People flagged this account for churning out engagement bait at scale.", 50,
    ),
    HighAi(
        "High AI use", Tone.Blue, "Lots of AI content",
        "People flagged this account for posting a lot of AI-made content, without a slop factory's tricks.", 40,
    ),
    Suspicious(
        "Suspicious", Tone.Amber, "Possible amplifier",
        "This account recently reposted or quoted a known slop factory.", 20,
    ),
    Human(
        "Human", Tone.Green, "Real person",
        "People confirmed this account is a real person posting their own words.", 5,
    ),
}

/** An account's registry entry. [label] null = known, but not labelled. */
@Serializable
data class AccountRecord(
    val label: AccountLabel? = null,
    val upvotes: Long = 0,
    val downvotes: Long = 0,
    /** The post that got it marked suspicious (an amplified slop post). */
    val reasonTweetId: String? = null,
)

/** A post's registry entry: an estimate of how much of it is machine-written. */
@Serializable
data class PostScore(val percent: Int, val upvotes: Long = 0, val downvotes: Long = 0)

/** A photo's or video's registry entry: the community's average AI-image score. */
@Serializable
data class ImageScore(val percent: Int, val checks: Long = 0, val video: Boolean = false, val upvotes: Long = 0, val downvotes: Long = 0)

/** A profile's AI-heavy posts in the registry. */
data class ProfileStats(val heavyPosts: Int, val averagePercent: Int)

/** The one label a post shows (the most important wins). */
sealed class SlopBadge(val priority: Int) {
    abstract val label: String
    abstract val tone: Tone

    /** Your own answer on this post. */
    data class Mine(val slop: Boolean) : SlopBadge(60) {
        override val label get() = if (slop) "You: slop" else "You: not slop"
        override val tone get() = if (slop) Tone.Red else Tone.Green
    }
    data class Account(val handle: String, val record: AccountRecord, val kind: AccountLabel) : SlopBadge(kind.priority) {
        override val label get() = kind.label
        override val tone get() = kind.tone
    }
    data class Score(val tweetId: String, val score: PostScore) : SlopBadge(30) {
        override val label get() = "${score.percent}% AI"
        override val tone get() = SlopRules.scoreTone(score.percent)
    }
    data class Image(val mediaId: String, val score: ImageScore) : SlopBadge(25) {
        override val label get() = "${score.percent}% AI ${if (score.video) "video" else "image"}"
        override val tone get() = SlopRules.imageTone(score.percent)
    }
}

/** Why a post is blurred or hidden. */
data class Veil(val percent: Int, val reason: String)
