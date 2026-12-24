package com.grabsterstudios.materialx.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.grabsterstudios.materialx.network.SessionStore
import com.grabsterstudios.materialx.network.WebConfig
import com.grabsterstudios.materialx.network.WebConfigStore
import com.grabsterstudios.materialx.network.XSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val json = Json { ignoreUnknownKeys = true }

/** AES-256-GCM with a non-exportable Android Keystore key. Used for the session cookies. */
class CryptoBox(private val alias: String = "materialx_session") {
    private val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun key(): SecretKey = (keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.secretKey
        ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()

    fun encrypt(plain: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        return byteArrayOf(c.iv.size.toByte()) + c.iv + c.doFinal(plain)
    }

    fun decrypt(blob: ByteArray): ByteArray {
        val ivLen = blob[0].toInt()
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, blob, 1, ivLen))
        return c.doFinal(blob, 1 + ivLen, blob.size - 1 - ivLen)
    }
}

/** One signed-in account: its cookies plus a cached profile summary for the switcher. */
@Serializable
data class StoredAccount(
    val session: XSession,
    val name: String? = null,
    val handle: String? = null,
    val avatarUrl: String? = null,
) {
    val id: String get() = session.userId ?: "unknown"
}

@Serializable
data class AccountsState(val accounts: List<StoredAccount> = emptyList(), val activeId: String? = null) {
    val active: StoredAccount? get() = accounts.firstOrNull { it.id == activeId } ?: accounts.firstOrNull()
}

/**
 * Every signed-in account, encrypted at rest with the Keystore key. Never logged, never leaves the
 * device except as cookies to x.com. As a [SessionStore] it reads and writes the *active* account,
 * so the API client stays single-session: switching is just `api.setSession(other.session)`.
 */
class AccountStore(context: Context, private val crypto: CryptoBox = CryptoBox()) : SessionStore {
    private val file = File(context.noBackupFilesDir, "accounts.bin")
    private val legacy = File(context.noBackupFilesDir, "session.bin")
    private val mutex = Mutex()
    private var loaded = false
    private val _state = MutableStateFlow(AccountsState())
    val state: StateFlow<AccountsState> = _state.asStateFlow()

    private suspend fun ensureLoaded() {
        if (loaded) return
        withContext(Dispatchers.IO) {
            val st = when {
                file.exists() -> runCatching { json.decodeFromString<AccountsState>(crypto.decrypt(file.readBytes()).decodeToString()) }.getOrNull()
                // Phase 3/4 kept a single session.bin: migrate it as the first account.
                legacy.exists() -> runCatching { json.decodeFromString<XSession>(crypto.decrypt(legacy.readBytes()).decodeToString()) }
                    .getOrNull()?.let { AccountsState(listOf(StoredAccount(it)), it.userId) }
                else -> null
            }
            _state.value = st ?: AccountsState()
            loaded = true
            if (legacy.exists() && st != null) { persist(); legacy.delete() }
        }
    }

    private fun persist() {
        val st = _state.value
        if (st.accounts.isEmpty()) file.delete()
        else file.writeBytes(crypto.encrypt(json.encodeToString(AccountsState.serializer(), st).encodeToByteArray()))
    }

    private suspend fun mutate(block: (AccountsState) -> AccountsState) = mutex.withLock {
        ensureLoaded()
        _state.value = block(_state.value)
        withContext(Dispatchers.IO) { persist() }
    }

    override suspend fun load(): XSession? = mutex.withLock { ensureLoaded(); _state.value.active?.session }

    /** Upserts [session] as the active account; null signs the active account out. */
    override suspend fun save(session: XSession?) = mutate { st ->
        if (session == null) {
            val rest = st.accounts.filterNot { it.id == st.active?.id }
            AccountsState(rest, rest.firstOrNull()?.id)
        } else {
            val id = session.userId ?: st.activeId ?: "unknown"
            val existing = st.accounts.firstOrNull { it.id == id }
            val updated = existing?.copy(session = session) ?: StoredAccount(session)
            AccountsState(if (existing != null) st.accounts.map { if (it.id == id) updated else it } else st.accounts + updated, id)
        }
    }

    /**
     * One account's session on its own (a scheduled post going out from an account that isn't
     * the active one): rotated cookies are kept for that account, and the active one stays.
     */
    fun sessionStoreFor(id: String): SessionStore = object : SessionStore {
        override suspend fun load(): XSession? = mutex.withLock { ensureLoaded(); _state.value.accounts.firstOrNull { it.id == id }?.session }
        override suspend fun save(session: XSession?) {
            if (session == null) return
            mutate { st -> st.copy(accounts = st.accounts.map { if (it.id == id) it.copy(session = session) else it }) }
        }
    }

    /** Forgets account [id] (sign out); if it was the active one, the first one left takes over. */
    suspend fun remove(id: String) = mutate { st ->
        val rest = st.accounts.filterNot { it.id == id }
        AccountsState(rest, if (st.active?.id == id) rest.firstOrNull()?.id else st.activeId)
    }

    /** Caches the switcher's name/handle/avatar for [id]. */
    suspend fun updateProfile(id: String, name: String, handle: String, avatarUrl: String?) = mutate { st ->
        st.copy(accounts = st.accounts.map { if (it.id == id) it.copy(name = name, handle = handle, avatarUrl = avatarUrl) else it })
    }
}

/** Scraped web config (public data: queryIds, bearer, flags), cached as JSON. */
class FileWebConfigStore(private val context: Context) : WebConfigStore {
    private val file = File(context.filesDir, "webconfig.json")

    override suspend fun load(): WebConfig? = withContext(Dispatchers.IO) {
        if (!file.exists()) null else runCatching { json.decodeFromString<WebConfig>(file.readText()) }.getOrNull()
    }

    override suspend fun save(config: WebConfig) = withContext(Dispatchers.IO) {
        file.writeText(json.encodeToString(WebConfig.serializer(), config))
    }

    override suspend fun bundled(): WebConfig? = withContext(Dispatchers.IO) {
        runCatching {
            json.decodeFromString<WebConfig>(context.assets.open("webconfig-fallback.json").bufferedReader().use { it.readText() })
        }.getOrNull()
    }
}
