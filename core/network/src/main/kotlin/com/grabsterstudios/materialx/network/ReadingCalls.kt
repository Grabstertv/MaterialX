package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.BookmarkFolder
import com.grabsterstudios.materialx.model.FeedbackAction
import com.grabsterstudios.materialx.model.TimelinePage
import com.grabsterstudios.materialx.model.Translation
import com.grabsterstudios.materialx.model.XList
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/*
 * Phase 9 reading extras: Lists, pinned timelines, bookmark folders and search, timeline feedback,
 * translation, who reposted / liked, hidden replies. Variables as x.com sends them
 * (docs/research/x-api-endpoints.md, "Phase 9 wire shapes"); queryIds come from runtime discovery.
 */

private fun page(cursor: String?, count: Int = 20, extra: JsonObjectBuilder.() -> Unit = {}) = buildJsonObject {
    put("count", count)
    cursor?.let { put("cursor", it) }
    extra()
}

// --- lists ---------------------------------------------------------------

/** The Lists page: pinned, your lists (owned and followed) and suggestions, as modules of `ListItem`s. */
suspend fun XRepository.listsHome(cursor: String? = null): TimelinePage =
    TimelineParser.parse(api.query("ListsManagementPageTimeline", page(cursor, 100)))

/** Lists [userId] owns, each saying whether [memberId] is on it ("Add to list"). */
suspend fun XRepository.listOwnerships(userId: String, memberId: String, cursor: String? = null): TimelinePage =
    TimelineParser.parse(api.query("ListOwnerships", page(cursor, 100) { put("userId", userId); put("isListMemberTargetUserId", memberId) }))

suspend fun XRepository.list(id: String): XList? =
    TimelineParser.parseList(api.query("ListByRestId", buildJsonObject { put("listId", id) })["list"] as? JsonObject)

suspend fun XRepository.listPosts(id: String, cursor: String? = null): TimelinePage =
    TimelineParser.parse(api.query("ListLatestTweetsTimeline", page(cursor) { put("listId", id) }))

enum class ListPeople(val op: String) { Members("ListMembers"), Followers("ListSubscribers") }

suspend fun XRepository.listPeople(kind: ListPeople, id: String, cursor: String? = null): TimelinePage =
    TimelineParser.parse(api.query(kind.op, page(cursor) { put("listId", id) }))

suspend fun XRepository.listSearch(query: String, cursor: String? = null): TimelinePage =
    TimelineParser.parse(api.query("ListSearchTimeline", page(cursor) { put("rawQuery", query); put("querySource", "typed_query") }))

/** Creates a list and returns it. */
suspend fun XRepository.createList(name: String, description: String, private: Boolean): XList? =
    TimelineParser.parseList(api.mutate("CreateList", ReadingVars.listFields(null, name, description, private))["list"] as? JsonObject)

suspend fun XRepository.updateList(id: String, name: String, description: String, private: Boolean) {
    api.mutate("UpdateList", ReadingVars.listFields(id, name, description, private))
}

suspend fun XRepository.deleteList(id: String) {
    api.mutate("DeleteList", buildJsonObject { put("listId", id) })
}

suspend fun XRepository.setListMember(listId: String, userId: String, member: Boolean) {
    api.mutate(if (member) "ListAddMember" else "ListRemoveMember", buildJsonObject { put("listId", listId); put("userId", userId) })
}

/** Follows (subscribes to) or unfollows someone else's list. */
suspend fun XRepository.setListFollowed(id: String, follow: Boolean) {
    api.mutate(if (follow) "ListSubscribe" else "ListUnsubscribe", buildJsonObject { put("listId", id) })
}

// --- pinned timelines (Home tabs) -----------------------------------------

/** The lists pinned to Home on X (shared with x.com and the official apps), in X's order. */
suspend fun XRepository.pinnedLists(): List<XList> =
    TimelineParser.parsePinnedLists(api.query("PinnedTimelines", buildJsonObject {}))

