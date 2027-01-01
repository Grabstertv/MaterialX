package com.grabsterstudios.materialx.network

import java.net.URLDecoder
import com.grabsterstudios.materialx.model.Community
import com.grabsterstudios.materialx.model.BookmarkFolder
import com.grabsterstudios.materialx.model.FeedbackAction
import com.grabsterstudios.materialx.model.Translation
import com.grabsterstudios.materialx.model.XList
import com.grabsterstudios.materialx.model.TextStyleSpan
import com.grabsterstudios.materialx.model.CommunityRule
import com.grabsterstudios.materialx.model.LinkCard
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.MediaType
import com.grabsterstudios.materialx.model.Poll
import com.grabsterstudios.materialx.model.PollOption
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.TimelinePage
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.model.Verification
import com.grabsterstudios.materialx.model.VideoVariant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull
import com.grabsterstudios.materialx.model.ScheduledTweet
import com.grabsterstudios.materialx.model.TextLink
import java.math.BigInteger

/**
 * Parses X's URT ("Unified Rich Timeline") responses into [TimelinePage]s.
 * Tolerant by design: unknown shapes are skipped, never crash the timeline.
 */
object TimelineParser {

    /** Finds `instructions` anywhere under [data] (each endpoint nests it differently). */
    fun parse(data: JsonObject): TimelinePage {
        val timeline = findTimeline(data) ?: return TimelinePage(emptyList(), null, null)
        val instructions = timeline.arr("instructions") ?: return TimelinePage(emptyList(), null, null)
        val feedback = feedbackActions(timeline)
        val items = ArrayList<TimelineItem>()
        var top: String? = null
        var bottom: String? = null
        // Notifications: X says which entries are unread (sort index above a mark).
        var unreadAbove: BigInteger? = null
        val sortIndex = HashMap<String, String>()
        var startsOver = false
        for (ins in instructions.objects()) {
            val entries = when (ins.s("type") ?: ins.s("__typename")) {
                "TimelineAddEntries" -> ins.arr("entries").objects()
                "TimelinePinEntry", "TimelineReplaceEntry" -> listOfNotNull(ins.obj("entry"))
                "TimelineAddToModule" -> ins.arr("moduleItems").objects()
                "TimelineClearCache" -> { startsOver = true; emptyList() }
                "TimelineMarkEntriesUnreadGreaterThanSortIndex" -> { unreadAbove = ins.s("sort_index")?.toBigIntegerOrNull(); emptyList() }
                else -> emptyList()
            }
            for (e in entries) {
                val entryId = e.s("entryId") ?: continue
                e.s("sortIndex")?.let { sortIndex[entryId] = it }
                val content = e.obj("content") ?: e.obj("item") ?: continue
                when (content.s("entryType") ?: content.s("__typename")) {
                    "TimelineTimelineCursor" -> when (content.s("cursorType")) {
                        "Top" -> top = content.s("value")
                        "Bottom" -> bottom = content.s("value")
                    }
                    "TimelineTimelineModule" -> items += parseModule(entryId, content)
                    else -> {
                        val ic = content.obj("itemContent") ?: content.obj("content")
                        if (ic?.s("cursorType") == "Bottom") bottom = ic.s("value")
                        else if (ic?.s("cursorType") == "Top") top = ic.s("value")
                        else ic?.let { parseItem(entryId, it) }?.let { item ->
                            val action = notInterested(content, feedback)
                            items += if (action != null && item is TimelineItem.PostItem) item.copy(post = item.post.copy(notInterested = action)) else item
                        }
                    }
                }
            }
        }
        unreadAbove?.let { mark ->
            for (i in items.indices) {
                val item = items[i]
                val idx = sortIndex[item.key]?.toBigIntegerOrNull() ?: continue
                if (idx <= mark) continue
                items[i] = when (item) {
                    is TimelineItem.Notification -> item.copy(xUnread = true)
                    is TimelineItem.PostItem -> item.copy(xUnread = true)
                    else -> item
                }
            }
        }
        return TimelinePage(items, top, bottom, startsOver = startsOver)
    }

