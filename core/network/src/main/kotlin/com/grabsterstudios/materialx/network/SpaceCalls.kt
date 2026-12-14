package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.Space
import com.grabsterstudios.materialx.model.SpaceParticipant
import com.grabsterstudios.materialx.model.SpaceState
import com.grabsterstudios.materialx.model.SpaceStream
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.model.Verification
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/*
 * Spaces (D72): a Space's details (AudioSpaceById) and its audio (live_video_stream/status), as
 * x.com asks for them (docs/research/x-api-endpoints.md, "Phase 10 wire shapes").
 */

/** A Space with its hosts, speakers and listeners. Null when X doesn't know it. */
suspend fun XRepository.space(id: String): Space? =
    SpaceParser.space(
        api.query(
            "AudioSpaceById",
            buildJsonObject {
                put("id", id); put("isMetatagsQuery", false); put("withReplays", true); put("withListeners", true)
            },
        ),
    )

/** The playlist for a Space's [mediaKey]: live while it runs, the replay after. */
suspend fun XRepository.spaceStream(mediaKey: String): SpaceStream? =
    SpaceParser.stream(
        api.restGet(
            "/i/api/1.1/live_video_stream/status/$mediaKey",
            mapOf("client" to "web", "use_syndication_guest_id" to "false", "cookie_set_host" to "x.com"),
        ),
    )

/** Live Spaces from people you follow (x.com's Spaces bar: `fleetline?only_spaces=true`), as ids. */
suspend fun XRepository.followedLiveSpaceIds(): List<String> =
    SpaceParser.fleetlineIds(api.restGet("/i/api/fleets/v1/fleetline", mapOf("only_spaces" to "true")))

/**
 * Spaces matching [query], as ids. x.com's own Spaces search (`AudioSpaceSearch`, filter `Top`
 * or `Live`) answers 404 now (2026-12-14), so it falls back to posts sharing a Space
 * (`<query> filter:spaces`, Latest for live ones), read from their Space cards.
 */
suspend fun XRepository.searchSpaceIds(query: String, filter: String = "Top"): List<String> =
    runCatching { SpaceParser.searchIds(api.query("AudioSpaceSearch", buildJsonObject { put("query", query); put("filter", filter) })) }
        .getOrNull()?.takeIf { it.isNotEmpty() }
        ?: search("$query filter:spaces", if (filter == "Live") XRepository.SearchTab.Latest else XRepository.SearchTab.Top).items
            .flatMap { item ->
                when (item) {
                    is com.grabsterstudios.materialx.model.TimelineItem.PostItem -> listOf(item.post)
                    is com.grabsterstudios.materialx.model.TimelineItem.Thread -> item.posts
                    else -> emptyList()
                }
            }
            .mapNotNull { p -> (p.repostOf ?: p).let { it.spaceId ?: it.quoted?.spaceId } }
            .distinct()

