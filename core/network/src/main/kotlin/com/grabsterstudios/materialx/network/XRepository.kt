package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.Community
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.ReplyControl
import com.grabsterstudios.materialx.model.TimelineItem
import com.grabsterstudios.materialx.model.TimelinePage
import com.grabsterstudios.materialx.model.User
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.add
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.addJsonObject
import com.grabsterstudios.materialx.model.ScheduledTweet
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive

/** Typed calls on top of [XApiClient]. One function per screen need. */
class XRepository(internal val api: XApiClient) {

    enum class HomeFeed { ForYou, Following }
    enum class ReplySort(val wire: String) { Relevant("Relevance"), Recent("Recency"), Likes("Likes") }
    enum class SearchTab(val wire: String) { Top("Top"), Latest("Latest"), People("People"), Media("Media"), Lists("Lists") }
    enum class NotificationTab(val wire: String) { All("All"), Priority("Verified"), Mentions("Mentions") }

    /** What a Home request is for. x.com says so for the first two, and nothing when scrolling down. */
    enum class HomeAsk(val wire: String?) { Open("launch"), Refresh("ptr"), Older(null) }

    /** A page of [feed]. [seen]: posts you've had on screen since X was last told, so it ranks others (D86). */
    suspend fun home(feed: HomeFeed, cursor: String?, ask: HomeAsk, seen: List<String> = emptyList()): TimelinePage =
        TimelineParser.parse(api.postQuery(if (feed == HomeFeed.ForYou) "HomeTimeline" else "HomeLatestTimeline", homeVars(cursor, ask, seen)))

    /** One post on its own (no thread): a small request, used to keep a post's numbers current. */
    suspend fun post(id: String): Post? {
        val data = api.query(
            "TweetResultByRestId",
            buildJsonObject {
                put("tweetId", id)
                put("withCommunity", true)
                put("includePromotedContent", false)
                put("withVoice", false)
            },
        )
        return TimelineParser.parsePost(data["tweetResult"]?.jsonObject?.get("result")?.jsonObject)
    }

    suspend fun tweetDetail(id: String, sort: ReplySort = ReplySort.Relevant, cursor: String? = null): TimelinePage {
        val data = api.query(
            "TweetDetail",
            buildJsonObject {
                put("focalTweetId", id)
                cursor?.let { put("cursor", it) }
                put("referrer", "tweet")
                put("with_rux_injections", false)
                put("rankingMode", sort.wire)
                put("includePromotedContent", true)
                put("withCommunity", true)
                put("withQuickPromoteEligibilityTweetFields", true)
                put("withBirdwatchNotes", true)
                put("withVoice", true)
            },
            fieldToggles = mapOf("withArticleRichContentState" to true, "withArticlePlainText" to false),
        )
        return TimelineParser.parse(data)
    }

    suspend fun userByHandle(handle: String): User? {
        val data = api.query(
            "UserByScreenName",
            buildJsonObject { put("screen_name", handle); put("withGrokTranslatedBio", false) },
        )
        return TimelineParser.parseUser(data["user"]?.jsonObject?.get("result")?.jsonObject)
    }

    suspend fun userPosts(userId: String, cursor: String? = null): TimelinePage =
        userTimeline("UserTweets", userId, cursor)

    suspend fun userReplies(userId: String, cursor: String? = null) = userTimeline("UserTweetsAndReplies", userId, cursor)
    suspend fun userMedia(userId: String, cursor: String? = null) = userTimeline("UserMedia", userId, cursor)

    /** Who follows / is followed by [userId]: pages of `UserItem`s. */
    suspend fun followList(kind: FollowKind, userId: String, cursor: String? = null): TimelinePage =
        TimelineParser.parse(
            api.query(
                kind.op,
                buildJsonObject {
                    put("userId", userId)
                    put("count", 20)
                    cursor?.let { put("cursor", it) }
                    put("includePromotedContent", false)
                    put("withGrokTranslatedBio", false)
                },
            ),
        )

    enum class FollowKind(val op: String) { Followers("Followers"), Following("Following"), Verified("BlueVerifiedFollowers"),
        /** Their followers that you follow. */
        Known("FollowersYouKnow"),
    }

