package com.grabsterstudios.materialx.model

import kotlinx.serialization.Serializable

/** A user/account as shown in the UI. */
@Serializable
data class User(
    val id: String,
    val handle: String,
    val name: String,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val bio: String? = null,
    val location: String? = null,
    val url: String? = null,
    val followersCount: Long = 0,
    val followingCount: Long = 0,
    val postsCount: Long = 0,
    val verification: Verification = Verification.None,
    val isProtected: Boolean = false,
    val following: Boolean = false,
    val followedBy: Boolean = false,
    val createdAt: String? = null,
    val affiliateBadgeUrl: String? = null,
    /** Posts pinned to the profile (X allows one). */
    val pinnedIds: List<String> = emptyList(),
    /** Premium: this account may highlight its posts. */
    val canHighlight: Boolean = false,
    val highlightsCount: Long = 0,
) {
    /** Premium, a business or a government: long posts, formatting and edits. */
    val isPremium: Boolean get() = verification != Verification.None
}

enum class Verification { None, Blue, Business, Government }

/** An X Community. [role] is X's wire value: NonMember, Member, Moderator or Admin. */
data class Community(
    val id: String,
    val name: String,
    val description: String? = null,
    val memberCount: Long = 0,
    val isMember: Boolean = false,
    val role: String? = null,
    /** "Open", or a restricted policy where joining needs a moderator's approval. */
    val joinPolicy: String? = null,
    val bannerUrl: String? = null,
    val facepile: List<String> = emptyList(),
    val rules: List<CommunityRule> = emptyList(),
    val topic: String? = null,
    val createdAtMs: Long? = null,
) {
    val isOpen: Boolean get() = joinPolicy == null || joinPolicy == "Open"
    val isModerator: Boolean get() = role == "Moderator" || role == "Admin"
}

data class CommunityRule(val name: String, val description: String? = null)

@Serializable
data class Media(
    val type: MediaType,
    val url: String,
    val previewUrl: String,
    val width: Int,
    val height: Int,
    val altText: String? = null,
    /** Best (largest) MP4 for video and GIF: what downloads save. Playback picks from [variants]. */
    val videoUrl: String? = null,
    val durationMs: Long? = null,
    /** X's adaptive HLS playlist, when the video has one. */
    val hlsUrl: String? = null,
    /** Every progressive MP4 X offers, smallest bitrate first. */
    val variants: List<VideoVariant> = emptyList(),
    /** X's media id: an edited post keeps its media by it. */
    val id: String? = null,
)

@Serializable
data class VideoVariant(val url: String, val bitrate: Long, val width: Int = 0, val height: Int = 0) {
    companion object {
        private val SIZE = Regex("""/(\d{2,5})x(\d{2,5})/""")

        /** X puts the size in the path: `/vid/avc1/1280x720/abc.mp4`. */
        fun of(url: String, bitrate: Long): VideoVariant {
            val m = SIZE.find(url.substringBefore('?'))
            return VideoVariant(url, bitrate, m?.groupValues?.get(1)?.toInt() ?: 0, m?.groupValues?.get(2)?.toInt() ?: 0)
        }

        /**
         * The smallest MP4 that still fills a [screenW] x [screenH] screen when fitted (10% slack),
         * else the largest. Streaming the 1080p file on a phone wastes the first seconds loading
         * pixels nobody sees.
         */
        fun forScreen(variants: List<VideoVariant>, screenW: Int, screenH: Int): VideoVariant? {
            if (variants.isEmpty()) return null
            val sized = variants.filter { it.width > 0 && it.height > 0 }
            if (sized.isEmpty()) return variants.maxByOrNull { it.bitrate }
            return sized.sortedBy { it.width.toLong() * it.height }
                .firstOrNull { it.width >= screenW * 0.9 || it.height >= screenH * 0.9 }
                ?: sized.maxByOrNull { it.width.toLong() * it.height }
        }
    }
}

enum class MediaType { Photo, Video, Gif }

@Serializable
data class Poll(
    val options: List<PollOption>,
    val endsAt: String? = null,
    val closed: Boolean = false,
    val totalVotes: Long = 0,
)

@Serializable
data class PollOption(val label: String, val votes: Long)

@Serializable
data class LinkCard(
    val url: String,
    val title: String?,
    val description: String?,
    val domain: String?,
    val imageUrl: String?,
    val large: Boolean,
)

