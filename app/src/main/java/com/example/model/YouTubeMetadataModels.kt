package com.example.model

data class YouTubeVideoTarget(
    val videoId: String,
    val canonicalUrl: String,
    val isShorts: Boolean,
)

data class ThumbnailVariant(
    val id: String,
    val label: String,
    val resolution: String,
    val url: String,
)

data class YouTubeOEmbedData(
    val title: String,
    val channelName: String,
    val channelUrl: String?,
    val oEmbedThumbnailUrl: String?,
)

data class GroundingSource(
    val title: String,
    val url: String,
)

data class AiSeoMetadata(
    val description: String,
    val tags: List<String>,
    val modelUsed: String,
    val groundingSources: List<GroundingSource> = emptyList(),
)

data class ExtractedVideoMetadata(
    val target: YouTubeVideoTarget,
    val oEmbed: YouTubeOEmbedData,
    val thumbnails: List<ThumbnailVariant>,
    val bestThumbnailUrl: String,
    val aiMetadata: AiSeoMetadata? = null,
    val isAiLoading: Boolean = false,
    val aiError: String? = null,
)

sealed interface ExtractionUiState {
    data object Idle : ExtractionUiState
    data object LoadingOEmbed : ExtractionUiState
    data class Ready(val metadata: ExtractedVideoMetadata) : ExtractionUiState
    data class Error(
        val message: String,
        val isInvalidUrl: Boolean = false,
    ) : ExtractionUiState
}