/** Pins or unpins a list. X refuses some (e.g. too many pins) with a reason, thrown as the message. */
suspend fun XRepository.setListPinned(id: String, pinned: Boolean) {
    val op = if (pinned) "PinTimeline" else "UnpinTimeline"
    val data = api.mutate(op, ReadingVars.pinItem(id))
    val result = (data["pin_timeline"] ?: data["unpin_timeline"]) as? JsonObject
    val type = (result?.get("__typename") as? JsonPrimitive)?.contentOrNull
    if (type != null && type.endsWith("ErrorResult")) {
        error((result["message"] as? JsonPrimitive)?.contentOrNull ?: (result["reason"] as? JsonPrimitive)?.contentOrNull ?: "X refused")
    }
}

// --- bookmarks -----------------------------------------------------------

suspend fun XRepository.bookmarkFolders(): List<BookmarkFolder> =
    TimelineParser.parseBookmarkFolders(api.query("BookmarkFoldersSlice", buildJsonObject {}))

suspend fun XRepository.bookmarkFolder(id: String, cursor: String? = null): TimelinePage =
    TimelineParser.parse(
        api.query("BookmarkFolderTimeline", buildJsonObject {
            put("bookmark_collection_id", id)
            cursor?.let { put("cursor", it) }
            put("includePromotedContent", true)
        }),
    )

/**
 * Searches bookmarks with X's own search (as x.com sends it: no querySource). X refuses it for some
 * accounts ("Internal server error" without Premium), so then the bookmarks are paged through and
 * matched here instead: text, name or @handle, a few pages per call.
 */
suspend fun XRepository.searchBookmarks(query: String, cursor: String? = null): TimelinePage {
    if (cursor == null || !cursor.startsWith(LOCAL_SEARCH)) {
        val remote = runCatching { TimelineParser.parse(api.query("BookmarkSearchTimeline", page(cursor) { put("rawQuery", query) })) }
        remote.getOrNull()?.let { return it }
        if (cursor != null) throw remote.exceptionOrNull()!!
    }
    var next = cursor?.removePrefix(LOCAL_SEARCH)?.ifEmpty { null }
    val found = ArrayList<com.grabsterstudios.materialx.model.TimelineItem>()
    repeat(LOCAL_SEARCH_PAGES) {
        val p = bookmarks(next)
        found += p.items.filter { ReadingVars.matches(it, query) }
        if (p.bottomCursor == null || p.items.isEmpty()) return TimelinePage(found, null, null)
        next = p.bottomCursor
        if (found.size >= 10) return TimelinePage(found, null, LOCAL_SEARCH + next)
    }
    return TimelinePage(found, null, LOCAL_SEARCH + next)
}

private const val LOCAL_SEARCH = "local-search:"
private const val LOCAL_SEARCH_PAGES = 5

suspend fun XRepository.createBookmarkFolder(name: String): BookmarkFolder? {
    val r = api.mutate("createBookmarkFolder", buildJsonObject { put("name", name) })["bookmark_collection_create"] as? JsonObject ?: return null
    val id = (r["id"] as? JsonPrimitive)?.contentOrNull ?: return null
    return BookmarkFolder(id, (r["name"] as? JsonPrimitive)?.contentOrNull ?: name)
}

suspend fun XRepository.renameBookmarkFolder(id: String, name: String) {
    api.mutate("EditBookmarkFolder", buildJsonObject { put("bookmark_collection_id", id); put("name", name) })
}

suspend fun XRepository.deleteBookmarkFolder(id: String) {
    api.mutate("DeleteBookmarkFolder", buildJsonObject { put("bookmark_collection_id", id) })
}

suspend fun XRepository.setInBookmarkFolder(folderId: String, postId: String, inFolder: Boolean) {
    api.mutate(
        if (inFolder) "bookmarkTweetToFolder" else "RemoveTweetFromBookmarkFolder",
        buildJsonObject { put("bookmark_collection_id", folderId); put("tweet_id", postId) },
    )
}

// --- timeline feedback ("Not interested") ----------------------------------

/** Sends (or with [undo], takes back) a feedback action, the way x.com does. */
suspend fun XRepository.sendFeedback(action: FeedbackAction, undo: Boolean = false) {
    when {
        action.encoded != null -> api.mutate("timelinesFeedback", buildJsonObject {
            put("encoded_feedback_request", action.encoded!!)
            put("undo", undo)
        })
        action.url != null -> api.restPostWithQuery(
            "/i/api" + action.url!!,
            buildMap {
                put("feedback_type", action.type)
                action.metadata?.let { put("feedback_metadata", it) }
                put("undo", undo.toString())
            },
        )
        else -> error("no way to send this feedback")
    }
}

