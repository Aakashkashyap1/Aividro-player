package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.SubtitleCue
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "AiTranslationService"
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
    "deadline exceeded"
)

data class DialogueTranslationResult(
    val detectedLanguage: String,
    val translation: String,
    val conciseSubtitle: String,
    val nuanceNote: String
)

data class FrameTranslationResult(
    val detectedText: String,
    val detectedLanguage: String,
    val translatedText: String,
    val sceneSummary: String
)

class AiTranslationService {

    private val subtitleBatchSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.string(description = "Detected source language name"),
            "cues" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "index" to Schema.integer(description = "Original cue index"),
                        "translated" to Schema.string(description = "Natural translated subtitle line")
                    )
                ),
                description = "Translated subtitle cues matching original indices"
            )
        )
    )

    private val frameSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.string(description = "Detected language on screen, or None"),
            "detectedText" to Schema.string(description = "Exact text spotted in the video frame"),
            "translatedText" to Schema.string(description = "Translation of spotted text into target language"),
            "sceneSummary" to Schema.string(description = "One-sentence description of what is visible in the frame")
        )
    )

    private val dialogueSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.string(description = "Detected source language name"),
            "translation" to Schema.string(description = "Full faithful natural translation"),
            "conciseSubtitle" to Schema.string(description = "Short 1-2 line subtitle suitable for overlaying on video"),
            "nuanceNote" to Schema.string(description = "Brief note on tone, slang, or pronunciation")
        )
    )

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 4096
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTextModel by lazy { createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackTextModel by lazy { createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val primaryDialogueModel by lazy { createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, dialogueSchema, 4096) }
    private val fallbackDialogueModel by lazy { createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, dialogueSchema, 4096) }

    private val primaryFrameModel by lazy { createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, frameSchema, 4096) }
    private val fallbackFrameModel by lazy { createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, frameSchema, 4096) }

    private val primarySubtitleModel by lazy { createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, subtitleBatchSchema, 8192) }
    private val fallbackSubtitleModel by lazy { createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, subtitleBatchSchema, 8192) }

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
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun translateDialogue(
        sourceText: String,
        targetLanguageName: String,
        videoTitle: String
    ): DialogueTranslationResult {
        val prompt = """
            You are Aividro Player's live video subtitle translator.
            Video title: "$videoTitle"
            Target language: $targetLanguageName
            Translate the following foreign dialogue accurately and naturally into $targetLanguageName.
            Provide a concise subtitle version (max 90 chars) for overlaying on the video player.

            Dialogue:
            $sourceText
        """.trimIndent()

        val jsonText = runWithFallback(primaryDialogueModel, fallbackDialogueModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val json = JSONObject(jsonText)
        return DialogueTranslationResult(
            detectedLanguage = json.optString("detectedLanguage", "Auto-detected"),
            translation = json.optString("translation", "").trim(),
            conciseSubtitle = json.optString("conciseSubtitle", "").trim(),
            nuanceNote = json.optString("nuanceNote", "").trim()
        )
    }

    suspend fun translateVideoFrame(
        frameBitmap: Bitmap,
        targetLanguageName: String,
        videoTitle: String
    ): FrameTranslationResult {
        val scaled = scaleBitmapSafely(frameBitmap, maxDimension = 1280)
        val prompt = content {
            image(scaled)
            text(
                """
                You are Aividro Player's visual frame translator for movies, DVD videos, and CCTV feeds.
                Video title: "$videoTitle"
                Target language: $targetLanguageName

                Inspect this captured video frame:
                1. Read any foreign-language hardcoded subtitles, signs, labels, news tickers, license plates, or CCTV timestamps visible on screen.
                2. Translate that text naturally into $targetLanguageName. If no text is visible, write "No on-screen text detected" for detectedText and translatedText.
                3. Give a brief 1-sentence scene summary in $targetLanguageName.
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback(primaryFrameModel, fallbackFrameModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val json = JSONObject(jsonText)
        return FrameTranslationResult(
            detectedLanguage = json.optString("detectedLanguage", "Auto-detected"),
            detectedText = json.optString("detectedText", "").trim(),
            translatedText = json.optString("translatedText", "").trim(),
            sceneSummary = json.optString("sceneSummary", "").trim()
        )
    }

    suspend fun translateSubtitleCues(
        cues: List<SubtitleCue>,
        targetLanguageName: String,
        videoTitle: String,
        onBatchCompleted: (completedCount: Int, totalCount: Int, updatedCues: List<SubtitleCue>) -> Unit
    ): Pair<String, List<SubtitleCue>> {
        val working = cues.toMutableList()
        val batchSize = 24
        var detectedLanguage = "Auto-detected"

        var start = 0
        while (start < working.size) {
            val end = (start + batchSize).coerceAtMost(working.size)
            val batch = working.subList(start, end)
            val cuePayload = JSONArray()
            batch.forEach { cue ->
                cuePayload.put(
                    JSONObject()
                        .put("index", cue.index)
                        .put("text", cue.originalText)
                )
            }

            val prompt = """
                Translate these video subtitle cues for "$videoTitle" into $targetLanguageName.
                Preserve each cue's exact integer "index". Keep translations concise and natural for on-screen reading.

                Input cues JSON:
                $cuePayload
            """.trimIndent()

            val jsonText = runWithFallback(primarySubtitleModel, fallbackSubtitleModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            val response = JSONObject(jsonText)
            val lang = response.optString("detectedLanguage").trim()
            if (lang.isNotEmpty()) detectedLanguage = lang

            val translatedArray = response.optJSONArray("cues") ?: JSONArray()
            val translationMap = mutableMapOf<Int, String>()
            for (i in 0 until translatedArray.length()) {
                val obj = translatedArray.optJSONObject(i) ?: continue
                translationMap[obj.optInt("index")] = obj.optString("translated").trim()
            }

            for (pos in start until end) {
                val cue = working[pos]
                val translated = translationMap[cue.index]
                if (!translated.isNullOrBlank()) {
                    working[pos] = cue.copy(translatedText = translated)
                }
            }
            onBatchCompleted(end, working.size, working.toList())
            start = end
        }
        return detectedLanguage to working.toList()
    }

    suspend fun askAboutVideoStream(
        question: String,
        targetLanguageName: String,
        videoTitle: String,
        contextTranscript: String,
        frameBitmap: Bitmap?,
        onDelta: (String) -> Unit
    ): String {
        val promptContent = content {
            if (frameBitmap != null) {
                image(scaleBitmapSafely(frameBitmap, maxDimension = 1024))
            }
            text(
                """
                You are Aividro Player's AI video assistant.
                Reply clearly in $targetLanguageName.
                Video: "$videoTitle"
                ${if (contextTranscript.isNotBlank()) "Recent translated context:\n$contextTranscript\n" else ""}
                User question: $question
                """.trimIndent()
            )
        }

        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onDelta(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    private fun scaleBitmapSafely(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxOf(width, height).toFloat()
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
