package com.lagradost.cloudstream3.utils

import android.content.Context
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size
import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.cloudstream3.network.buildDefaultClient
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

internal fun buildNovaFastImageClient(context: PlatformContext): OkHttpClient {
    return buildDefaultClient(context).newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            val orig = chain.request()
            val req = orig.newBuilder()
            if (orig.header("User-Agent").isNullOrBlank()) {
                req.header("User-Agent", USER_AGENT)
            }
            if (orig.header("Referer").isNullOrBlank()) {
                req.header("Referer", "https://${orig.url.host}/")
            }
            req.header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
            var response = chain.proceed(req.build())
            if (!response.isSuccessful && response.code in listOf(403, 404, 429)) {
                response.close()
                val fallbackReq = orig.newBuilder()
                    .removeHeader("Referer")
                    .header("User-Agent", USER_AGENT)
                    .build()
                response = chain.proceed(fallbackReq)
            }
            response
        }
        .build()
}

fun normalizePosterUrl(raw: String?): String? {
    val clean = raw?.trim().orEmpty()
    if (clean.isEmpty()) return null
    return when {
        clean.startsWith("//") -> "https:$clean"
        clean.startsWith("http://") -> clean.replaceFirst("http://", "https://")
        else -> clean
    }.replace(" ", "%20")
}

fun buildFastPosterRequest(
    context: Context,
    url: String?,
    headers: Map<String, String>? = null,
    isHeroBanner: Boolean = false
): ImageRequest {
    return ImageRequest.Builder(context)
        .data(normalizePosterUrl(url))
        .crossfade(120)
        .diskCachePolicy(CachePolicy.ENABLED)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .size(if (isHeroBanner) Size(1280, 720) else Size(360, 540))
        .httpHeaders(
            NetworkHeaders.Builder().apply {
                this["User-Agent"] = USER_AGENT
                headers?.forEach { (k, v) -> this[k] = v }
            }.build()
        )
        .build()
}

fun prefetchHeroBanners(context: Context, items: List<Pair<String?, Map<String, String>?>>) {
    val loader = SingletonImageLoader.get(context)
    items.take(5).forEach { (url, hdrs) ->
        if (!url.isNullOrBlank()) {
            loader.enqueue(buildFastPosterRequest(context, url, hdrs, isHeroBanner = true))
        }
    }
}