    private suspend fun userTimeline(op: String, userId: String, cursor: String?): TimelinePage =
        TimelineParser.parse(
            api.query(
                op,
                buildJsonObject {
                    put("userId", userId)
                    put("count", 20)
                    cursor?.let { put("cursor", it) }
                    put("includePromotedContent", true)
                    put("withQuickPromoteEligibilityTweetFields", true)
                    put("withVoice", true)
                    put("withCommunity", true)
                },
            ),
        )

    suspend fun search(query: String, tab: SearchTab = SearchTab.Top, cursor: String? = null): TimelinePage =
        TimelineParser.parse(
            api.query(
                "SearchTimeline",
                buildJsonObject {
                    put("rawQuery", query)
                    put("count", 20)
                    cursor?.let { put("cursor", it) }
                    put("querySource", "typed_query")
                    put("product", tab.wire)
                    put("withGrokTranslatedBio", false)
                },
            ),
        )

    // --- explore -----------------------------------------------------------
    /** One of Explore's tabs: [id] is a GenericTimelineById timeline id. */
    data class ExploreTab(val id: String, val label: String)

    /** Explore's tabs as x.com shows them (For you, Trending, News, Sports, Entertainment). */
    /**
     * Suggestions while writing: [query] is the token with its sigil (`@jo`, `#and`). x.com's
     * composer asks the same endpoint with `src=compose`.
     */
    suspend fun typeahead(query: String): Typeahead {
        val root = api.restGet(
            "/i/api/1.1/search/typeahead.json",
            mapOf(
                "include_ext_is_blue_verified" to "1", "include_ext_verified_type" to "1",
                "include_ext_profile_image_shape" to "1", "q" to query, "src" to "compose",
                "result_type" to if (query.startsWith("#")) "topics" else "users",
            ),
        ).jsonObject
        return TimelineParser.parseTypeahead(root)
    }

    /** What x.com's search box suggests while you type: accounts, and topics as plain text. */
    suspend fun searchSuggestions(query: String): Typeahead {
        val root = api.restGet(
            "/i/api/1.1/search/typeahead.json",
            mapOf(
                "include_ext_is_blue_verified" to "1", "include_ext_verified_type" to "1",
                "include_ext_profile_image_shape" to "1", "q" to query, "src" to "search_box",
                "result_type" to "events,users,topics,lists",
            ),
        ).jsonObject
        return TimelineParser.parseTypeahead(root, anyTopic = true)
    }

    suspend fun exploreTabs(): List<ExploreTab> {
        val data = api.query("ExplorePage", buildJsonObject {})
        return TimelineParser.parseExploreTabs(data).map { (id, label) -> ExploreTab(id, label) }
    }

