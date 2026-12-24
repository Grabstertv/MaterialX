package com.grabsterstudios.materialx.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import coil3.Extras
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.size.Dimension
import com.grabsterstudios.materialx.model.ImageSizes
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.PhotoQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Loads post photos at the size they're shown at (D78): the cell's own size comes from layout, so
 * the pick happens here, on the way to the network. Only for requests made with [request]; plain
 * URLs load as they are.
 */
class PhotoSizes(private val saver: () -> Boolean) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val url = request.data as? String ?: return chain.proceed()
        val shape = request.extras[SHAPE] ?: return chain.proceed()
        val w = (chain.size.width as? Dimension.Pixels)?.px ?: 0
        val h = (chain.size.height as? Dimension.Pixels)?.px ?: 0
        val wanted = ImageSizes.pick(url, ImageSizes.longestSide(w, h, shape.first, shape.second), saver())
        // Never a step down from what's loaded already: that would only cost more data.
        val had = loaded(url)
        val pick = if (ImageSizes.rank(had) > ImageSizes.rank(wanted)) had else wanted
        if (pick == url) return chain.proceed()
        val result = chain.withRequest(request.newBuilder().data(pick).build()).proceed()
        if (result is ErrorResult) return chain.withRequest(request).proceed()
        synchronized(sizes) { sizes[url] = pick }
        return result
    }

    companion object {
        /** The picture's own width and height, so a cropped one still loads sharp. */
        private val SHAPE = Extras.Key<Pair<Int, Int>?>(null)

        private val sizes = object : LinkedHashMap<String, String>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>) = size > 2000
        }

        /** The size of [previewUrl] that was loaded last (it's the key in the memory cache). */
        fun loaded(previewUrl: String): String = synchronized(sizes) { sizes[previewUrl] } ?: previewUrl

        /** [media]'s picture, at whatever size the place it's shown in needs. */
        fun request(context: Context, media: Media): ImageRequest.Builder =
            ImageRequest.Builder(context).data(media.previewUrl).apply {
                extras[SHAPE] = media.width to media.height
                // While the sharper one loads, whichever is in memory.
                placeholderMemoryCacheKey(loaded(media.previewUrl))
            }

        fun saver(quality: PhotoQuality, metered: Boolean): Boolean = when (quality) {
            PhotoQuality.Auto -> metered
            PhotoQuality.Sharp -> false
            PhotoQuality.Saver -> true
        }
    }
}

/** Whether the phone is on a connection that counts data (mobile data, a phone's hotspot). */
fun meteredNetwork(context: Context): StateFlow<Boolean> {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val metered = MutableStateFlow(manager.isActiveNetworkMetered)
    runCatching {
        manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                metered.value = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            }
        })
    }
    return metered
}
