package com.grabsterstudios.materialx.data.offline

import coil3.intercept.Interceptor
import coil3.request.ImageResult
import java.io.File

/**
 * Loads a kept post's picture from the phone instead of the network (D70). The memory cache key
 * stays the URL, so placeholders and shared elements keyed by it still match.
 */
class OfflineImages(private val local: (String) -> File?) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val url = chain.request.data as? String ?: return chain.proceed()
        val file = local(url) ?: return chain.proceed()
        val request = chain.request.newBuilder()
            .data(file)
            .apply { if (chain.request.memoryCacheKey == null) memoryCacheKey(url) }
            .build()
        return chain.withRequest(request).proceed()
    }
}