/** Pure parsing, unit-tested against captured shapes. */
object SpaceParser {
    fun space(data: JsonObject): Space? {
        val audio = data.obj("audioSpace") ?: data.obj("data")?.obj("audioSpace") ?: return null
        val meta = audio.obj("metadata") ?: return null
        val id = meta.s("rest_id") ?: return null
        val people = audio.obj("participants")
        val admins = people?.arr("admins").objects()
        val creatorId = meta.obj("creator_results")?.obj("result")?.s("rest_id")
        val host = TimelineParser.parseUser(meta.obj("creator_results")?.obj("result"))
        val participants = buildList {
            admins.forEachIndexed { i, p ->
                participant(p)?.let { u ->
                    val isHost = u.id == creatorId || (creatorId == null && i == 0)
                    add(SpaceParticipant(u, if (isHost) SpaceParticipant.Role.Host else SpaceParticipant.Role.Cohost, muted(p)))
                }
            }
            people?.arr("speakers").objects().forEach { p -> participant(p)?.let { add(SpaceParticipant(it, SpaceParticipant.Role.Speaker, muted(p))) } }
            people?.arr("listeners").objects().forEach { p -> participant(p)?.let { add(SpaceParticipant(it, SpaceParticipant.Role.Listener)) } }
        }.distinctBy { it.user.id }
        return Space(
            id = id,
            title = meta.s("title")?.takeIf { it.isNotBlank() } ?: host?.let { "${it.name}'s Space" } ?: "Space",
            state = when (meta.s("state")) {
                "Running" -> SpaceState.Live
                "NotStarted", "PrePublished" -> SpaceState.Scheduled
                "Ended", "TimedOut" -> SpaceState.Ended
                "Canceled" -> SpaceState.Canceled
                else -> SpaceState.Unknown
            },
            host = host ?: participants.firstOrNull { it.role == SpaceParticipant.Role.Host }?.user,
            participants = participants,
            listenerCount = meta.l("total_live_listeners").takeIf { it > 0 } ?: people?.l("total") ?: 0,
            totalParticipated = meta.l("total_participated"),
            replayViews = meta.l("total_replay_watched"),
            mediaKey = meta.s("media_key"),
            replayAvailable = meta.b("is_space_available_for_replay"),
            scheduledStartMs = meta.l("scheduled_start").takeIf { it > 0 },
            startedAtMs = meta.l("started_at").takeIf { it > 0 },
            endedAtMs = meta.s("ended_at")?.toLongOrNull()?.takeIf { it > 0 },
        )
    }

    /** One participant: the user result when X sends it, else the periscope fields. */
    private fun participant(p: JsonObject): User? {
        TimelineParser.parseUser(p.obj("user_results")?.obj("result"))?.let { return it }
        val id = p.obj("user_results")?.s("rest_id") ?: p.s("twitter_user_id") ?: p.s("periscope_user_id") ?: return null
        val handle = p.s("twitter_screen_name") ?: return null
        return User(
            id = id, handle = handle, name = p.s("display_name") ?: handle,
            avatarUrl = p.s("avatar_url")?.replace("_normal.", "_400x400."),
            verification = if (p.b("is_verified")) Verification.Blue else Verification.None,
        )
    }

    private fun muted(p: JsonObject) = p.b("is_muted_by_admin") || p.b("is_muted_by_guest")

    fun stream(root: JsonElement): SpaceStream? {
        val source = (root as? JsonObject)?.obj("source") ?: return null
        val url = source.s("noRedirectPlaybackUrl") ?: source.s("location") ?: return null
        return SpaceStream(url, live = !url.contains("type=replay") && source.s("streamType")?.contains("replay", true) != true)
    }

    /** Ids in the Spaces bar: every `broadcast_id` under its threads (the shape varies by kind). */
    fun fleetlineIds(root: JsonElement): List<String> {
        val out = LinkedHashSet<String>()
        fun walk(e: JsonElement?) {
            when (e) {
                is JsonObject -> { (e["broadcast_id"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }?.let(out::add); e.values.forEach(::walk) }
                is JsonArray -> e.forEach(::walk)
                else -> {}
            }
        }
        walk((root as? JsonObject)?.get("threads")); walk((root as? JsonObject)?.get("hydrated_threads"))
        return out.toList()
    }

    /** Ids from AudioSpaceSearch: `search_by_raw_query.audio_spaces_grouped_by_section.sections[].items[].space.rest_id`. */
    fun searchIds(data: JsonObject): List<String> =
        data.obj("search_by_raw_query")?.obj("audio_spaces_grouped_by_section")?.arr("sections").objects()
            .flatMap { it.arr("items").objects() }
            .mapNotNull { it.obj("space")?.s("rest_id") }
            .distinct()

    private fun JsonObject.obj(k: String) = this[k] as? JsonObject
    private fun JsonObject.arr(k: String) = this[k] as? JsonArray
    private fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
    private fun JsonObject.l(k: String) = (this[k] as? JsonPrimitive)?.longOrNull ?: s(k)?.toLongOrNull() ?: 0L
    private fun JsonObject.b(k: String) = (this[k] as? JsonPrimitive)?.booleanOrNull ?: false
    private fun JsonArray?.objects(): List<JsonObject> = this?.filterIsInstance<JsonObject>() ?: emptyList()
}