    /**
     * What x.com shows beside the feed: trends and who to follow. When that call gives no trends,
     * Explore's Trending tab stands in for them.
     */
    suspend fun sidebar(cursor: String? = null): TimelinePage {
        if (cursor != null) return TimelinePage(emptyList(), null, null)
        val side = runCatching { TimelineParser.parse(api.query("ExploreSidebar", buildJsonObject {})) }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; api.note("sidebar: ${it.message}") }.getOrNull()
        val items = side?.items.orEmpty().filter { it is TimelineItem.Trend || it is TimelineItem.UserItem }
        if (items.any { it is TimelineItem.Trend }) return TimelinePage(items, null, null)
        val tabs = exploreTabs()
        val trending = tabs.firstOrNull { it.label.equals("Trending", ignoreCase = true) } ?: tabs.firstOrNull() ?: return TimelinePage(items, null, null)
        return TimelinePage(exploreTimeline(trending.id).items.filter { it is TimelineItem.Trend || it is TimelineItem.UserItem } + items, null, null)
    }

    /** One Explore tab's trends, stories and posts. */
    suspend fun exploreTimeline(timelineId: String, cursor: String? = null): TimelinePage {
        val data = api.query(
            "GenericTimelineById",
            buildJsonObject {
                put("timelineId", timelineId)
                put("count", 20)
                cursor?.let { put("cursor", it) }
                put("withQuickPromoteEligibilityTweetFields", true)
            },
        )
        return TimelineParser.parse(data)
    }

    suspend fun notifications(tab: NotificationTab = NotificationTab.All, cursor: String? = null): TimelinePage {
        val data = api.query(
            "NotificationsTimeline",
            buildJsonObject {
                put("timeline_type", tab.wire)
                put("count", 20)
                cursor?.let { put("cursor", it) }
            },
        )
        return TimelineParser.parse(data)
    }

    /**
     * Tells X you've seen notifications up to [cursor] (the timeline's top cursor), as x.com
     * does when you view them: X's unread markers and badge clear on every device.
     */
    suspend fun markNotificationsSeen(cursor: String) {
        api.restPost("/i/api/2/notifications/all/last_seen_cursor.json", mapOf("cursor" to cursor))
    }

    /** Unread counts the web client shows as badges (notifications tab and messages). */
    data class BadgeCounts(val notifications: Int, val messages: Int)

    suspend fun badgeCounts(): BadgeCounts {
        val o = api.restGet("/i/api/2/badge_count/badge_count.json", mapOf("supports_ntab_urt" to "1")).jsonObject
        fun n(k: String) = o[k]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
        return BadgeCounts(notifications = n("ntab_unread_count"), messages = n("dm_unread_count"))
    }

    suspend fun bookmarks(cursor: String? = null): TimelinePage =
        TimelineParser.parse(
            api.query(
                "Bookmarks",
                buildJsonObject {
                    put("count", 20)
                    cursor?.let { put("cursor", it) }
                    put("includePromotedContent", false)
                },
            ),
        )

    // --- communities -----------------------------------------------------
    enum class CommunityTab { Top, Latest, Media }

    /** Posts from every community the viewer is in, newest first (Communities "Home"). */
    suspend fun communitiesHome(cursor: String? = null): TimelinePage =
        TimelineParser.parse(api.query("CommunitiesMainPageTimeline", pageVars(cursor) { put("withCommunity", true) }))

    /** Communities X suggests (Communities "Explore"); [topicId] narrows to one topic. */
    suspend fun communitiesExplore(cursor: String? = null, topicId: String? = null): TimelinePage =
        TimelineParser.parse(
            api.query("CommunitiesExploreTimeline", pageVars(cursor) { put("withCommunity", true); topicId?.let { put("topicId", it) } }),
        )

    /** The communities [userId] belongs to, as community cards. */
    suspend fun communityMemberships(userId: String, cursor: String? = null): TimelinePage =
        TimelineParser.parse(
            api.query("CommunitiesMembershipsTimeline", buildJsonObject { put("userId", userId); cursor?.let { put("cursor", it) }; put("withCommunity", true) }),
        )

    suspend fun community(id: String): Community? {
        val data = api.query("CommunityByRestId", buildJsonObject { put("communityId", id) })
        return TimelineParser.parseCommunity(data["communityResults"]?.jsonObject?.get("result")?.jsonObject)
    }

    suspend fun communityPosts(id: String, tab: CommunityTab, cursor: String? = null): TimelinePage =
        TimelineParser.parse(
            if (tab == CommunityTab.Media) {
                api.query("CommunityMediaTimeline", pageVars(cursor) { put("communityId", id); put("withCommunity", true) })
            } else {
                api.query(
                    "CommunityTweetsTimeline",
                    pageVars(cursor) {
                        put("communityId", id)
                        put("displayLocation", "Community")
                        put("rankingMode", if (tab == CommunityTab.Top) "Relevance" else "Recency")
                        put("withCommunity", true)
                    },
                )
            },
        )

    /** Joins or leaves an open community. Restricted ones need a request (not supported yet). */
    suspend fun setCommunityMember(id: String, join: Boolean) {
        api.mutate(if (join) "JoinCommunity" else "LeaveCommunity", buildJsonObject { put("communityId", id) })
    }

    private inline fun pageVars(cursor: String?, extra: JsonObjectBuilder.() -> Unit) =
        buildJsonObject {
            put("count", 20)
            cursor?.let { put("cursor", it) }
            extra()
        }

    // --- actions (mutations) ---------------------------------------------
    suspend fun setLiked(post: Post, liked: Boolean) {
        val vars = buildJsonObject { put("tweet_id", post.id) }
        if (liked) unlessDone(ALREADY_LIKED) { api.mutate("FavoriteTweet", vars) } else api.mutate("UnfavoriteTweet", vars)
    }

    /** X refuses with [already] when it's done already (liked on another device): as good as done, as on x.com. */
    private suspend fun unlessDone(already: Int, write: suspend () -> Unit) {
        try { write() } catch (e: XRefusedException) { if (e.xCode != already) throw e }
    }

    suspend fun setReposted(post: Post, reposted: Boolean) {
        if (reposted) unlessDone(ALREADY_REPOSTED) { api.mutate("CreateRetweet", buildJsonObject { put("tweet_id", post.id); put("dark_request", false) }) }
        else api.mutate("DeleteRetweet", buildJsonObject { put("source_tweet_id", post.id); put("dark_request", false) })
    }

    /** Ends this session on X (the cookies stop working), as x.com's Log out does. */
    suspend fun logout() {
        api.restPost("/i/api/1.1/account/logout.json", mapOf("redirectAfterLogout" to "https://x.com/account/switch"))
    }

    suspend fun setBookmarked(post: Post, bookmarked: Boolean) {
        api.mutate(if (bookmarked) "CreateBookmark" else "DeleteBookmark", buildJsonObject { put("tweet_id", post.id) })
    }

    suspend fun setFollowing(user: User, follow: Boolean) {
        api.restPost(
            if (follow) "/i/api/1.1/friendships/create.json" else "/i/api/1.1/friendships/destroy.json",
            mapOf("user_id" to user.id, "include_profile_interstitial_type" to "1", "skip_status" to "true"),
        )
    }

    // --- writing ---------------------------------------------------------

    /**
     * Publishes a post. [replyTo] makes it a reply, [quoteUrl] a quote. [long] uses X's long-post
     * operation (Premium). Returns the new post when X echoes it back.
     */
    suspend fun createPost(
        text: String, replyTo: String? = null, quoteUrl: String? = null, mediaIds: List<String> = emptyList(), long: Boolean = false,
        styles: List<com.grabsterstudios.materialx.model.TextStyleSpan> = emptyList(),
        cardUri: String? = null,
        replyControl: ReplyControl = ReplyControl.Everyone,
        /** The post this one replaces (Premium edit); X answers with a new id. */
        editOf: String? = null,
    ): Post? {
        // Formatted posts go out as note posts, like long ones, carrying their style ranges.
        val note = long || styles.isNotEmpty()
        val vars = buildJsonObject {
            put("tweet_text", text)
            put("dark_request", false)
            putJsonObject("media") {
                putJsonArray("media_entities") { mediaIds.forEach { id -> addJsonObject { put("media_id", id); putJsonArray("tagged_users") {} } } }
                put("possibly_sensitive", false)
            }
            putJsonArray("semantic_annotation_ids") {}
            replyTo?.let { putJsonObject("reply") { put("in_reply_to_tweet_id", it); putJsonArray("exclude_reply_user_ids") {} } }
            quoteUrl?.let { put("attachment_url", it) }
            cardUri?.let { put("card_uri", it) }
            editOf?.let { putJsonObject("edit_options") { put("previous_tweet_id", it) } }
            replyControl.wire?.let { mode -> putJsonObject("conversation_control") { put("mode", mode) } }
            if (note) putJsonObject("richtext_options") {
                putJsonArray("richtext_tags") {
                    styles.forEach { s ->
                        addJsonObject {
                            put("from_index", s.start); put("to_index", s.end)
                            putJsonArray("richtext_types") { s.types.forEach { add(it) } }
                        }
                    }
                }
            }
        }
        val data = api.mutate(if (note) "CreateNoteTweet" else "CreateTweet", vars)
        val created = (data["create_tweet"] ?: data["notetweet_create"])?.jsonObject
        return TimelineParser.parsePost(created?.get("tweet_results")?.jsonObject?.get("result")?.jsonObject)
    }

    suspend fun deletePost(id: String) {
        api.mutate("DeleteTweet", buildJsonObject { put("tweet_id", id); put("dark_request", false) })
    }

    /**
     * Makes a poll card (x.com's composer does this on `caps.x.com` first) and returns its
     * `card_uri`, which then goes into [createPost]. 2–4 [choices], open for [minutes].
     */
    suspend fun createPollCard(choices: List<String>, minutes: Int): String {
        val res = api.restPostAt("https://caps.x.com", "/v2/cards/create.json", mapOf("card_data" to pollCardData(choices, minutes).toString()))
        return res.jsonObject["card_uri"]?.jsonPrimitive?.content ?: throw XApiException(500, "X didn't create the poll")
    }

    /**
     * Schedules a post on X for [atMs] (epoch ms): X publishes it then, phone or not. Returns the
     * scheduled post's id.
     */
    suspend fun scheduleTweet(text: String, mediaIds: List<String>, atMs: Long, replaces: String? = null): String {
        val vars = scheduleVars(text, mediaIds, atMs)
        // Changing one already scheduled: X's own edit keeps its id.
        if (replaces != null) {
            api.mutate("EditScheduledTweet", buildJsonObject { put("scheduled_tweet_id", replaces); vars.forEach { (k, v) -> put(k, v) } })
            return replaces
        }
        val data = api.mutate("CreateScheduledTweet", vars)
        return data["tweet"]?.jsonObject?.get("rest_id")?.jsonPrimitive?.content
            ?: throw XApiException(500, "X didn't confirm it was scheduled")
    }

    /** The account's posts scheduled on X, soonest first. */
    suspend fun scheduledTweets(): List<ScheduledTweet> =
        TimelineParser.parseScheduled(api.query("FetchScheduledTweets", buildJsonObject { put("ascending", true) }))

    suspend fun deleteScheduled(id: String) {
        api.mutate("DeleteScheduledTweet", buildJsonObject { put("scheduled_tweet_id", id) })
    }

    /** Changes who can reply to the viewer's own post [postId]. */
    suspend fun setReplyControl(postId: String, control: ReplyControl) {
        val mode = control.wire
        if (mode == null) api.mutate("ConversationControlDelete", buildJsonObject { put("tweet_id", postId) })
        else api.mutate("ConversationControlChange", buildJsonObject { put("tweet_id", postId); put("mode", mode) })
    }

    companion object {
        // X's error numbers for "you did that already".
        private const val ALREADY_LIKED = 139
        private const val ALREADY_REPOSTED = 327

        /** A Home request's variables, as x.com sends them: what you've seen goes with every one. */
        fun homeVars(cursor: String?, ask: HomeAsk, seen: List<String>): JsonObject = buildJsonObject {
            put("count", if (ask == HomeAsk.Refresh) 40 else 20)
            cursor?.let { put("cursor", it) }
            put("includePromotedContent", true)
            put("latestControlAvailable", true)
            ask.wire?.let { put("requestContext", it) }
            put("withCommunity", true)
            if (seen.isNotEmpty()) putJsonArray("seenTweetIds") { seen.forEach { add(it) } }
        }

        /** A text poll's card, as x.com's composer builds it (`poll<N>choice_text_only`). */
        fun pollCardData(choices: List<String>, minutes: Int): JsonObject = buildJsonObject {
            put("twitter:card", "poll${choices.size}choice_text_only")
            put("twitter:api:api:endpoint", "1")
            put("twitter:long:duration_minutes", minutes)
            choices.forEachIndexed { i, c -> put("twitter:string:choice${i + 1}_label", c) }
        }

        /**
         * x.com's scheduled post request (a v1.1-style `post_tweet_request`). x.com turns polls and
         * reply settings off for scheduled posts, and X refuses them ("Internal server error").
         */
        fun scheduleVars(text: String, mediaIds: List<String>, atMs: Long): JsonObject = buildJsonObject {
            putJsonObject("post_tweet_request") {
                put("auto_populate_reply_metadata", false)
                put("status", text)
                putJsonArray("exclude_reply_user_ids") {}
                putJsonArray("media_ids") { mediaIds.forEach { add(it) } }
            }
            put("execute_at", atMs / 1000)
        }
    }

    /**
     * Uploads one photo, GIF or video in 1 MB chunks and waits for X to finish processing it.
     * Returns the media id to attach to a post. [onProgress]: the share of bytes sent (0..1), then
     * null while X processes a video or GIF.
     */
    suspend fun uploadMedia(bytes: ByteArray, mime: String, onProgress: ((Float?) -> Unit)? = null): String {
        val category = when {
            mime.startsWith("video") -> "tweet_video"
            mime == "image/gif" -> "tweet_gif"
            else -> "tweet_image"
        }
        val init = api.upload(mapOf("command" to "INIT", "total_bytes" to bytes.size.toString(), "media_type" to mime, "media_category" to category))
        val id = init["media_id_string"]?.jsonPrimitive?.content ?: throw XApiException(500, "Upload didn't start")
        val chunk = 1 shl 20
        var offset = 0
        var segment = 0
        while (offset < bytes.size) {
            val end = minOf(offset + chunk, bytes.size)
            api.upload(mapOf("command" to "APPEND", "media_id" to id, "segment_index" to segment.toString()), bytes.copyOfRange(offset, end))
            offset = end; segment++
            onProgress?.invoke(offset.toFloat() / bytes.size)
        }
        var res = api.upload(mapOf("command" to "FINALIZE", "media_id" to id))
        if (res["processing_info"] != null) onProgress?.invoke(null)
        // Videos and GIFs are transcoded: poll until X says they're ready.
        repeat(60) {
            val info = res["processing_info"]?.jsonObject ?: return id
            when (info["state"]?.jsonPrimitive?.content) {
                "succeeded" -> return id
                "failed" -> throw XApiException(422, info["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content ?: "X couldn't process this media")
            }
            kotlinx.coroutines.delay(((info["check_after_secs"]?.jsonPrimitive?.content?.toLongOrNull() ?: 2L).coerceIn(1, 10)) * 1000)
            res = api.upload(mapOf("command" to "STATUS", "media_id" to id))
        }
        throw XApiException(504, "Media processing took too long")
    }

    suspend fun setAltText(mediaId: String, alt: String) {
        api.restPostJson("/i/api/1.1/media/metadata/create.json", buildJsonObject {
            put("media_id", mediaId)
            putJsonObject("alt_text") { put("text", alt) }
        })
    }

    suspend fun setMuted(user: User, muted: Boolean) {
        api.restPost(if (muted) "/i/api/1.1/mutes/users/create.json" else "/i/api/1.1/mutes/users/destroy.json", mapOf("user_id" to user.id))
    }

    /**
     * The signed-in account's profile text, as X's own settings page sends it
     * (`account/update_profile`: name, description, location, url).
     */
    suspend fun updateProfile(name: String, bio: String, location: String, url: String) {
        api.restPost(
            "/i/api/1.1/account/update_profile.json",
            mapOf("name" to name, "description" to bio, "location" to location, "url" to url),
        )
    }

    /** New avatar / banner from an uploaded image ([uploadMedia]); X's web client passes `media_id`. */
    suspend fun setAvatar(mediaId: String) {
        api.restPost("/i/api/1.1/account/update_profile_image.json", mapOf("media_id" to mediaId, "return_user" to "true"))
    }

    suspend fun setBanner(mediaId: String) {
        api.restPost("/i/api/1.1/account/update_profile_banner.json", mapOf("media_id" to mediaId, "return_user" to "true"))
    }

    suspend fun removeBanner() {
        api.restPost("/i/api/1.1/account/remove_profile_banner.json", mapOf("return_user" to "true"))
    }

    suspend fun setBlocked(user: User, blocked: Boolean) {
        api.restPost(if (blocked) "/i/api/1.1/blocks/create.json" else "/i/api/1.1/blocks/destroy.json", mapOf("user_id" to user.id))
    }

    /** The logged-in account (from the `twid` cookie: `u%3D<id>`). */
    suspend fun viewer(): User? {
        val data: JsonObject = api.query("Viewer", buildJsonObject { put("withCommunitiesMemberships", true) })
        return TimelineParser.parseUser(
            data["viewer"]?.jsonObject?.get("user_results")?.jsonObject?.get("result")?.jsonObject,
        )
    }
}
