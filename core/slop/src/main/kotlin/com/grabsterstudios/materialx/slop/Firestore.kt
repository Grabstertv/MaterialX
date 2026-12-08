package com.grabsterstudios.materialx.slop

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * The Zero Slop registry speaks Firestore's REST format. This reads its documents into our models
 * and builds the request bodies (reads and community writes); no networking here.
 */
object Firestore {
    const val PROJECT = "zero-slop"
    const val ROOT = "projects/$PROJECT/databases/(default)/documents"
    const val BASE = "https://firestore.googleapis.com/v1/$ROOT"

    /** A document's full name, as batch reads and writes address it. */
    fun name(collection: String, id: String) = "$ROOT/$collection/$id"

    /** One document's fields, read loosely (numbers may come as strings). */
    class Fields(private val f: JsonObject) {
        private fun value(k: String): JsonObject? = f[k] as? JsonObject
        fun string(k: String): String? = value(k)?.get("stringValue")?.jsonPrimitive?.contentOrNull
        fun long(k: String): Long? = value(k)?.let { v ->
            (v["integerValue"] ?: v["doubleValue"])?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.toLong()
        }
        fun double(k: String): Double? = value(k)?.let { v ->
            (v["doubleValue"] ?: v["integerValue"])?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
        }
        fun has(k: String) = f.containsKey(k)
    }

    /** `documents:batchGet` body for these full names. */
    fun batchGetBody(names: List<String>) = buildJsonObject { putJsonArray("documents") { names.forEach { add(JsonPrimitive(it)) } } }

    /** Parses a batchGet response: document id → its fields, or null when the document doesn't exist. */
    fun parseBatch(response: JsonElement): Map<String, Fields?> = buildMap {
        (response as? JsonArray)?.forEach { item ->
            val o = item as? JsonObject ?: return@forEach
            val found = o["found"] as? JsonObject
            if (found != null) {
                val id = found["name"]?.jsonPrimitive?.contentOrNull?.substringAfterLast('/') ?: return@forEach
                put(id, Fields(found["fields"] as? JsonObject ?: JsonObject(emptyMap())))
            } else {
                o["missing"]?.jsonPrimitive?.contentOrNull?.substringAfterLast('/')?.let { put(it, null) }
            }
        }
    }

    fun account(f: Fields): AccountRecord = AccountRecord(
        label = when (f.string("shield_type") ?: "red") {
            "red" -> AccountLabel.Factory
            "blue" -> AccountLabel.HighAi
            "green" -> AccountLabel.Human
            else -> null
        },
        upvotes = f.long("upvotes") ?: 0, downvotes = f.long("downvotes") ?: 0,
    )

    fun suspect(f: Fields): AccountRecord =
        AccountRecord(AccountLabel.Suspicious, reasonTweetId = f.string("reason_tweet_id"))

    /** A post's score, or null when the entry has none (a manual report without a scan). */
    fun post(f: Fields): PostScore? {
        val score = f.double("ai_score") ?: return null
        return PostScore(Math.round(score).toInt(), f.long("upvotes") ?: 0, f.long("downvotes") ?: 0)
    }

    fun image(f: Fields): ImageScore? {
        val checks = f.long("checks") ?: 0
        val sum = f.double("score_sum")
        val avg = if (checks > 0 && sum != null) sum / checks else f.double("ai_score") ?: return null
        return ImageScore(Math.round(avg).toInt(), checks, f.string("kind") == "video", f.long("upvotes") ?: 0, f.long("downvotes") ?: 0)
    }

    /** `runQuery` body: registry posts by one author (as written, e.g. "@Handle"). */
    fun postsByAuthorQuery(authorHandle: String, limit: Int = 100) = buildJsonObject {
        putJsonObject("structuredQuery") {
            putJsonArray("from") { addJsonObject { put("collectionId", "slop_registry") } }
            putJsonObject("where") {
                putJsonObject("fieldFilter") {
                    putJsonObject("field") { put("fieldPath", "author_handle") }
                    put("op", "EQUAL")
                    putJsonObject("value") { put("stringValue", authorHandle) }
                }
            }
            put("limit", limit)
        }
    }

