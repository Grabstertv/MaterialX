package com.grabsterstudios.materialx.network

import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.network.XRepository.HomeAsk
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/** Issues #31 (likes) and #32 (For you): what goes to X, and what its answers mean. */
class HomeAndLikesTest {
    private val calls = ArrayList<XApiClient.ApiCall>()
    private val post = Post(id = "77", author = User(id = "1", handle = "a", name = "a"), text = "", createdAt = "")

    /** An X that answers every call with [body], for an app that knows [ops]. */
    private fun repo(body: String, vararg ops: String): XRepository {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("").body(body.toResponseBody()).build()
        }.build()
        val config = WebConfig(
            mainScriptUrl = "main", bearer = "b", operations = ops.associateWith { OperationInfo("q", "mutation") }, featureValues = emptyMap(),
            verificationKey = Base64.getEncoder().encodeToString(ByteArray(48) { 1 }), animationKey = "k", chunks = mapOf("1" to "https://abs.twimg.com/1.js"),
            fetchedAtMs = System.currentTimeMillis(),
        )
        val store = object : WebConfigStore {
            override suspend fun load() = config
            override suspend fun save(config: WebConfig) = Unit
        }
        val session = object : SessionStore {
            override suspend fun load() = XSession("auth_token=a; ct0=b")
            override suspend fun save(session: XSession?) = Unit
        }
        return XRepository(XApiClient(http, WebConfigDiscovery(http), store, session, onCall = { calls += it }))
    }

    private fun refusal(code: Int) = """{"errors":[{"message":"Authorization: User (uid: 1234567) said no","code":$code}],"data":{}}"""

    @Test fun likedAlreadyIsDone() = runBlocking {
        repo(refusal(139), "FavoriteTweet").setLiked(post, true)
        repo(refusal(327), "CreateRetweet").setReposted(post, true)
    }

    @Test fun otherRefusalsFailAndAreRecordedWithXsReason() {
        val e = assertThrows(XRefusedException::class.java) { runBlocking { repo(refusal(144), "FavoriteTweet").setLiked(post, true) } }
        assertEquals(144, e.xCode)
        assertTrue(calls.any { it.op == "FavoriteTweet" && it.error == "Refused: Authorization: User (uid: 1234567) said no (144)" })
        // "Already done" only counts for turning it on.
        assertThrows(XRefusedException::class.java) { runBlocking { repo(refusal(139), "UnfavoriteTweet").setLiked(post, false) } }
    }

    @Test fun aLikeThatNeverLeftIsRecordedToo() {
        assertThrows(XApiException::class.java) { runBlocking { repo("", "Viewer").setLiked(post, true) } }
        val c = calls.single { it.op == "FavoriteTweet" }
        assertEquals(0, c.code)
        assertEquals("Not sent: Operation FavoriteTweet not found", c.error)
    }

    @Test fun homeSaysWhatItAsksForAndWhatYouveSeen() {
        val open = XRepository.homeVars(null, HomeAsk.Open, listOf("1", "2"))
        assertEquals("launch", open["requestContext"]!!.jsonPrimitive.content)
        assertEquals(listOf("1", "2"), (open["seenTweetIds"] as JsonArray).map { it.jsonPrimitive.content })
        assertNull(open["cursor"])
        val refresh = XRepository.homeVars("top", HomeAsk.Refresh, emptyList())
        assertEquals("ptr", refresh["requestContext"]!!.jsonPrimitive.content)
        assertEquals("top", refresh["cursor"]!!.jsonPrimitive.content)
        assertNull(refresh["seenTweetIds"])
        assertNull(XRepository.homeVars("bottom", HomeAsk.Older, emptyList())["requestContext"]) // scrolling down is no refresh
    }

    @Test fun startingOverIsNoticed() {
        fun page(first: String) = TimelineParser.parse(Json.parseToJsonElement(
            """{"home":{"home_timeline_urt":{"instructions":[$first{"type":"TimelineAddEntries","entries":[
                {"entryId":"cursor-top-1","content":{"entryType":"TimelineTimelineCursor","cursorType":"Top","value":"T"}}]}]}}}""",
        ).jsonObject)
        assertTrue(page("""{"type":"TimelineClearCache"},""").startsOver)
        assertEquals(false, page("").startsOver)
        assertEquals("T", page("").topCursor)
    }

    @Test fun likesAreAskedForAsXDoes() {
        val v = ProfileWire.likes("9", "c")
        assertEquals("9", v["userId"]!!.jsonPrimitive.content)
        assertEquals("c", v["cursor"]!!.jsonPrimitive.content)
        assertEquals("false", v["includePromotedContent"]!!.jsonPrimitive.content)
        assertNull(ProfileWire.likes("9", null)["cursor"])
    }
}
