package com.grabsterstudios.materialx.network

import kotlinx.serialization.Serializable

/** A GraphQL operation as declared in x.com's bundles. */
@Serializable
data class OperationInfo(
    val queryId: String,
    val type: String,
    val features: List<String> = emptyList(),
    val fieldToggles: List<String> = emptyList(),
)

/**
 * Everything scraped from x.com that the API client needs. Cached and refreshed when the web
 * client is redeployed (main bundle URL changes) or when an operation starts failing.
 */
@Serializable
data class WebConfig(
    val mainScriptUrl: String,
    val bearer: String,
    val operations: Map<String, OperationInfo>,
    /** featureSwitch values from `window.__INITIAL_STATE__`, used to fill `features`. */
    val featureValues: Map<String, Boolean>,
    val verificationKey: String,
    val animationKey: String,
    /** chunk name → full URL, for lazily discovering operations that aren't in main.js. */
    val chunks: Map<String, String>,
    /** chunk URL (content hash) → operations it declares. Survives deploys: unchanged chunks keep their hash. */
    val scannedChunks: Map<String, List<String>> = emptyMap(),
    val fetchedAtMs: Long,
)

/** Persists the config between launches (implemented in :app with a file / DataStore). */
interface WebConfigStore {
    suspend fun load(): WebConfig?
    suspend fun save(config: WebConfig)

    /** The copy that ships with the app, for accounts whose x.com can't be read (see [UnreadableSiteException]). */
    suspend fun bundled(): WebConfig? = null
}

/** The logged-in web session. */
@Serializable
data class XSession(
    /** Full cookie header for x.com (must include auth_token and ct0). */
    val cookies: String,
    val userId: String? = null,
) {
    val ct0: String? get() = cookie("ct0")
    val authToken: String? get() = cookie("auth_token")

    fun cookie(name: String): String? =
        cookies.split(';').map { it.trim() }.firstOrNull { it.startsWith("$name=") }?.substringAfter('=')

    fun withCookie(name: String, value: String): XSession {
        val parts = cookies.split(';').map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("$name=") }
        return copy(cookies = (parts + "$name=$value").joinToString("; "))
    }

    val isValid: Boolean get() = !authToken.isNullOrEmpty() && !ct0.isNullOrEmpty()
}

interface SessionStore {
    suspend fun load(): XSession?
    suspend fun save(session: XSession?)
}