    /** Parses a runQuery response into the posts' scores. */
    fun parseQueryScores(response: JsonElement): List<PostScore> =
        (response as? JsonArray).orEmpty().mapNotNull { r ->
            val doc = (r as? JsonObject)?.get("document")?.jsonObject ?: return@mapNotNull null
            post(Fields(doc["fields"]?.jsonObject ?: return@mapNotNull null))
        }

    /** Profile alert: 3+ posts over [SlopRules.SCORE_MIN] %, with their average. */
    fun profileStats(scores: List<PostScore>): ProfileStats? {
        val heavy = scores.filter { it.percent > SlopRules.SCORE_MIN }
        if (heavy.size < 3) return null
        return ProfileStats(heavy.size, heavy.map { it.percent }.average().let { Math.round(it).toInt() })
    }

    // ---- Writes (community contributions), sent together in one `documents:commit`. ----

    /** Adds 1 to [field] of an existing document (a vote or a mark); never creates one. */
    fun increment(collection: String, id: String, field: String) = buildJsonObject {
        putJsonObject("update") { put("name", name(collection, id)); putJsonObject("fields") {} }
        putJsonObject("updateMask") { putJsonArray("fieldPaths") {} }
        putJsonArray("updateTransforms") { addJsonObject { put("fieldPath", field); putJsonObject("increment") { put("integerValue", "1") } } }
        putJsonObject("currentDocument") { put("exists", true) }
    }

    /** Who wrote a post, as the registry stores it. */
    data class Author(val handle: String, val name: String, val avatarUrl: String?)

    /**
     * "Is this slop?" on a post: creates or updates its registry entry. [slopType] is the tactic,
     * or `type_organic_human` for a no.
     */
    fun markPost(tweetId: String, text: String, author: Author, slopType: String) = buildJsonObject {
        val fields = linkedMapOf(
            "tweet_id" to str(tweetId),
            "text" to str(text.take(1000)),
            "status" to str("pending"),
            "manual_report" to buildJsonObject { put("booleanValue", true) },
            "slop_type" to str(slopType),
            "author_handle" to str("@" + author.handle.removePrefix("@")),
            "author_name" to str(author.name),
            "author_pfp" to str(author.avatarUrl.orEmpty()),
        )
        putJsonObject("update") { put("name", name("slop_registry", tweetId)); put("fields", JsonObject(fields)) }
        putJsonObject("updateMask") { putJsonArray("fieldPaths") { fields.keys.forEach { add(JsonPrimitive(it)) } } }
        putJsonArray("updateTransforms") { addJsonObject { put("fieldPath", "last_updated"); put("setToServerValue", "REQUEST_TIME") } }
    }

    /**
     * An account report: counts one more report, and sets its label when [shield] is given
     * ("red" factory, "blue" high AI, "green" human, "none" for a first sighting).
     */
    fun reportAccount(author: Author, shield: String?) = buildJsonObject {
        val fields = linkedMapOf(
            "handle" to str("@" + author.handle.removePrefix("@")),
            "name" to str(author.name),
            "pfp" to str(author.avatarUrl.orEmpty()),
        )
        if (shield != null) fields["shield_type"] = str(shield)
        putJsonObject("update") { put("name", name("slop_accounts", SlopRules.accountId(author.handle))); put("fields", JsonObject(fields)) }
        putJsonObject("updateMask") { putJsonArray("fieldPaths") { fields.keys.forEach { add(JsonPrimitive(it)) } } }
        putJsonArray("updateTransforms") {
            addJsonObject { put("fieldPath", "manual_reports"); putJsonObject("increment") { put("integerValue", "1") } }
            addJsonObject { put("fieldPath", "last_reported"); put("setToServerValue", "REQUEST_TIME") }
        }
    }

    fun commitBody(writes: List<JsonObject>) = buildJsonObject { putJsonArray("writes") { writes.forEach { add(it) } } }

    private fun str(s: String) = buildJsonObject { put("stringValue", s) }
}
