package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiTranslationService
import com.example.ai.DialogueTranslationResult
import com.example.ai.FrameTranslationResult
import com.example.data.AividroDatabase
import com.example.data.AividroRepository
import com.example.data.MediaFilter
import com.example.data.MediaFormat
import com.example.data.MediaItemEntity
import com.example.data.PlayerPreferences
import com.example.data.SubtitleCue
import com.example.data.SubtitleParser
import com.example.data.SupportedLanguages
import com.example.data.TranslationHistoryEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "AividroViewModel"

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data class Loading(val statusMessage: String = "Translating with AI...") : AiTaskState<Nothing>
    data class Streaming(val text: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class MultiViewSlot(
    val slotIndex: Int,
    val mediaId: Long? = null,
    val isMuted: Boolean = true
)

class AividroViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AividroRepository(
        context = application,
        dao = AividroDatabase.getInstance(application).aividroDao()
    )
    private val aiService = AiTranslationService()

    val allMedia: StateFlow<List<MediaItemEntity>> = repository.allMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val liveStreams: StateFlow<List<MediaItemEntity>> = repository.liveStreams
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val translationHistory: StateFlow<List<TranslationHistoryEntity>> = repository.translationHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val preferences: StateFlow<PlayerPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerPreferences())

    private val _selectedFilter = MutableStateFlow(MediaFilter.ALL)
    val selectedFilter: StateFlow<MediaFilter> = _selectedFilter.asStateFlow()

    val filteredMedia: StateFlow<List<MediaItemEntity>> = combine(allMedia, _selectedFilter) { items, filter ->
        when (filter) {
            MediaFilter.ALL -> items
            MediaFilter.CCTV -> items.filter { it.isLiveStream || it.format == MediaFormat.RTSP }
            MediaFilter.AVI -> items.filter { it.format == MediaFormat.AVI }
            MediaFilter.DVD -> items.filter { it.format == MediaFormat.DVD }
            MediaFilter.HLS -> items.filter { it.format == MediaFormat.HLS || it.format == MediaFormat.DASH }
            MediaFilter.VIDEO -> items.filter {
                it.format == MediaFormat.MP4 || it.format == MediaFormat.MKV ||
                    it.format == MediaFormat.WEBM || it.format == MediaFormat.MOV ||
                    it.format == MediaFormat.FLV || it.format == MediaFormat.MPEG_TS
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _activeMedia = MutableStateFlow<MediaItemEntity?>(null)
    val activeMedia: StateFlow<MediaItemEntity?> = _activeMedia.asStateFlow()

    private val _multiViewLayout = MutableStateFlow(2) // 1 = 1x1, 2 = 1x2, 4 = 2x2
    val multiViewLayout: StateFlow<Int> = _multiViewLayout.asStateFlow()

    private val _multiViewSlots = MutableStateFlow(
        listOf(
            MultiViewSlot(0, null, isMuted = false),
            MultiViewSlot(1, null, isMuted = true),
            MultiViewSlot(2, null, isMuted = true),
            MultiViewSlot(3, null, isMuted = true)
        )
    )
    val multiViewSlots: StateFlow<List<MultiViewSlot>> = _multiViewSlots.asStateFlow()

    // Live AI overlay subtitle state on active player
    private val _pinnedOverlaySubtitle = MutableStateFlow<String?>(null)
    val pinnedOverlaySubtitle: StateFlow<String?> = _pinnedOverlaySubtitle.asStateFlow()

    private val _pinnedOverlayLanguage = MutableStateFlow<String?>(null)
    val pinnedOverlayLanguage: StateFlow<String?> = _pinnedOverlayLanguage.asStateFlow()

    private val _subtitleCues = MutableStateFlow<List<SubtitleCue>>(emptyList())
    val subtitleCues: StateFlow<List<SubtitleCue>> = _subtitleCues.asStateFlow()

    private val _dialogueState = MutableStateFlow<AiTaskState<DialogueTranslationResult>>(AiTaskState.Idle)
    val dialogueState: StateFlow<AiTaskState<DialogueTranslationResult>> = _dialogueState.asStateFlow()

    private val _frameState = MutableStateFlow<AiTaskState<FrameTranslationResult>>(AiTaskState.Idle)
    val frameState: StateFlow<AiTaskState<FrameTranslationResult>> = _frameState.asStateFlow()

    private val _subtitleState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val subtitleState: StateFlow<AiTaskState<String>> = _subtitleState.asStateFlow()

    private val _askAiState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val askAiState: StateFlow<AiTaskState<String>> = _askAiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedDefaultsIfEmpty()
            // Pre-assign first 4 available items to Multi-View slots once seeded
            allMedia.collect { list ->
                if (list.isNotEmpty() && _multiViewSlots.value.all { it.mediaId == null }) {
                    _multiViewSlots.update { current ->
                        current.mapIndexed { idx, slot ->
                            slot.copy(mediaId = list.getOrNull(idx)?.id)
                        }
                    }
                }
            }
        }
    }

    fun setFilter(filter: MediaFilter) {
        _selectedFilter.value = filter
    }

    fun openPlayer(item: MediaItemEntity) {
        _activeMedia.value = item
        resetTransientAiStates()
        viewModelScope.launch {
            val savedId = repository.addOrUpdateMedia(item.copy(lastPlayedAt = System.currentTimeMillis()))
            if (item.id == 0L) {
                repository.getMediaById(savedId)?.let { _activeMedia.value = it }
            }
        }
    }

    fun closePlayer() {
        _activeMedia.value = null
        _pinnedOverlaySubtitle.value = null
        _pinnedOverlayLanguage.value = null
        _subtitleCues.value = emptyList()
    }

    fun resetTransientAiStates() {
        _dialogueState.value = AiTaskState.Idle
        _frameState.value = AiTaskState.Idle
        _subtitleState.value = AiTaskState.Idle
        _askAiState.value = AiTaskState.Idle
    }

    fun openLocalUri(context: Context, uri: Uri, autoOpenPlayer: Boolean = true) {
        viewModelScope.launch {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = resolveDisplayName(context, uri)
            val format = MediaFormat.detect(uri.toString(), displayName)
            val item = MediaItemEntity(
                title = displayName,
                uri = uri.toString(),
                formatName = format.name,
                isLiveStream = false,
                isSampleStream = false,
                posterKey = when (format) {
                    MediaFormat.DVD -> "harbor"
                    MediaFormat.AVI -> "harbor"
                    else -> "cinema"
                }
            )
            val id = repository.addOrUpdateMedia(item)
            val persisted = repository.getMediaById(id) ?: item.copy(id = id)
            if (autoOpenPlayer) {
                openPlayer(persisted)
            }
        }
    }

    fun addOrUpdateStream(
        existing: MediaItemEntity? = null,
        title: String,
        url: String,
        format: MediaFormat,
        isLive: Boolean,
        forceTcp: Boolean,
        username: String?,
        password: String?,
        notes: String
    ) {
        viewModelScope.launch {
            val entity = (existing ?: MediaItemEntity(title = "", uri = "", formatName = format.name)).copy(
                title = title.trim().ifEmpty { "Unnamed Stream" },
                uri = url.trim(),
                formatName = format.name,
                isLiveStream = isLive || format.isLiveProtocol,
                isSampleStream = false,
                forceRtspTcp = forceTcp,
                username = username?.trim()?.ifEmpty { null },
                password = password?.ifEmpty { null },
                notes = notes.trim(),
                posterKey = if (isLive || format == MediaFormat.RTSP) "cctv" else "cinema",
                lastPlayedAt = System.currentTimeMillis()
            )
            repository.addOrUpdateMedia(entity)
        }
    }

    fun deleteMedia(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.deleteMedia(item)
            _multiViewSlots.update { slots ->
                slots.map { if (it.mediaId == item.id) it.copy(mediaId = null) else it }
            }
        }
    }

    fun savePlaybackProgress(positionMs: Long, durationMs: Long) {
        val current = _activeMedia.value ?: return
        if (current.isLiveStream || current.id <= 0L) return
        viewModelScope.launch {
            repository.updatePlaybackProgress(current.id, positionMs, durationMs)
        }
    }

    fun toggleActiveStreamTcp() {
        val current = _activeMedia.value ?: return
        val toggled = current.copy(forceRtspTcp = !current.forceRtspTcp)
        _activeMedia.value = toggled
        viewModelScope.launch {
            repository.addOrUpdateMedia(toggled)
        }
    }

    fun toggleMediaTcp(item: MediaItemEntity) {
        viewModelScope.launch { repository.toggleRtspTcp(item) }
    }

    fun setMultiViewLayout(count: Int) {
        _multiViewLayout.value = when (count) {
            1, 2, 4 -> count
            else -> 2
        }
    }

    fun assignMultiViewSlot(slotIndex: Int, mediaId: Long) {
        _multiViewSlots.update { slots ->
            slots.map {
                if (it.slotIndex == slotIndex) it.copy(mediaId = mediaId) else it
            }
        }
    }

    fun toggleSlotMute(slotIndex: Int) {
        _multiViewSlots.update { slots ->
            slots.map {
                if (it.slotIndex == slotIndex) it.copy(isMuted = !it.isMuted) else it
            }
        }
    }

    fun clearPinnedSubtitle() {
        _pinnedOverlaySubtitle.value = null
        _pinnedOverlayLanguage.value = null
    }

    fun pinSubtitleOverlay(text: String, languageLabel: String) {
        _pinnedOverlaySubtitle.value = text
        _pinnedOverlayLanguage.value = languageLabel
    }

    fun translateDialogue(sourceText: String, targetLanguageCode: String) {
        val trimmed = sourceText.trim()
        if (trimmed.isEmpty()) {
            _dialogueState.value = AiTaskState.Error("Enter or capture some dialogue to translate.")
            return
        }
        val media = _activeMedia.value
        val lang = SupportedLanguages.byCode(targetLanguageCode)

        viewModelScope.launch {
            _dialogueState.value = AiTaskState.Loading("Translating to ${lang.name}...")
            try {
                val result = aiService.translateDialogue(
                    sourceText = trimmed,
                    targetLanguageName = lang.name,
                    videoTitle = media?.title ?: "Video"
                )
                val overlayText = result.conciseSubtitle.ifBlank { result.translation }
                if (preferences.value.autoShowTranslatedSubs && overlayText.isNotBlank()) {
                    pinSubtitleOverlay(overlayText, "${result.detectedLanguage} → ${lang.name}")
                }
                repository.saveTranslation(
                    TranslationHistoryEntity(
                        mediaTitle = media?.title ?: "Video",
                        mode = "Dialogue",
                        sourceLanguage = result.detectedLanguage,
                        targetLanguage = lang.name,
                        sourceText = trimmed,
                        translatedText = result.translation
                    )
                )
                _dialogueState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Dialogue translation timed out", e)
                _dialogueState.value = AiTaskState.Error("Translation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Dialogue translation failed", e)
                _dialogueState.value = AiTaskState.Error(e.localizedMessage ?: "Translation failed.")
            }
        }
    }

    fun translateFrame(bitmap: Bitmap, targetLanguageCode: String) {
        val media = _activeMedia.value
        val lang = SupportedLanguages.byCode(targetLanguageCode)
        viewModelScope.launch {
            _frameState.value = AiTaskState.Loading("Scanning frame & translating to ${lang.name}...")
            try {
                val result = aiService.translateVideoFrame(
                    frameBitmap = bitmap,
                    targetLanguageName = lang.name,
                    videoTitle = media?.title ?: "Video Frame"
                )
                if (result.translatedText.isNotBlank() &&
                    !result.translatedText.contains("No on-screen text detected", ignoreCase = true)
                ) {
                    pinSubtitleOverlay(result.translatedText, "Frame OCR → ${lang.name}")
                }
                repository.saveTranslation(
                    TranslationHistoryEntity(
                        mediaTitle = media?.title ?: "Video Frame",
                        mode = "Frame OCR",
                        sourceLanguage = result.detectedLanguage,
                        targetLanguage = lang.name,
                        sourceText = result.detectedText.ifBlank { "(Visual frame capture)" },
                        translatedText = buildString {
                            append(result.translatedText)
                            if (result.sceneSummary.isNotBlank()) {
                                append("\n\nScene: ${result.sceneSummary}")
                            }
                        }
                    )
                )
                _frameState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Frame OCR translation timed out", e)
                _frameState.value = AiTaskState.Error("Frame translation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Frame OCR translation failed", e)
                _frameState.value = AiTaskState.Error(e.localizedMessage ?: "Frame translation failed.")
            }
        }
    }

    fun loadAndTranslateSubtitleFile(context: Context, uri: Uri, targetLanguageCode: String) {
        val media = _activeMedia.value
        val lang = SupportedLanguages.byCode(targetLanguageCode)
        viewModelScope.launch {
            _subtitleState.value = AiTaskState.Loading("Reading subtitle file...")
            try {
                val rawText = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalStateException("Could not read the selected subtitle file.")
                }
                val cues = SubtitleParser.parse(rawText)
                if (cues.isEmpty()) {
                    _subtitleState.value = AiTaskState.Error("No valid SRT or WebVTT cues found in that file.")
                    return@launch
                }
                _subtitleCues.value = cues
                val cappedCues = cues.take(72)
                _subtitleState.value = AiTaskState.Loading("Translating 0 / ${cappedCues.size} cues to ${lang.name}...")

                val (detectedLang, translated) = aiService.translateSubtitleCues(
                    cues = cappedCues,
                    targetLanguageName = lang.name,
                    videoTitle = media?.title ?: "Video",
                    onBatchCompleted = { done, total, updated ->
                        _subtitleCues.value = updated + cues.drop(cappedCues.size)
                        _subtitleState.value = AiTaskState.Loading("Translating $done / $total cues...")
                    }
                )
                _subtitleCues.value = translated + cues.drop(cappedCues.size)
                val preview = translated.take(4).joinToString("\n") { it.translatedText ?: it.originalText }
                repository.saveTranslation(
                    TranslationHistoryEntity(
                        mediaTitle = media?.title ?: "Video",
                        mode = "Subtitle File",
                        sourceLanguage = detectedLang,
                        targetLanguage = lang.name,
                        sourceText = "${cappedCues.size} cues loaded (${resolveDisplayName(context, uri)})",
                        translatedText = preview
                    )
                )
                val suffix = if (cues.size > cappedCues.size) " (first ${cappedCues.size} of ${cues.size} cues translated)" else ""
                _subtitleState.value = AiTaskState.Success(
                    "Synced ${translated.size} cues ($detectedLang → ${lang.name})$suffix. Subtitles now play live over the video."
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Subtitle translation timed out", e)
                _subtitleState.value = AiTaskState.Error("Subtitle translation timed out. Please try a shorter file.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Subtitle translation failed", e)
                _subtitleState.value = AiTaskState.Error(e.localizedMessage ?: "Subtitle translation failed.")
            }
        }
    }

    fun askAboutVideo(question: String, targetLanguageCode: String, frameBitmap: Bitmap?) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) {
            _askAiState.value = AiTaskState.Error("Type a question about this video first.")
            return
        }
        val media = _activeMedia.value
        val lang = SupportedLanguages.byCode(targetLanguageCode)
        val transcriptContext = buildString {
            _pinnedOverlaySubtitle.value?.let { append("Pinned subtitle: $it\n") }
            val translatedCues = _subtitleCues.value.mapNotNull { it.translatedText }.take(12)
            if (translatedCues.isNotEmpty()) {
                append(translatedCues.joinToString("\n"))
            }
        }

        viewModelScope.launch {
            _askAiState.value = AiTaskState.Loading("Analyzing video with AI...")
            try {
                val reply = aiService.askAboutVideoStream(
                    question = trimmed,
                    targetLanguageName = lang.name,
                    videoTitle = media?.title ?: "Video",
                    contextTranscript = transcriptContext,
                    frameBitmap = frameBitmap,
                    onDelta = { partial ->
                        if (partial.isNotBlank()) {
                            _askAiState.value = AiTaskState.Streaming(partial)
                        }
                    }
                )
                if (reply.isNotBlank()) {
                    _askAiState.value = AiTaskState.Success(reply)
                    repository.saveTranslation(
                        TranslationHistoryEntity(
                            mediaTitle = media?.title ?: "Video",
                            mode = "Ask AI",
                            sourceLanguage = "Multimodal",
                            targetLanguage = lang.name,
                            sourceText = trimmed,
                            translatedText = reply
                        )
                    )
                } else {
                    _askAiState.value = AiTaskState.Error("AI returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Ask AI timed out", e)
                _askAiState.value = AiTaskState.Error("AI request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Ask AI failed", e)
                _askAiState.value = AiTaskState.Error(e.localizedMessage ?: "AI request failed.")
            }
        }
    }

    fun deleteTranslation(id: Long) {
        viewModelScope.launch { repository.deleteTranslation(id) }
    }

    fun clearAllTranslations() {
        viewModelScope.launch { repository.clearTranslationHistory() }
    }

    fun setTargetLanguage(code: String) {
        viewModelScope.launch { repository.setTargetLanguage(code) }
    }

    fun setSubtitleFontSize(sizeSp: Float) {
        viewModelScope.launch { repository.setSubtitleFontSize(sizeSp) }
    }

    fun setSubtitleBgOpacity(opacity: Float) {
        viewModelScope.launch { repository.setSubtitleBgOpacity(opacity) }
    }

    fun setPreferRtspTcp(preferTcp: Boolean) {
        viewModelScope.launch { repository.setPreferRtspTcp(preferTcp) }
    }

    fun setAutoShowTranslatedSubs(autoShow: Boolean) {
        viewModelScope.launch { repository.setAutoShowTranslatedSubs(autoShow) }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = cursor.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "Local Video" } ?: "Local Video"
    }
}