/** A post (tweet). Reposts wrap the original in [repostOf]. */
@Serializable
data class Post(
    val id: String,
    val author: User,
    val text: String,
    val createdAt: String,
    val replyCount: Long = 0,
    val repostCount: Long = 0,
    val likeCount: Long = 0,
    val quoteCount: Long = 0,
    val bookmarkCount: Long = 0,
    val viewCount: Long? = null,
    val liked: Boolean = false,
    val reposted: Boolean = false,
    val bookmarked: Boolean = false,
    val media: List<Media> = emptyList(),
    val quoted: Post? = null,
    val repostOf: Post? = null,
    val poll: Poll? = null,
    val card: LinkCard? = null,
    val inReplyToHandle: String? = null,
    /** The post this one answers (null for a post that starts a conversation). */
    val inReplyToId: String? = null,
    /** Who may reply, when the author limited it ("Only accounts @x mentions can reply"). */
    val replyLimit: String? = null,
    /** False when X says this account can't reply to it. */
    val canReply: Boolean = true,
    /** Who may reply, as a setting (the author's own posts offer to change it). */
    val replyControl: ReplyControl = ReplyControl.Everyone,
    val conversationId: String? = null,
    /** Premium formatting (bold / italic ranges) over [text]. */
    val styles: List<TextStyleSpan> = emptyList(),
    val communityNote: String? = null,
    /** The note's source links, over [communityNote]'s text (which shows them shortened). */
    val communityNoteLinks: List<TextLink> = emptyList(),
    /** The note's page on x.com (read the whole note, its sources, rate it). */
    val communityNoteUrl: String? = null,
    val isEdited: Boolean = false,
    val lang: String? = null,
    val promoted: Boolean = false,
    val sensitive: Boolean = false,
    /** X's own translation, when the timeline already carries one (Grok auto-translation). */
    val translation: Translation? = null,
    /** "Not interested in this post", when X offers it on this entry (For you). */
    val notInterested: FeedbackAction? = null,
    /** The author hid some replies (TweetDetail's `hasModeratedReplies`). */
    val hasHiddenReplies: Boolean = false,
    /** X's own "can this be translated" (false: already in the reader's language, or nothing to translate). */
    val translatable: Boolean? = null,
    /** The Space this post shares (its card), opened natively (D72). */
    val spaceId: String? = null,
    /** Until when (epoch ms) X lets its author change it; null when it can't be edited. */
    val editableUntilMs: Long? = null,
) {
    /** Whether the app can edit it: X says so, and nothing in it would be lost (replies and polls can't be edited). */
    fun canEdit(now: Long): Boolean =
        editableUntilMs != null && now < editableUntilMs && repostOf == null && inReplyToId == null && poll == null && media.all { it.id != null }
}

/** A post's text in another language. [sourceLanguage] is a code ("ja"); [sourceName] X's own name for it, when given. */
@Serializable
data class Translation(val text: String, val sourceLanguage: String? = null, val sourceName: String? = null, val by: String? = null)

/**
 * One of X's timeline feedback actions ("Not interested in this post"): [encoded] is sent back
 * through `timelinesFeedback` (or as form fields to [url] on older setups).
 */
@Serializable
data class FeedbackAction(
    val type: String,
    val prompt: String,
    val confirmation: String? = null,
    val encoded: String? = null,
    val url: String? = null,
    val metadata: String? = null,
    val hasUndo: Boolean = false,
)

/** An X List. */
data class XList(
    val id: String,
    val name: String,
    val description: String? = null,
    val memberCount: Long = 0,
    val subscriberCount: Long = 0,
    val owner: User? = null,
    val isPrivate: Boolean = false,
    val bannerUrl: String? = null,
    /** Pinned to Home (X's pinned timelines). */
    val pinned: Boolean = false,
    /** The viewer follows (subscribes to) it. */
    val following: Boolean = false,
    /** For "Add to list": the target account is already on it. */
    val isMember: Boolean = false,
    val facepile: List<String> = emptyList(),
)

/** Where a Space is in its life. */
enum class SpaceState { Scheduled, Live, Ended, Canceled, Unknown }

/** Someone in a Space: host, co-host, speaker or listener. */
data class SpaceParticipant(
    val user: User,
    val role: Role,
    val muted: Boolean = false,
) { enum class Role { Host, Cohost, Speaker, Listener } }

/** An X Space (AudioSpaceById, D72). [mediaKey] fetches its audio (live or replay). */
data class Space(
    val id: String,
    val title: String,
    val state: SpaceState,
    val host: User? = null,
    val participants: List<SpaceParticipant> = emptyList(),
    val listenerCount: Long = 0,
    val totalParticipated: Long = 0,
    val replayViews: Long = 0,
    val mediaKey: String? = null,
    val replayAvailable: Boolean = false,
    val scheduledStartMs: Long? = null,
    val startedAtMs: Long? = null,
    val endedAtMs: Long? = null,
) {
    val hosts: List<SpaceParticipant> get() = participants.filter { it.role == SpaceParticipant.Role.Host || it.role == SpaceParticipant.Role.Cohost }
    val speakers: List<SpaceParticipant> get() = participants.filter { it.role == SpaceParticipant.Role.Speaker }
    /** Something can be played: live now, or ended with a replay. */
    val playable: Boolean get() = mediaKey != null && (state == SpaceState.Live || (state == SpaceState.Ended && replayAvailable))
}

