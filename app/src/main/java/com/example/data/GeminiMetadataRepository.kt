package com.example.data

import android.util.Log
import com.example.model.AiSeoMetadata
import com.example.model.GroundingSource
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiMetadataRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiMetadataRepository {

    private val seoMetadataSchema = Schema.obj(
        properties = mapOf(
            "description" to Schema.string(
                description = "The exact YouTube video description retrieved via search, or an accurate comprehensive video description if only partial text is indexed."
            ),
            "tags" to Schema.array(
                items = Schema.string(),
                description = "10 to 18 relevant YouTube SEO tags and keywords associated with this video."
            ),
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = seoMetadataSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            """
            You are a YouTube Metadata & SEO Extraction assistant.
            Given a YouTube video URL, its video ID, its title, and its channel name:
            1. Use Google Search grounding to look up the exact video page, official video description, chapters/links, and topic context.
            2. Return the video's actual description (or, if the exact full description is not indexed on the web, a faithful, well-structured YouTube description reflecting the video's confirmed content and creator).
            3. Return 12 to 18 targeted YouTube SEO tags/keywords (concise single words or short phrases, no leading '#' symbols) relevant to the exact video, creator, and topic.
            """.trimIndent()
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt,
            tools = listOf(Tool.googleSearch()),
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt,
            tools = listOf(Tool.googleSearch()),
        )
    }

    suspend fun extractSeoMetadata(
        videoUrl: String,
        videoId: String,
        title: String,
        channelName: String,
    ): AiSeoMetadata {
        val prompt = """
            Extract the exact YouTube video description and SEO tags/keywords for this specific video using Google Search:
            - YouTube URL: $videoUrl
            - Video ID: $videoId
            - Title: $title
            - Channel: $channelName
        """.trimIndent()

        val (jsonText, modelUsed, sources) = runWithFallback { model, name ->
            val buffer = StringBuilder()
            val collectedSources = linkedMapOf<String, GroundingSource>()

            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
                collectGroundingSources(chunk, collectedSources)
            }

            Triple(buffer.toString(), name, collectedSources.values.toList())
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty metadata response.")
        }

        val json = JSONObject(jsonText)
        val description = json.optString("description").trim()
        val tagsJson = json.optJSONArray("tags")
        val tags = buildList {
            if (tagsJson != null) {
                for (i in 0 until tagsJson.length()) {
                    val tag = tagsJson.optString(i).trim().removePrefix("#")
                    if (tag.isNotEmpty() && !contains(tag)) {
                        add(tag)
                    }
                }
            }
        }

        if (description.isEmpty() && tags.isEmpty()) {
            throw IllegalStateException("Could not parse video description or SEO tags.")
        }

        return AiSeoMetadata(
            description = description.ifEmpty { "No description indexed for this video." },
            tags = tags,
            modelUsed = modelUsed,
            groundingSources = sources,
        )
    }

    private fun collectGroundingSources(
        response: GenerateContentResponse,
        sink: MutableMap<String, GroundingSource>,
    ) {
        val chunks = response.candidates.firstOrNull()?.groundingMetadata?.groundingChunks.orEmpty()
        for (chunk in chunks) {
            val web = chunk.web ?: continue
            val uri = web.uri ?: continue
            if (uri.isNotBlank() && !sink.containsKey(uri)) {
                sink[uri] = GroundingSource(
                    title = web.title?.takeIf { it.isNotBlank() } ?: uri,
                    url = uri,
                )
            }
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel, PRIMARY_MODEL) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, FALLBACK_MODEL) }
    }
}