    private fun parseModule(entryId: String, module: JsonObject): List<TimelineItem> {
        val kind = entryId.substringBeforeLast('-').replace(Regex("-\\d+$"), "")
        val children = module.arr("items").objects().mapNotNull { child ->
            val id = child.s("entryId") ?: return@mapNotNull null
            val ic = child.obj("item")?.obj("itemContent") ?: return@mapNotNull null
            parseItem(id, ic, moduleKind = kind)
        }
        val posts = children.filterIsInstance<TimelineItem.PostItem>()
        // A conversation module (reply chain) becomes one Thread; everything else stays as separate rows.
        return if (posts.size > 1 && posts.size == children.size &&
            (entryId.startsWith("home-conversation") || entryId.startsWith("conversationthread") || entryId.startsWith("profile-conversation"))
        ) {
            listOf(TimelineItem.Thread(entryId, posts.map { it.post }))
        } else children.ifEmpty { listOf(TimelineItem.Unsupported(entryId, kind)) }
    }

    private fun parseItem(entryId: String, ic: JsonObject, moduleKind: String? = null): TimelineItem? {
        val promoted = ic["promotedMetadata"].let { it != null && it !is JsonNull }
        return when (ic.s("itemType") ?: ic.s("__typename")) {
            "TimelineTweet" -> {
                val post = parsePost(ic.obj("tweet_results")?.obj("result")) ?: return null
                val social = ic.obj("socialContext")?.s("text")
                TimelineItem.PostItem(
                    entryId,
                    post.copy(promoted = post.promoted || promoted, hasHiddenReplies = post.hasHiddenReplies || ic.b("hasModeratedReplies")),
                    social,
                )
            }
            "TimelineTwitterList" -> parseList(ic.obj("list"))?.let { TimelineItem.ListItem(entryId, it, moduleKind) }
            "TimelineUser" -> parseUser(ic.obj("user_results")?.obj("result"))?.let {
                TimelineItem.UserItem(entryId, it, promoted, moduleKind)
            }
            "TimelineTrend" -> TimelineItem.Trend(
                key = entryId,
                name = ic.s("name") ?: return null,
                // Stories (AI news) carry their context line in social_context instead.
                context = ic.obj("trend_metadata")?.s("domain_context") ?: ic.obj("social_context")?.s("text"),
                postCount = ic.obj("trend_metadata")?.s("meta_description"),
                promoted = promoted || ic.obj("promoted_metadata") != null,
                query = trendQuery(ic.obj("trend_url")?.s("url") ?: ic.obj("trend_metadata")?.obj("url")?.s("url")),
                rank = ic.s("rank"),
                imageUrl = ic.obj("thumbnail_image")?.s("original_img_url") ?: ic.arr("images").objects().firstOrNull()?.s("url"),
                faces = ic.obj("social_context")?.arr("contextImageUrls")?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty(),
            )
            "TimelineNotification" -> parseNotification(entryId, ic)
            "TimelineCommunity" -> parseCommunity(ic.obj("community_results")?.obj("result"))?.let {
                TimelineItem.CommunityItem(entryId, it)
            }
            else -> TimelineItem.Unsupported(entryId, ic.s("itemType") ?: ic.s("__typename") ?: "unknown")
        }
    }

