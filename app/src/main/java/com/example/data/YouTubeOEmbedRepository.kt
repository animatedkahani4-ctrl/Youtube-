package com.example.data

import com.example.model.ThumbnailVariant
import com.example.model.YouTubeOEmbedData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class YouTubeOEmbedRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {

    suspend fun fetchOEmbed(canonicalUrl: String): YouTubeOEmbedData = withContext(Dispatchers.IO) {
        val encodedUrl = URLEncoder.encode(canonicalUrl, "UTF-8")
        val endpoint = "https://www.youtube.com/oembed?url=$encodedUrl&format=json"

        val request = Request.Builder()
            .url(endpoint)
            .header("Accept", "application/json")
            .header("User-Agent", "YTMetadataExtractor-Android/1.0")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val message = when (response.code) {
                    400, 404 -> "Video not found or unavailable (HTTP ${response.code}). Check the YouTube URL."
                    401, 403 -> "This video has embedding disabled or is private (HTTP ${response.code})."
                    else -> "YouTube oEmbed request failed (HTTP ${response.code})."
                }
                throw IOException(message)
            }

            val body = response.body?.string()
                ?: throw IOException("Empty response from YouTube oEmbed API.")

            val json = JSONObject(body)
            val title = json.optString("title").trim()
            val authorName = json.optString("author_name").trim()
            val authorUrl = json.optString("author_url").trim().takeIf { it.isNotEmpty() }
            val thumbnailUrl = json.optString("thumbnail_url").trim().takeIf { it.isNotEmpty() }

            if (title.isEmpty()) {
                throw IOException("Could not read video title from YouTube.")
            }

            YouTubeOEmbedData(
                title = title,
                channelName = authorName.ifEmpty { "YouTube Creator" },
                channelUrl = authorUrl,
                oEmbedThumbnailUrl = thumbnailUrl,
            )
        }
    }

    suspend fun resolveBestThumbnailUrl(
        variants: List<ThumbnailVariant>,
        fallbackUrl: String?,
    ): String = withContext(Dispatchers.IO) {
        for (variant in variants) {
            val request = Request.Builder()
                .url(variant.url)
                .head()
                .build()
            val isAvailable = runCatching {
                client.newCall(request).execute().use { it.isSuccessful }
            }.getOrDefault(false)
            if (isAvailable) {
                return@withContext variant.url
            }
        }
        fallbackUrl ?: variants.last().url
    }

    suspend fun downloadBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Failed to download thumbnail (HTTP ${response.code}).")
            }
            response.body?.bytes()
                ?: throw IOException("Downloaded thumbnail was empty.")
        }
    }
}
