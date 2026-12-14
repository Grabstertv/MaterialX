package com.grabsterstudios.materialx.data

import android.util.LruCache
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation as MlTranslation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.grabsterstudios.materialx.model.Post
import com.grabsterstudios.materialx.model.Translation
import com.grabsterstudios.materialx.network.TranslationRules
import com.grabsterstudios.materialx.network.XRepository
import com.grabsterstudios.materialx.network.translate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Translates posts in other languages, in place (D67): X's translator by default (what x.com's
 * "Translate post" uses), or on the phone with ML Kit, whose language models download on first
 * use. (Android's own translation service was tried first: Samsung's offers apps no languages.)
 * Results are kept in memory per post, language and translator.
 */
class Translator(private val repo: XRepository, scope: CoroutineScope, settings: SettingsRepository) {
    val auto: StateFlow<Boolean> = settings.translateAuto.stateIn(scope, SharingStarted.Eagerly, true)
    val engine: StateFlow<String> = settings.translator.stateIn(scope, SharingStarted.Eagerly, ENGINE_X)
    val target: StateFlow<String> = settings.translateTo.stateIn(scope, SharingStarted.Eagerly, "")

    private val cache = LruCache<String, Translation>(400)

    /** The language posts are translated into: the chosen one, else the phone's. */
    fun targetLanguage(): String = TranslationRules.normalize(target.value.ifBlank { Locale.getDefault().language }) ?: "en"

    /** Posts a translator said are already in the target language (X's `lang` is sometimes wrong). */
    val sameLanguage: androidx.compose.runtime.snapshots.SnapshotStateList<String> = androidx.compose.runtime.mutableStateListOf()

    fun needed(post: Post): Boolean =
        post.translatable != false && post.id !in sameLanguage && TranslationRules.shouldTranslate(post.lang, targetLanguage())

    private val uis = LruCache<String, com.grabsterstudios.materialx.ui.post.TranslationUi>(200)

    /** The one translation state per post and language, so the badge, the text and the menu agree. */
    fun ui(post: Post): com.grabsterstudios.materialx.ui.post.TranslationUi {
        val k = "${post.id}|${targetLanguage()}"
        return uis.get(k) ?: com.grabsterstudios.materialx.ui.post.TranslationUi(post).also {
            it.result = cached(post)
            uis.put(k, it)
        }
    }

    fun cached(post: Post, engine: String = this.engine.value): Translation? = cache.get(key(post, engine))

    suspend fun translate(post: Post, engine: String = this.engine.value): Translation? {
        val to = targetLanguage()
        cache.get(key(post, engine))?.let { return it }
        val result = when (engine) {
            ENGINE_DEVICE -> onDevice(post, to)
            // X already sends Grok's translation with some posts (into the account's language).
            else -> post.translation?.takeIf { TranslationRules.normalize(Locale.getDefault().language) == to }
                ?: repo.translate(post.id, to)
        }?.let { it.copy(sourceLanguage = it.sourceLanguage ?: post.lang) }
        // Already in the target language after all: show nothing, and don't ask again.
        if (result != null && TranslationRules.isSameLanguage(result.sourceLanguage, to, result.text, post.text)) {
            if (post.id !in sameLanguage) sameLanguage += post.id
            return null
        }
        if (result != null) cache.put(key(post, engine), result)
        return result
    }

    private fun key(post: Post, engine: String) = "${post.id}|${targetLanguage()}|$engine"

    private suspend fun onDevice(post: Post, to: String): Translation? {
        val code = TranslationRules.normalize(post.lang) ?: return null
        val from = TranslateLanguage.fromLanguageTag(code) ?: error("Can't translate ${languageName(code) ?: code} on this phone")
        val target = TranslateLanguage.fromLanguageTag(to) ?: error("Can't translate into ${languageName(to) ?: to} on this phone")
        val client = MlTranslation.getClient(TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(target).build())
        return try {
            // Each language downloads once (about 30 MB), then translating works offline.
            client.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            Translation(client.translate(post.text).await(), post.lang, by = "This phone")
        } finally {
            client.close()
        }
    }

    /** Frees the downloaded language models (they download again when next needed). */
    suspend fun deleteModels(): Int {
        val manager = RemoteModelManager.getInstance()
        val models = manager.getDownloadedModels(TranslateRemoteModel::class.java).await()
            .filter { it.language != TranslateLanguage.ENGLISH }
        models.forEach { manager.deleteDownloadedModel(it).await() }
        return models.size
    }

    companion object {
        const val ENGINE_X = "x"
        const val ENGINE_DEVICE = "device"

        /** "ja" → "Japanese", in the phone's language. */
        fun languageName(code: String?): String? =
            code?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault()).takeIf { n -> n.isNotBlank() && n != it } }
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
    addOnCanceledListener { c.cancel() }
}