// --- translation -----------------------------------------------------------

/**
 * X's translation of a post into the account's language (x.com's "Translate post"):
 * the strato column first, Grok's translator when that has nothing.
 */
suspend fun XRepository.translate(postId: String, to: String): Translation? {
    val strato = runCatching {
        val path = "/i/api/1.1/strato/column/None/tweetId=$postId,destinationLanguage=None," +
            "translationSource=Some(Google),feature=None,timeout=None,onlyCached=None/translation/service/translateTweet"
        ReadingVars.parseStratoTranslation(api.restGet(path).jsonObject)
    }.getOrNull()
    if (strato != null) return strato
    val text = api.restPostJsonText(
        "/i/api/2/grok/translation.json",
        buildJsonObject { put("content_type", "POST"); put("id", postId); put("dst_lang", to) },
    )
    return ReadingVars.parseGrokTranslation(text)
}

// --- engagement ------------------------------------------------------------

enum class Engagement(val op: String) { Reposts("Retweeters"), Likes("Favoriters") }

/** Who reposted / liked a post (likes: X only shows them to the author). */
suspend fun XRepository.engagement(kind: Engagement, postId: String, cursor: String? = null): TimelinePage =
    TimelineParser.parse(
        api.query(kind.op, page(cursor) {
            put("tweetId", postId)
            put("enableRanking", false)
            put("includePromotedContent", true)
        }),
    )

/** Posts quoting [postId], newest first. */
suspend fun XRepository.quotes(postId: String, cursor: String? = null): TimelinePage =
    search("quoted_tweet_id:$postId", XRepository.SearchTab.Latest, cursor)

/** Replies the author hid under [rootPostId]. */
suspend fun XRepository.hiddenReplies(rootPostId: String, cursor: String? = null): TimelinePage =
    TimelineParser.parse(api.query("ModeratedTimeline", page(cursor) { put("rootTweetId", rootPostId); put("includePromotedContent", false) }))

/** Pure builders and parsers, kept apart so tests can check them. */
object ReadingVars {
    /** A bookmarked post matching a search: every word in its text, the author's name or @handle. */
    fun matches(item: com.grabsterstudios.materialx.model.TimelineItem, query: String): Boolean {
        val post = (item as? com.grabsterstudios.materialx.model.TimelineItem.PostItem)?.post ?: return false
        val p = post.repostOf ?: post
        val hay = (p.text + " " + p.author.name + " @" + p.author.handle + " " + (p.quoted?.text ?: "")).lowercase()
        return query.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }.all { it.removePrefix("@") in hay }
    }

    fun listFields(id: String?, name: String, description: String, private: Boolean): JsonObject = buildJsonObject {
        id?.let { put("listId", it) }
        put("isPrivate", private)
        put("name", name)
        put("description", description)
    }

    fun pinItem(id: String): JsonObject = buildJsonObject {
        putJsonObject("pinnedTimelineItem") {
            put("id", id)
            put("pinned_timeline_type", "List")
        }
    }

    fun parseStratoTranslation(o: JsonObject): Translation? {
        fun s(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull
        val text = s("translation")?.takeIf { it.isNotBlank() } ?: return null
        return Translation(text, s("sourceLanguage"), s("localizedSourceLanguage"), by = s("translationSource") ?: "Google")
    }

    /**
     * Grok answers with one JSON object per line: `{"result": {"text": …}}` (the latest line has
     * the whole text so far) or `{"error": {…}}`.
     */
    fun parseGrokTranslation(ndjson: String): Translation? {
        var text: String? = null
        for (line in ndjson.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }) {
            val o = runCatching { Json.parseToJsonElement(line).jsonObject }.getOrNull() ?: continue
            val r = o["result"] as? JsonObject ?: continue
            val t = (r["text"] as? JsonPrimitive)?.contentOrNull ?: continue
            // Streams either repeat the whole text or send pieces; keep whichever reads as the whole.
            text = if (text != null && !t.startsWith(text)) text + t else t
        }
        return text?.takeIf { it.isNotBlank() }?.let { Translation(it, by = "Grok") }
    }
}