    /** The `query` of a trend link such as `twitter://search/?query=%23Foo&src=trend_click`. */
    internal fun trendQuery(url: String?): String? {
        val q = url?.substringAfter('?', "")?.split('&')?.firstOrNull { it.startsWith("query=") }?.removePrefix("query=") ?: return null
        return runCatching { URLDecoder.decode(q, "UTF-8") }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /**
     * Explore's tabs (Explore, Trending, News…) from an ExplorePage response, as (timeline id,
     * label). Each tab is an object with a `labelText`; its GenericTimelineById id is
     * `timeline.id` (its own `id` is only a slug such as "trending", used when nothing better).
     */
    fun parseExploreTabs(data: JsonElement?): List<Pair<String, String>> {
        // label -> (id, is it a real timeline id)
        val out = LinkedHashMap<String, Pair<String, Boolean>>()
        fun walk(e: JsonElement?) {
            when (e) {
                is JsonObject -> {
                    val label = e.s("labelText") ?: e.s("label_text")
                    if (label != null) {
                        val real = e.obj("timeline")?.s("id") ?: e.s("timelineId")
                        val id = real ?: e.s("id")
                        val known = out[label]
                        if (id != null && (known == null || (!known.second && real != null))) out[label] = id to (real != null)
                    }
                    e.values.forEach(::walk)
                }
                is JsonArray -> e.forEach(::walk)
                else -> {}
            }
        }
        walk(data)
        return out.map { (label, v) -> v.first to label }
    }

    private fun parseNotification(entryId: String, ic: JsonObject): TimelineItem {
        // 2025+: template.{from_users,target_objects}; older: template.aggregateUserActionsV1.{fromUsers,targetObjects}.
        val tmpl = ic.obj("template")?.let { it.obj("aggregateUserActionsV1") ?: it }
        val users = (tmpl?.arr("from_users") ?: tmpl?.arr("fromUsers")).objects()
            .mapNotNull { parseUser(it.obj("user_results")?.obj("result")) }
        val post = (tmpl?.arr("target_objects") ?: tmpl?.arr("targetObjects")).objects()
            .firstNotNullOfOrNull { parsePost(it.obj("tweet_results")?.obj("result")) }
        return TimelineItem.Notification(
            key = entryId,
            icon = ic.obj("notification_icon")?.let { null } ?: ic.s("notification_icon"),
            text = ic.obj("rich_message")?.s("text") ?: "",
            users = users,
            post = post,
            timestamp = ic.s("timestamp_ms"),
            // Where it leads: X's own link when it has one, else the post, else the first account.
            link = ic.obj("notification_url")?.s("url")
                ?: post?.let { "https://x.com/i/status/${it.id}" }
                ?: users.firstOrNull()?.let { "https://x.com/${it.handle}" },
        )
    }

    /** The author's reply setting as X words it, or null when anyone can reply. */
    internal fun replyLimit(wrapper: JsonObject, legacy: JsonObject, author: String): String? {
        val control = legacy.obj("conversation_control")
        val owner = control?.obj("conversation_owner_results")?.obj("result")?.obj("core")?.s("screen_name") ?: author
        val prompt = wrapper.obj("limitedActionResults")?.arr("limited_actions").objects()
            .firstOrNull { it.s("action") == "Reply" }?.obj("prompt")?.obj("subtext")?.s("text")
        return when (control?.s("policy")) {
            null -> prompt
            "ByInvitation" -> "Only accounts @$owner mentioned can reply."
            "Community" -> "Only accounts @$owner follows or mentioned can reply."
            "Verified" -> "Only verified accounts can reply."
            "Subscribers" -> "Only @$owner's subscribers can reply."
            else -> prompt ?: "Only some accounts can reply."
        }
    }

    /** X lists "Reply" among the limited actions only when the account asking may not reply. */
    internal fun canReply(wrapper: JsonObject): Boolean =
        wrapper.obj("limitedActionResults")?.arr("limited_actions").objects().none { it.s("action") == "Reply" }

    fun parsePost(resultIn: JsonObject?): Post? {
        var result = resultIn ?: return null
        if (result.s("__typename") == "TweetWithVisibilityResults") result = result.obj("tweet") ?: return null
        if (result.s("__typename") in setOf("TweetTombstone", "TweetUnavailable")) return null
        val legacy = result.obj("legacy") ?: return null
        val author = parseUser(result.obj("core")?.obj("user_results")?.obj("result")) ?: return null

        val repostOf = legacy.obj("retweeted_status_result")?.obj("result")?.let(::parsePost)
        val noteText = result.obj("note_tweet")?.obj("note_tweet_results")?.obj("result")?.s("text")
        val media = (legacy.obj("extended_entities") ?: legacy.obj("entities"))?.arr("media").objects().map(::parseMedia)
        val text = expandText(noteText ?: legacy.s("full_text") ?: "", legacy, noteText != null)
        val styles = noteText?.let { raw ->
            val tags = result.obj("note_tweet")?.obj("note_tweet_results")?.obj("result")?.obj("richtext")?.arr("richtext_tags").objects()
            mapStyles(raw, text, tags.mapNotNull { t ->
                val types = t.arr("richtext_types")?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
                val from = t.s("from_index")?.toIntOrNull() ?: return@mapNotNull null
                val to = t.s("to_index")?.toIntOrNull() ?: return@mapNotNull null
                TextStyleSpan(from, to, bold = "Bold" in types, italic = "Italic" in types).takeIf { it.bold || it.italic }
            })
        }.orEmpty()

        return Post(
            id = result.s("rest_id") ?: legacy.s("id_str") ?: return null,
            author = author,
            text = text,
            createdAt = legacy.s("created_at") ?: "",
            replyCount = legacy.l("reply_count"),
            repostCount = legacy.l("retweet_count"),
            likeCount = legacy.l("favorite_count"),
            quoteCount = legacy.l("quote_count"),
            bookmarkCount = legacy.l("bookmark_count"),
            viewCount = result.obj("views")?.s("count")?.toLongOrNull(),
            liked = legacy.b("favorited"),
            reposted = legacy.b("retweeted"),
            bookmarked = legacy.b("bookmarked"),
            media = media,
            quoted = result.obj("quoted_status_result")?.obj("result")?.let(::parsePost),
            repostOf = repostOf,
            poll = parsePoll(result.obj("card")),
            card = parseCard(result.obj("card")),
            spaceId = spaceIdOf(result.obj("card")),
            inReplyToHandle = legacy.s("in_reply_to_screen_name"),
            inReplyToId = legacy.s("in_reply_to_status_id_str"),
            replyLimit = replyLimit(resultIn, legacy, author.handle),
            canReply = canReply(resultIn),
            replyControl = com.grabsterstudios.materialx.model.ReplyControl.fromWire(legacy.obj("conversation_control")?.s("policy")),
            conversationId = legacy.s("conversation_id_str"),
            styles = styles,
            communityNote = result.obj("birdwatch_pivot")?.obj("subtitle")?.s("text"),
            communityNoteLinks = result.obj("birdwatch_pivot")?.obj("subtitle")?.let(::noteLinks).orEmpty(),
            communityNoteUrl = result.obj("birdwatch_pivot")?.let { bw -> noteUrl(bw.s("destinationUrl"), bw.obj("note")?.s("rest_id")) },
            isEdited = (result.obj("edit_control")?.arr("edit_tweet_ids")?.size ?: 1) > 1,
            editableUntilMs = editableUntil(result),
            lang = legacy.s("lang"),
            sensitive = legacy.b("possibly_sensitive"),
            translatable = (result["is_translatable"] as? JsonPrimitive)?.booleanOrNull,
            translation = result.obj("grok_translated_post_with_availability")?.takeIf { it.b("is_available") }?.obj("data")?.let { d ->
                d.s("translation")?.takeIf { it.isNotBlank() }?.let {
                    Translation(it, d.s("source_language") ?: legacy.s("lang"), d.s("localized_source_language"), by = "Grok")
                }
            },
        )
    }

    /** Until when X takes an edit of this post: only its newest version, while edits are left. */
    private fun editableUntil(result: JsonObject): Long? {
        val control = result.obj("edit_control") ?: return null
        val e = control.obj("edit_control_initial") ?: control
        if (!e.b("is_edit_eligible") || e.l("edits_remaining") <= 0) return null
        val newest = (e.arr("edit_tweet_ids")?.lastOrNull() as? JsonPrimitive)?.content
        if (newest != null && newest != result.s("rest_id")) return null
        return e.l("editable_until_msecs").takeIf { it > 0 }
    }

    /** X's feedback actions for this timeline (`responseObjects.feedbackActions`), by key. */
    private fun feedbackActions(timeline: JsonObject): Map<String, FeedbackAction> =
        timeline.obj("responseObjects")?.arr("feedbackActions").objects().mapNotNull { kv ->
            val key = kv.s("key") ?: return@mapNotNull null
            val v = kv.obj("value") ?: return@mapNotNull null
            key to FeedbackAction(
                type = v.s("feedbackType") ?: return@mapNotNull null,
                prompt = v.s("prompt") ?: "",
                confirmation = v.s("confirmation"),
                encoded = v.s("encodedFeedbackRequest"),
                url = v.s("feedbackUrl"),
                metadata = v.s("feedbackMetadata"),
                hasUndo = v.b("hasUndoAction"),
            )
        }.toMap()

    /** The entry's "Not interested in this post" action, if X offers one. */
    internal fun notInterested(content: JsonObject, actions: Map<String, FeedbackAction>): FeedbackAction? {
        val keys = content.obj("feedbackInfo")?.arr("feedbackKeys")?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
        val offered = keys.mapNotNull { actions[it] }
        return offered.firstOrNull { it.prompt.contains("not interested", ignoreCase = true) }
            ?: offered.firstOrNull { it.type in NOT_INTERESTED_TYPES }
    }
    private val NOT_INTERESTED_TYPES = setOf("SeeFewer", "DontLike", "NotRelevant")

    /** A List result (`TimelineTwitterList` items, ListByRestId, CreateList…). */
    fun parseList(result: JsonObject?): XList? {
        val r = result ?: return null
        if (r.s("__typename").let { it != null && it != "List" }) return null
        fun banner(k: String) = r.obj(k)?.obj("media_info")?.s("original_img_url")
        return XList(
            id = r.s("id_str") ?: r.s("rest_id") ?: return null,
            name = r.s("name") ?: return null,
            description = r.s("description")?.takeIf { it.isNotBlank() },
            memberCount = r.l("member_count"),
            subscriberCount = r.l("subscriber_count"),
            owner = parseUser(r.obj("user_results")?.obj("result")),
            isPrivate = r.s("mode").equals("Private", ignoreCase = true),
            bannerUrl = banner("custom_banner_media") ?: banner("default_banner_media"),
            pinned = r.b("pinning"),
            following = r.b("following"),
            isMember = r.b("is_member"),
            facepile = r.arr("facepile_urls")?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty(),
        )
    }

    /** X's pinned timelines (PinnedTimelines): only lists are kept, in X's order. */
    fun parsePinnedLists(data: JsonObject): List<XList> =
        data.obj("pinned_timelines")?.arr("pinned_timelines").objects()
            .filter { it.s("__typename") == "ListPinnedTimeline" }
            .mapNotNull { parseList(it.obj("list"))?.copy(pinned = true) }

    /** Bookmark folders (BookmarkFoldersSlice). */
    fun parseBookmarkFolders(data: JsonObject): List<BookmarkFolder> =
        data.obj("viewer")?.obj("user_results")?.obj("result")?.obj("bookmark_collections_slice")?.arr("items").objects().mapNotNull { f ->
            BookmarkFolder(
                id = f.s("id") ?: return@mapNotNull null,
                name = f.s("name") ?: return@mapNotNull null,
                thumbnailUrl = f.obj("media")?.obj("media_info")?.s("original_img_url"),
            )
        }

    /** Replaces t.co links with their display URLs and drops trailing media links. */
    private fun expandText(raw: String, legacy: JsonObject, isNote: Boolean): String {
        var text = raw
        val range = legacy.arr("display_text_range")
        if (!isNote && range != null && range.size == 2) {
            val start = (range[0] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0
            val end = (range[1] as? JsonPrimitive)?.content?.toIntOrNull() ?: text.length
            // Indices are in code points.
            val cps = text.codePoints().toArray()
            if (end <= cps.size && start <= end) text = String(cps, start, end - start)
        }
        legacy.obj("entities")?.arr("urls").objects().forEach { u ->
            val short = u.s("url") ?: return@forEach
            text = text.replace(short, u.s("expanded_url") ?: u.s("display_url") ?: short)
        }
        legacy.obj("entities")?.arr("media").objects().forEach { m -> m.s("url")?.let { text = text.replace(it, "") } }
        return text.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").trim()
    }

    internal fun parseMedia(m: JsonObject): Media {
        val type = when (m.s("type")) { "video" -> MediaType.Video; "animated_gif" -> MediaType.Gif; else -> MediaType.Photo }
        val base = m.s("media_url_https") ?: ""
        val info = m.obj("original_info")
        val video = m.obj("video_info")
        val all = video?.arr("variants").objects()
        val mp4s = all.filter { it.s("content_type") == "video/mp4" }
            .mapNotNull { v -> v.s("url")?.let { VideoVariant.of(it, v.l("bitrate")) } }
            .sortedBy { it.bitrate }
        val hls = all.firstOrNull { it.s("content_type")?.contains("mpegurl", ignoreCase = true) == true }?.s("url")
        val best = mp4s.lastOrNull()?.url ?: all.firstOrNull()?.s("url")
        return Media(
            type = type,
            url = if (type == MediaType.Photo) "$base?name=orig" else base,
            previewUrl = "$base?name=small",
            width = info?.l("width")?.toInt() ?: 0,
            height = info?.l("height")?.toInt() ?: 0,
            altText = m.s("ext_alt_text"),
            videoUrl = best,
            durationMs = video?.l("duration_millis")?.takeIf { it > 0 },
            hlsUrl = hls,
            variants = mp4s,
            id = m.s("id_str"),
        )
    }

    /**
     * Users come in two shapes: the 2025+ one (`core`, `avatar`, `banner`, `profile_bio`,
     * `relationship_counts`, `tweet_counts`, `website`, no `legacy`) and the older `legacy` one.
     * New fields win; legacy is the fallback.
     */
    fun parseUser(resultIn: JsonObject?): User? {
        val r = resultIn ?: return null
        if (r.s("__typename") == "UserUnavailable") return null
        val legacy = r.obj("legacy") ?: JsonObject(emptyMap())
        val core = r.obj("core")
        val rel = r.obj("relationship_perspectives")
        val counts = r.obj("relationship_counts")
        val bio = r.obj("profile_bio")
        val verifiedType = r.obj("verification")?.s("verified_type") ?: legacy.s("verified_type")
        val bioUrls = (bio?.obj("entities") ?: legacy.obj("entities"))?.obj("description")?.arr("urls").objects()
        val siteUrl = ((bio?.obj("entities") ?: legacy.obj("entities"))?.obj("url")?.arr("urls").objects()).firstOrNull()
        return User(
            id = r.s("rest_id") ?: return null,
            handle = core?.s("screen_name") ?: legacy.s("screen_name") ?: return null,
            name = core?.s("name") ?: legacy.s("name") ?: "",
            avatarUrl = (r.obj("avatar")?.s("image_url") ?: legacy.s("profile_image_url_https"))
                ?.replace("_normal.", "_400x400."),
            // X sends an empty image_url when there is no banner.
            bannerUrl = (r.obj("banner")?.s("image_url") ?: legacy.s("profile_banner_url"))?.takeIf { it.isNotBlank() },
            bio = (bio?.s("description") ?: legacy.s("description"))?.let { d ->
                bioUrls.fold(d) { acc, u -> u.s("url")?.let { short -> acc.replace(short, u.s("expanded_url") ?: short) } ?: acc }
            },
            location = r.obj("location")?.s("location") ?: legacy.s("location"),
            url = siteUrl?.s("expanded_url"),
            followersCount = counts?.l("followers") ?: legacy.l("followers_count"),
            followingCount = counts?.l("following") ?: legacy.l("friends_count"),
            postsCount = r.obj("tweet_counts")?.l("tweets") ?: legacy.l("statuses_count"),
            verification = when {
                verifiedType == "Business" -> Verification.Business
                verifiedType == "Government" -> Verification.Government
                r.b("is_blue_verified") -> Verification.Blue
                else -> Verification.None
            },
            isProtected = r.obj("privacy")?.b("protected") ?: legacy.b("protected"),
            following = rel?.b("following") ?: legacy.b("following"),
            followedBy = rel?.b("followed_by") ?: legacy.b("followed_by"),
            createdAt = core?.s("created_at") ?: legacy.s("created_at"),
            affiliateBadgeUrl = r.obj("affiliates_highlighted_label")?.obj("label")?.obj("badge")?.s("url"),
            pinnedIds = (r.obj("pinned_items")?.arr("tweet_ids_str") ?: legacy.arr("pinned_tweet_ids_str"))
                ?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty(),
            canHighlight = r.obj("highlights_info")?.b("can_highlight_tweets") ?: false,
            highlightsCount = r.obj("highlights_info")?.l("highlighted_tweets") ?: 0,
        )
    }

    private fun bindingValues(card: JsonObject?): Map<String, JsonObject> {
        val values = card?.obj("legacy")?.arr("binding_values") ?: return emptyMap()
        return values.objects().mapNotNull { kv -> kv.s("key")?.let { k -> kv.obj("value")?.let { k to it } } }.toMap()
    }

    private fun parsePoll(card: JsonObject?): Poll? {
        val name = card?.obj("legacy")?.s("name") ?: return null
        if (!name.startsWith("poll")) return null
        val bv = bindingValues(card)
        val options = (1..4).mapNotNull { i ->
            val label = bv["choice${i}_label"]?.s("string_value") ?: return@mapNotNull null
            PollOption(label, bv["choice${i}_count"]?.s("string_value")?.toLongOrNull() ?: 0)
        }
        return Poll(
            options = options,
            endsAt = bv["end_datetime_utc"]?.s("string_value"),
            closed = bv["counts_are_final"]?.b("boolean_value") ?: false,
            totalVotes = options.sumOf { it.votes },
        )
    }

    private val SPACE_URL = Regex("""(?:x|twitter)\.com/i/spaces/(\w+)""")

    /** The Space a card shares (`…:audiospace`, binding `id`), or a card linking to one (D72). */
    internal fun spaceIdOf(card: JsonObject?): String? {
        val name = card?.obj("legacy")?.s("name") ?: return null
        val bv = bindingValues(card)
        if (name.endsWith("audiospace")) return bv["id"]?.s("string_value") ?: bv["card_url"]?.s("string_value")?.let { SPACE_URL.find(it)?.groupValues?.get(1) }
        return bv["card_url"]?.s("string_value")?.let { SPACE_URL.find(it)?.groupValues?.get(1) }
    }

    private fun parseCard(card: JsonObject?): LinkCard? {
        val name = card?.obj("legacy")?.s("name") ?: return null
        if (name.startsWith("poll") || name.endsWith("audiospace")) return null
        val bv = bindingValues(card)
        val image = listOf("summary_photo_image_large", "photo_image_full_size_large", "thumbnail_image_large", "summary_photo_image")
            .firstNotNullOfOrNull { bv[it]?.obj("image_value")?.s("url") }
        return LinkCard(
            url = bv["card_url"]?.s("string_value") ?: card.obj("legacy")?.s("url") ?: return null,
            title = bv["title"]?.s("string_value"),
            description = bv["description"]?.s("string_value"),
            domain = bv["vanity_url"]?.s("string_value") ?: bv["domain"]?.s("string_value"),
            imageUrl = image,
            large = name.contains("large", ignoreCase = true),
        )
    }

    /** A `Community` result (TimelineCommunity items, CommunityByRestId). Unavailable ones give null. */
    fun parseCommunity(result: JsonObject?): Community? {
        if (result == null || result.s("__typename").let { it != null && it != "Community" }) return null
        val id = result.s("rest_id") ?: result.s("id_str") ?: return null
        fun banner(k: String) = result.obj(k)?.obj("media_info")?.s("original_img_url")
        return Community(
            id = id,
            name = result.s("name") ?: return null,
            description = result.s("description")?.takeIf { it.isNotBlank() },
            memberCount = result.l("member_count"),
            isMember = result.b("is_member") || result.s("role").let { it != null && it != "NonMember" },
            role = result.s("role"),
            joinPolicy = result.s("join_policy"),
            bannerUrl = banner("custom_banner_media") ?: banner("default_banner_media"),
            facepile = (result["members_facepile_results"] as? JsonArray).objects().mapNotNull { r ->
                val u = r.obj("result") ?: r
                u.obj("avatar")?.s("image_url") ?: u.obj("legacy")?.s("profile_image_url_https")
            }.take(5),
            rules = result.arr("rules").objects().mapNotNull { r ->
                r.s("name")?.let { CommunityRule(it, r.s("description")?.takeIf(String::isNotBlank)) }
            },
            topic = result.obj("primary_community_topic")?.s("topic_name"),
            createdAtMs = result.l("created_at").takeIf { it > 0 },
        )
    }

    /** The object holding `instructions` (and `responseObjects`), wherever the endpoint nests it. */
    private fun findTimeline(el: JsonElement?, depth: Int = 0): JsonObject? {
        if (el !is JsonObject || depth > 8) return null
        if (el["instructions"] is JsonArray) return el
        for (v in el.values) findTimeline(v, depth + 1)?.let { return it }
        return null
    }

    /**
     * Suggestions from `1.1/search/typeahead.json`, what x.com's composer asks while you type an
     * @mention or a #hashtag: `users` (legacy user objects) and `topics` / `hashtags` (their text).
     */
    fun parseTypeahead(root: JsonObject, anyTopic: Boolean = false): Typeahead {
        val users = root.arr("users").objects().mapNotNull { u ->
            User(
                id = u.s("id_str") ?: u.s("id") ?: return@mapNotNull null,
                handle = u.s("screen_name") ?: return@mapNotNull null,
                name = u.s("name") ?: "",
                avatarUrl = u.s("profile_image_url_https")?.replace("_normal.", "_400x400."),
                verification = when {
                    u.s("ext_verified_type") == "Business" || u.s("verified_type") == "Business" -> Verification.Business
                    u.s("ext_verified_type") == "Government" || u.s("verified_type") == "Government" -> Verification.Government
                    u.b("ext_is_blue_verified") || u.b("is_blue_verified") || u.b("verified") -> Verification.Blue
                    else -> Verification.None
                },
            )
        }
        val tags = (root.arr("hashtags").objects().mapNotNull { it.s("hashtag") } +
            root.arr("topics").objects().mapNotNull { it.s("topic") })
            .map { it.trim() }.filter { (anyTopic || it.startsWith("#")) && it.length > 1 }
            .distinctBy { it.lowercase() }
        return Typeahead(users, tags)
    }

    /**
     * X's scheduled posts (`FetchScheduledTweets`: `viewer.scheduled_tweet_list`), soonest first.
     * `execute_at` comes in seconds or milliseconds depending on the client version; both are read.
     */
    fun parseScheduled(data: JsonObject): List<ScheduledTweet> =
        data.obj("viewer")?.arr("scheduled_tweet_list").objects().mapNotNull { t ->
            val id = t.s("rest_id") ?: return@mapNotNull null
            val at = t.obj("scheduling_info")?.l("execute_at") ?: 0L
            val req = t.obj("tweet_create_request")
            val urls = t.arr("media_entities").objects().mapNotNull { m ->
                val info = m.obj("media_info")
                info?.s("original_img_url") ?: info?.obj("preview_image")?.s("original_img_url") ?: m.s("media_url_https")
            }
            ScheduledTweet(
                id = id,
                executeAt = if (at in 1 until 100_000_000_000L) at * 1000 else at,
                text = req?.s("status").orEmpty(),
                mediaIds = req?.arr("media_ids")?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty(),
                mediaUrls = urls,
            )
        }.sortedBy { it.executeAt }

    // --- tiny JSON helpers -------------------------------------------------
    private fun JsonObject.obj(k: String) = this[k] as? JsonObject
    private fun JsonObject.arr(k: String) = this[k] as? JsonArray
    private fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
    private fun JsonObject.l(k: String) = (this[k] as? JsonPrimitive)?.longOrNull ?: s(k)?.toLongOrNull() ?: 0L
    private fun JsonObject.b(k: String) = (this[k] as? JsonPrimitive)?.booleanOrNull ?: false
    private fun JsonArray?.objects(): List<JsonObject> = this?.filterIsInstance<JsonObject>() ?: emptyList()

    /**
     * A note's links: `subtitle.entities` with a `ref.url`, over `subtitle.text` (which shows each
     * one shortened). Ranges that don't fit the text are dropped.
     */
    internal fun noteLinks(subtitle: JsonObject): List<TextLink> {
        val text = subtitle.s("text") ?: return emptyList()
        return subtitle.arr("entities").objects().mapNotNull { e ->
            val url = e.obj("ref")?.s("url")?.takeIf { it.startsWith("http") } ?: return@mapNotNull null
            val from = e.l("fromIndex").toInt(); val to = e.l("toIndex").toInt()
            if (from < 0 || to <= from || to > text.length) null else TextLink(from, to, url)
        }.sortedBy { it.start }
    }

    /** A Community Note's x.com page: X's own link (twitter.com rewritten), else built from its id. */
    internal fun noteUrl(destination: String?, id: String?): String? =
        destination?.takeIf { it.startsWith("http") }
            ?.replace(Regex("""^https://(?:mobile\.)?twitter\.com/"""), "https://x.com/")
            ?: id?.takeIf { it.isNotBlank() }?.let { "https://x.com/i/birdwatch/n/$it" }

    /**
     * Re-anchors formatting ranges from X's raw note text onto the expanded text shown (t.co links
     * swapped for real ones move later text). Each styled run is found again in order; a run that
     * can't be found is dropped rather than styling the wrong words.
     */
    internal fun mapStyles(raw: String, shown: String, spans: List<TextStyleSpan>): List<TextStyleSpan> {
        var from = 0
        return spans.sortedBy { it.start }.mapNotNull { s ->
            if (s.start < 0 || s.end > raw.length || s.start >= s.end) return@mapNotNull null
            val run = raw.substring(s.start, s.end).replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            val at = shown.indexOf(run, from).takeIf { it >= 0 } ?: return@mapNotNull null
            from = at + run.length
            s.copy(start = at, end = at + run.length)
        }
    }
}

/** What the composer can suggest for the @mention or #hashtag being typed. */
data class Typeahead(val users: List<User>, val hashtags: List<String>)
