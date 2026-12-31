package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.TimelinePage
import com.grabsterstudios.materialx.model.User
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/*
 * Your posts and profiles (Phase 12): pin, highlight, the Reposts and Highlights tabs, and who you
 * know among someone's followers. Variables as x.com sends them (x-api-endpoints.md, "Phase 12").
 */

suspend fun XRepository.setPinnedPost(id: String, on: Boolean) {
    api.mutate(if (on) "PinTweet" else "UnpinTweet", buildJsonObject { put("tweet_id", id) })
}

suspend fun XRepository.setHighlighted(id: String, on: Boolean) {
    api.mutate(if (on) "CreateHighlight" else "DeleteHighlight", buildJsonObject { put("tweet_id", id) })
}

suspend fun XRepository.userReposts(userId: String, cursor: String? = null): TimelinePage =
    TimelineParser.parse(api.query("UserRepostsTimeline", ProfileWire.timeline(userId, cursor)))

suspend fun XRepository.userHighlights(userId: String, cursor: String? = null): TimelinePage =
    TimelineParser.parse(api.query("UserHighlightsTweets", ProfileWire.timeline(userId, cursor) { put("sortByMostLiked", false) }))

/** Posts you liked, newest first. X shows them only for the signed-in account. */
suspend fun XRepository.likedPosts(userId: String, cursor: String? = null): TimelinePage =
    TimelineParser.parse(api.query("Likes", ProfileWire.likes(userId, cursor)))

/** A few of the people you follow who follow someone, and how many there are. */
data class KnownFollowers(val users: List<User>, val total: Int)

suspend fun XRepository.knownFollowers(userId: String): KnownFollowers =
    ProfileWire.parseKnown(
        api.restGet(
            "/i/api/1.1/friends/following/list.json",
            mapOf("user_id" to userId, "count" to "3", "cursor" to "-1", "with_total_count" to "true", "skip_status" to "1"),
        ).jsonObject,
    )

internal object ProfileWire {
    fun likes(userId: String, cursor: String?) = buildJsonObject {
        put("userId", userId)
        put("count", 20)
        cursor?.let { put("cursor", it) }
        put("includePromotedContent", false)
        put("withClientEventToken", false)
        put("withBirdwatchNotes", false)
        put("withVoice", true)
    }

    fun timeline(userId: String, cursor: String?, extra: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit = {}) = buildJsonObject {
        put("userId", userId)
        put("count", 20)
        cursor?.let { put("cursor", it) }
        put("includePromotedContent", true)
        put("withVoice", true)
        extra()
    }

    /** The 1.1 answer: plain users (`id_str`, `screen_name`…), not the GraphQL shape. */
    fun parseKnown(o: JsonObject): KnownFollowers {
        val users = (o["users"] as? JsonArray).orEmpty().mapNotNull { e ->
            val u = e as? JsonObject ?: return@mapNotNull null
            fun s(k: String) = (u[k] as? JsonPrimitive)?.contentOrNull
            User(
                id = s("id_str") ?: return@mapNotNull null,
                handle = s("screen_name") ?: return@mapNotNull null,
                name = s("name").orEmpty(),
                avatarUrl = s("profile_image_url_https")?.replace("_normal.", "_400x400."),
                isProtected = (u["protected"] as? JsonPrimitive)?.booleanOrNull ?: false,
                following = true,
            )
        }
        val total = (o["total_count"] as? JsonPrimitive)?.longOrNull?.toInt() ?: users.size
        return KnownFollowers(users, maxOf(total, users.size))
    }
}
