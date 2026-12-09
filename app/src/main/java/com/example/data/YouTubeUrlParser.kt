package com.example.data

import com.example.model.ThumbnailVariant
import com.example.model.YouTubeVideoTarget
import java.net.URI
import java.net.URLDecoder

object YouTubeUrlParser {

    private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    private val FALLBACK_URL_REGEX = Regex(
        "(?:youtube\\.com/(?:watch\\?(?:.*&)?v=|shorts/|embed/|live/|v/)|youtu\\.be/)([A-Za-z0-9_-]{11})"
    )

    fun parse(rawInput: String): YouTubeVideoTarget? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val normalizedInput = if (
            trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else if (
            trimmed.contains("youtube.com", ignoreCase = true) ||
            trimmed.contains("youtu.be", ignoreCase = true)
        ) {
            "https://$trimmed"
        } else {
            return null
        }

        val uri = runCatching { URI(normalizedInput) }.getOrNull()
        val host = uri?.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.")?.removePrefix("music.")

        var extractedId: String? = null
        var isShorts = false

        if (uri != null && host != null) {
            val segments = uri.rawPath.orEmpty().trim('/').split('/').filter { it.isNotEmpty() }
            when (host) {
                "youtu.be" -> {
                    val segment = segments.firstOrNull()
                    if (segment != null && VIDEO_ID_REGEX.matches(segment)) {
                        extractedId = segment
                    }
                }
                "youtube.com", "youtube-nocookie.com" -> {
                    val first = segments.firstOrNull()?.lowercase()
                    when (first) {
                        "watch" -> {
                            val vParam = extractQueryParameter(uri.rawQuery, "v")
                            if (vParam != null && VIDEO_ID_REGEX.matches(vParam)) {
                                extractedId = vParam
                            }
                        }
                        "shorts" -> {
                            val id = segments.getOrNull(1)
                            if (id != null && VIDEO_ID_REGEX.matches(id)) {
                                extractedId = id
                                isShorts = true
                            }
                        }
                        "embed", "live", "v" -> {
                            val id = segments.getOrNull(1)
                            if (id != null && VIDEO_ID_REGEX.matches(id)) {
                                extractedId = id
                            }
                        }
                    }
                }
            }
        }

        if (extractedId == null) {
            val match = FALLBACK_URL_REGEX.find(normalizedInput)
            if (match != null) {
                extractedId = match.groupValues[1]
                isShorts = normalizedInput.contains("/shorts/", ignoreCase = true)
            }
        }

        val finalId = extractedId ?: return null
        if (!VIDEO_ID_REGEX.matches(finalId)) return null

        val canonical = if (isShorts) {
            "https://www.youtube.com/shorts/$finalId"
        } else {
            "https://www.youtube.com/watch?v=$finalId"
        }

        return YouTubeVideoTarget(
            videoId = finalId,
            canonicalUrl = canonical,
            isShorts = isShorts,
        )
    }

    private fun extractQueryParameter(rawQuery: String?, key: String): String? {
        if (rawQuery.isNullOrBlank()) return null
        return rawQuery.split('&')
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null
                else {
                    val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                    val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                    k to v
                }
            }
            .firstOrNull { it.first == key }
            ?.second
    }

    fun buildThumbnails(videoId: String): List<ThumbnailVariant> = listOf(
        ThumbnailVariant(
            id = "maxres",
            label = "MaxRes",
            resolution = "1280 × 720",
            url = "https://img.youtube.com/vi/$videoId/maxresdefault.jpg",
        ),
        ThumbnailVariant(
            id = "hd",
            label = "HD",
            resolution = "480 × 360",
            url = "https://img.youtube.com/vi/$videoId/hqdefault.jpg",
        ),
        ThumbnailVariant(
            id = "medium",
            label = "Medium",
            resolution = "320 × 180",
            url = "https://img.youtube.com/vi/$videoId/mqdefault.jpg",
        ),
    )
}