/** A Space's audio: an HLS playlist, live or replay. */
data class SpaceStream(val url: String, val live: Boolean)

/** A bookmark folder (X Premium). */
data class BookmarkFolder(val id: String, val name: String, val thumbnailUrl: String? = null)

/** One row in a timeline, after parsing and filtering. */
sealed interface TimelineItem {
    val key: String

    data class PostItem(
        override val key: String, val post: Post, val socialContext: String? = null,
        /** Among notifications (a mention or reply): new on X, like [Notification.xUnread]. */
        val xUnread: Boolean = false,
    ) : TimelineItem

    /** A reply chain shown together (home conversation module / thread). */
    data class Thread(override val key: String, val posts: List<Post>) : TimelineItem

    /** [moduleKind] is e.g. "who-to-follow" when the user came from an inserted module. */
    data class UserItem(
        override val key: String,
        val user: User,
        val promoted: Boolean = false,
        val moduleKind: String? = null,
    ) : TimelineItem

    data class Trend(
        override val key: String,
        val name: String,
        val context: String?,
        val postCount: String?,
        val promoted: Boolean = false,
        /** What to search for when opened (from the trend's link), else [name]. */
        val query: String? = null,
        /** Position in a ranked trends list ("1", "2"…), when X gives one. */
        val rank: String? = null,
        /** A news story's picture (Explore's "Today's News"). */
        val imageUrl: String? = null,
        /** Avatars of people posting about it (a story's facepile). */
        val faces: List<String> = emptyList(),
    ) : TimelineItem

    /** A list card (Lists screen, search, "Add to list"). [section] is the module it came in (e.g. "owned", "discover"). */
    data class ListItem(override val key: String, val list: XList, val section: String? = null) : TimelineItem

    /** A community card (Explore, your memberships). */
    data class CommunityItem(override val key: String, val community: Community) : TimelineItem

    /** An inserted module we don't render natively yet (sports carousel, upsell…), kept so filters can count it. */
    data class Unsupported(override val key: String, val kind: String) : TimelineItem

    data class Notification(
        override val key: String,
        val icon: String?,
        val text: String,
        val users: List<User>,
        val post: Post? = null,
        val timestamp: String? = null,
        /** New on X: X marks it unread (newer than what you last saw there, on any device). */
        val xUnread: Boolean = false,
        /** Where the notification leads on x.com (its own link, else the post or the account). */
        val link: String? = null,
    ) : TimelineItem {
        /**
         * MaterialX's own unread key: what the notification is about plus where it leads, not X's
         * entry id. If X renumbers its entries the same notification keeps its state, and a new
         * one is never mistaken for an old one.
         */
        val unreadKey: String get() = "${icon ?: "note"}|${NotificationLinks.normalize(link) ?: key}"
    }
}

/** A page of timeline items plus the cursors to page further. */
data class TimelinePage(
    val items: List<TimelineItem>,
    val topCursor: String?,
    val bottomCursor: String?,
    /** Entries removed by the ad blocker / filters, for the stats counter. */
    val blockedCount: Int = 0,
    /** X said to drop what the list held before this page. */
    val startsOver: Boolean = false,
)

/** A link over [start, end) of some text that shows it under other words (a note's shortened sources). */
@Serializable
data class TextLink(val start: Int, val end: Int, val url: String)

/** Bold and/or italic over [start, end) of a post's text (X Premium formatting). */
@Serializable
data class TextStyleSpan(val start: Int, val end: Int, val bold: Boolean = false, val italic: Boolean = false) {
    /** X's names for the styles, as sent in `richtext_types`. */
    val types: List<String> get() = buildList { if (bold) add("Bold"); if (italic) add("Italic") }
}

/**
 * Who can reply to a post, as x.com's composer offers it. [wire] is X's `conversation_control`
 * mode (null = anyone can reply).
 */
@Serializable
enum class ReplyControl(val wire: String?) {
    Everyone(null),
    /** Accounts the author follows (and mentions). */
    Following("Community"),
    Verified("Verified"),
    /** Only accounts mentioned in the post. */
    Mentioned("ByInvitation");

    companion object {
        fun fromWire(mode: String?): ReplyControl = entries.firstOrNull { it.wire != null && it.wire == mode } ?: Everyone
    }
}

/** A post waiting on X to be published at [executeAt] (epoch ms). */
@Serializable
data class ScheduledTweet(
    val id: String,
    val executeAt: Long,
    val text: String,
    val mediaIds: List<String> = emptyList(),
    /** Preview images for the attached media, when X sends them. */
    val mediaUrls: List<String> = emptyList(),
)
