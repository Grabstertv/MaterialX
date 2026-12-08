package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.Community
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.TimelinePage
import com.grabsterstudios.materialx.model.User
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Typed calls on top of [XApiClient]. One function per screen need. */
class XRepository(private val api: XApiClient) {

    enum class HomeFeed { ForYou, Following }
    enum class ReplySort(val wire: String) { Relevant("Relevance"), Recent("Recency"), Likes("Likes") }
    enum class SearchTab(val wire: String) { Top("Top"), Latest("Latest"), People("People"), Media("Media"), Lists("Lists") }
    enum class NotificationTab(val wire: String) { All("All"), Priority("Verified"), Mentions("Mentions") }

    suspend fun home(feed: HomeFeed, cursor: String? = null, seen: List<String> = emptyList()): TimelinePage {
        val op = if (feed == HomeFeed.ForYou) "HomeTimeline" else "HomeLatestTimeline"
        val vars = buildJsonObject {
            put("count", 20)
            cursor?.let { put("cursor", it) }
            put("includePromotedContent", true)
            put("latestControlAvailable", true)
            put("requestContext", if (cursor == null) "launch" else "ptr")
            put("withCommunity", true)
            if (seen.isNotEmpty()) put("seenTweetIds", kotlinx.serialization.json.JsonArray(seen.map { kotlinx.serialization.json.JsonPrimitive(it) }))
        }
        return TimelineParser.parse(api.postQuery(op, vars))
    }

    suspend fun tweetDetail(id: String, sort: ReplySort = ReplySort.Relevant, cursor: String? = null): TimelinePage =
        TimelineParser.parse(
            api.query(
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
            ),
        )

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

    suspend fun notifications(tab: NotificationTab = NotificationTab.All, cursor: String? = null): TimelinePage =
        TimelineParser.parse(
            api.query(
                "NotificationsTimeline",
                buildJsonObject {
                    put("timeline_type", tab.wire)
                    put("count", 20)
                    cursor?.let { put("cursor", it) }
                },
            ),
        )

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

    private inline fun pageVars(cursor: String?, extra: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit) =
        buildJsonObject {
            put("count", 20)
            cursor?.let { put("cursor", it) }
            extra()
        }

    // --- actions (mutations) ---------------------------------------------
    suspend fun setLiked(post: Post, liked: Boolean) {
        api.mutate(if (liked) "FavoriteTweet" else "UnfavoriteTweet", buildJsonObject { put("tweet_id", post.id) })
    }

    suspend fun setReposted(post: Post, reposted: Boolean) {
        if (reposted) api.mutate("CreateRetweet", buildJsonObject { put("tweet_id", post.id); put("dark_request", false) })
        else api.mutate("DeleteRetweet", buildJsonObject { put("source_tweet_id", post.id); put("dark_request", false) })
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

    /** The logged-in account (from the `twid` cookie: `u%3D<id>`). */
    suspend fun viewer(): User? {
        val data: JsonObject = api.query("Viewer", buildJsonObject { put("withCommunitiesMemberships", true) })
        return TimelineParser.parseUser(
            data["viewer"]?.jsonObject?.get("user_results")?.jsonObject?.get("result")?.jsonObject,
        )
    }
}
