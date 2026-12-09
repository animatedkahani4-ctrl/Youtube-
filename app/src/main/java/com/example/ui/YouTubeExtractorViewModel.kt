package com.example.ui

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.GeminiMetadataRepository
import com.example.data.ThemePreferenceRepository
import com.example.data.YouTubeOEmbedRepository
import com.example.data.YouTubeUrlParser
import com.example.model.ExtractedVideoMetadata
import com.example.model.ExtractionUiState
import com.example.model.ThumbnailVariant
import com.example.util.ThumbnailSaver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "YTExtractorViewModel"

sealed interface ExtractorEvent {
    data class ShowToast(val message: String) : ExtractorEvent
    data class RequestSafSave(val suggestedFileName: String) : ExtractorEvent
}

class YouTubeExtractorViewModel(
    private val appContext: Context,
    private val oEmbedRepository: YouTubeOEmbedRepository,
    private val geminiRepository: GeminiMetadataRepository,
    private val themeRepository: ThemePreferenceRepository,
) : ViewModel() {

    val isDarkTheme: StateFlow<Boolean> = themeRepository.isDarkTheme
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = true,
        )

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _uiState = MutableStateFlow<ExtractionUiState>(ExtractionUiState.Idle)
    val uiState: StateFlow<ExtractionUiState> = _uiState.asStateFlow()

    private val _selectedThumbnailIndex = MutableStateFlow(0)
    val selectedThumbnailIndex: StateFlow<Int> = _selectedThumbnailIndex.asStateFlow()

    private val _isDownloadingThumbnail = MutableStateFlow(false)
    val isDownloadingThumbnail: StateFlow<Boolean> = _isDownloadingThumbnail.asStateFlow()

    private val _events = MutableSharedFlow<ExtractorEvent>()
    val events: SharedFlow<ExtractorEvent> = _events.asSharedFlow()

    private var extractJob: Job? = null
    private var aiJob: Job? = null
    private var pendingSafBytes: ByteArray? = null

    fun onUrlInputChange(newValue: String) {
        _urlInput.value = newValue
        if (_uiState.value is ExtractionUiState.Error) {
            _uiState.value = ExtractionUiState.Idle
        }
    }

    fun clearUrlInput() {
        _urlInput.value = ""
        if (_uiState.value is ExtractionUiState.Error) {
            _uiState.value = ExtractionUiState.Idle
        }
    }

    fun toggleTheme() {
        val next = !isDarkTheme.value
        viewModelScope.launch {
            themeRepository.setDarkTheme(next)
        }
    }

    fun selectThumbnailVariant(index: Int) {
        _selectedThumbnailIndex.value = index
    }

    fun extractMetadata() {
        val raw = _urlInput.value.trim()
        val target = YouTubeUrlParser.parse(raw)
        if (target == null) {
            _uiState.value = ExtractionUiState.Error(
                message = "Please enter a valid YouTube link (watch, shorts, or youtu.be).",
                isInvalidUrl = true,
            )
            return
        }

        extractJob?.cancel()
        aiJob?.cancel()
        _selectedThumbnailIndex.value = 0

        extractJob = viewModelScope.launch {
            _uiState.value = ExtractionUiState.LoadingOEmbed
            try {
                val oEmbed = oEmbedRepository.fetchOEmbed(target.canonicalUrl)
                val variants = YouTubeUrlParser.buildThumbnails(target.videoId)
                val bestThumbnailUrl = oEmbedRepository.resolveBestThumbnailUrl(
                    variants = variants,
                    fallbackUrl = oEmbed.oEmbedThumbnailUrl,
                )

                // Match initial selected tab to whichever variant resolved as best
                val bestIndex = variants.indexOfFirst { it.url == bestThumbnailUrl }.coerceAtLeast(0)
                _selectedThumbnailIndex.value = bestIndex

                val initialMetadata = ExtractedVideoMetadata(
                    target = target,
                    oEmbed = oEmbed,
                    thumbnails = variants,
                    bestThumbnailUrl = bestThumbnailUrl,
                    aiMetadata = null,
                    isAiLoading = true,
                    aiError = null,
                )
                _uiState.value = ExtractionUiState.Ready(initialMetadata)

                fetchAiMetadata(initialMetadata)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "oEmbed extraction failed", e)
                _uiState.value = ExtractionUiState.Error(
                    message = e.localizedMessage ?: "Failed to fetch YouTube video details.",
                    isInvalidUrl = false,
                )
            }
        }
    }

    fun retryAiExtraction() {
        val currentState = _uiState.value as? ExtractionUiState.Ready ?: return
        val updated = currentState.metadata.copy(
            isAiLoading = true,
            aiError = null,
        )
        _uiState.value = ExtractionUiState.Ready(updated)
        fetchAiMetadata(updated)
    }

    private fun fetchAiMetadata(baseMetadata: ExtractedVideoMetadata) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            try {
                val aiResult = geminiRepository.extractSeoMetadata(
                    videoUrl = baseMetadata.target.canonicalUrl,
                    videoId = baseMetadata.target.videoId,
                    title = baseMetadata.oEmbed.title,
                    channelName = baseMetadata.oEmbed.channelName,
                )
                val latest = (_uiState.value as? ExtractionUiState.Ready)?.metadata ?: baseMetadata
                if (latest.target.videoId == baseMetadata.target.videoId) {
                    _uiState.value = ExtractionUiState.Ready(
                        latest.copy(
                            aiMetadata = aiResult,
                            isAiLoading = false,
                            aiError = null,
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini extraction timed out", e)
                updateAiError(
                    baseMetadata.target.videoId,
                    "AI extraction timed out. Tap Retry to fetch the description & SEO tags again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini extraction failed", e)
                updateAiError(
                    baseMetadata.target.videoId,
                    e.localizedMessage ?: "Failed to extract description & SEO tags."
                )
            }
        }
    }

    private fun updateAiError(videoId: String, message: String) {
        val latest = (_uiState.value as? ExtractionUiState.Ready)?.metadata ?: return
        if (latest.target.videoId == videoId) {
            _uiState.value = ExtractionUiState.Ready(
                latest.copy(
                    isAiLoading = false,
                    aiError = message,
                )
            )
        }
    }

    fun downloadSelectedThumbnail(variant: ThumbnailVariant) {
        val ready = _uiState.value as? ExtractionUiState.Ready ?: return
        if (_isDownloadingThumbnail.value) return

        viewModelScope.launch {
            _isDownloadingThumbnail.value = true
            try {
                val bytes = runCatching {
                    oEmbedRepository.downloadBytes(variant.url)
                }.recoverCatching {
                    // Fallback to best verified thumbnail if selected MaxRes doesn't exist for older videos
                    oEmbedRepository.downloadBytes(ready.metadata.bestThumbnailUrl)
                }.getOrThrow()

                val fileName = ThumbnailSaver.buildFileName(
                    videoId = ready.metadata.target.videoId,
                    variantLabel = variant.label,
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ThumbnailSaver.saveToMediaStore(appContext, bytes, fileName)
                    _events.emit(ExtractorEvent.ShowToast("Thumbnail saved to Pictures!"))
                } else {
                    pendingSafBytes = bytes
                    _events.emit(ExtractorEvent.RequestSafSave(fileName))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Thumbnail download failed", e)
                _events.emit(
                    ExtractorEvent.ShowToast(
                        e.localizedMessage ?: "Could not download thumbnail."
                    )
                )
            } finally {
                _isDownloadingThumbnail.value = false
            }
        }
    }

    fun onSafDocumentCreated(uri: Uri?) {
        val bytes = pendingSafBytes
        pendingSafBytes = null
        if (uri == null || bytes == null) return

        viewModelScope.launch {
            try {
                ThumbnailSaver.writeToDocumentUri(appContext, uri, bytes)
                _events.emit(ExtractorEvent.ShowToast("Thumbnail saved!"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "SAF thumbnail write failed", e)
                _events.emit(
                    ExtractorEvent.ShowToast(
                        e.localizedMessage ?: "Failed to save thumbnail."
                    )
                )
            }
        }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory {
            val appCtx = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return YouTubeExtractorViewModel(
                        appContext = appCtx,
                        oEmbedRepository = YouTubeOEmbedRepository(),
                        geminiRepository = GeminiMetadataRepository(),
                        themeRepository = ThemePreferenceRepository(appCtx),
                    ) as T
                }
            }
        }
    }
}
