package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ai.DialogueTranslationResult
import com.example.ai.FrameTranslationResult
import com.example.data.SupportedLanguages
import com.example.ui.AiTaskState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiTranslateSheet(
    videoTitle: String,
    targetLanguageCode: String,
    onSelectTargetLanguage: (String) -> Unit,
    dialogueState: AiTaskState<DialogueTranslationResult>,
    frameState: AiTaskState<FrameTranslationResult>,
    subtitleState: AiTaskState<String>,
    askAiState: AiTaskState<String>,
    subtitleCueCount: Int,
    onTranslateDialogue: (String) -> Unit,
    onCaptureFrame: () -> Bitmap?,
    onTranslateFrame: (Bitmap) -> Unit,
    onPickSubtitleFile: (Uri) -> Unit,
    onAskAboutVideo: (String, Bitmap?) -> Unit,
    onPinSubtitle: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    val targetLang = SupportedLanguages.byCode(targetLanguageCode)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "AI Video Translator",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = videoTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close AI Translator")
                }
            }

            // Target language strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "To:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SupportedLanguages.ALL.forEach { lang ->
                    FilterChip(
                        selected = targetLanguageCode == lang.code,
                        onClick = { onSelectTargetLanguage(lang.code) },
                        label = { Text(lang.name, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Speech/Text", style = MaterialTheme.typography.labelLarge) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Frame OCR", style = MaterialTheme.typography.labelLarge) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("SRT/VTT", style = MaterialTheme.typography.labelLarge) }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Ask AI", style = MaterialTheme.typography.labelLarge) }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> DialogueTranslateTab(
                        targetLangName = targetLang.name,
                        state = dialogueState,
                        onTranslate = onTranslateDialogue,
                        onPin = onPinSubtitle
                    )
                    1 -> FrameOcrTab(
                        targetLangName = targetLang.name,
                        state = frameState,
                        onCaptureFrame = onCaptureFrame,
                        onTranslateFrame = onTranslateFrame,
                        onPin = onPinSubtitle
                    )
                    2 -> SubtitleFileTab(
                        targetLangName = targetLang.name,
                        cueCount = subtitleCueCount,
                        state = subtitleState,
                        onPickFile = onPickSubtitleFile
                    )
                    3 -> AskAiTab(
                        targetLangName = targetLang.name,
                        state = askAiState,
                        onCaptureFrame = onCaptureFrame,
                        onAsk = onAskAboutVideo
                    )
                }
            }
        }
    }
}

@Composable
private fun DialogueTranslateTab(
    targetLangName: String,
    state: AiTaskState<DialogueTranslationResult>,
    onTranslate: (String) -> Unit,
    onPin: (String, String) -> Unit
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var speechNote by remember { mutableStateOf<String?>(null) }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(Unit) {
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    fun startVoiceCapture() {
        val recognizer = speechRecognizer ?: run {
            speechNote = "Speech recognition is not available on this device. Type or paste dialogue below."
            return
        }
        speechNote = "Listening to audio... speak or hold near speaker."
        isListening = true
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }
            override fun onError(error: Int) {
                isListening = false
                speechNote = "Could not hear clear speech (error $error). You can type dialogue instead."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val captured = matches?.firstOrNull().orEmpty()
                if (captured.isNotBlank()) {
                    inputText = captured
                    speechNote = null
                    onTranslate(captured)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) inputText = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.startListening(intent)
    }

    val micDeniedMsg = stringResource(R.string.mic_permission_denied)
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            speechNote = micDeniedMsg
        }
    }

    OutlinedTextField(
        value = inputText,
        onValueChange = { inputText = it },
        label = { Text("Foreign dialogue or spoken line") },
        placeholder = { Text("Paste or capture any language...") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_dialogue_input")
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = {
                if (isListening) {
                    speechRecognizer?.stopListening()
                    isListening = false
                } else {
                    val hasPerm = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPerm) startVoiceCapture()
                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            modifier = Modifier
                .weight(1f)
                .testTag("ai_mic_button")
        ) {
            Icon(
                imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(if (isListening) "Stop" else "Listen")
        }

        Button(
            onClick = { onTranslate(inputText) },
            enabled = inputText.isNotBlank() && state !is AiTaskState.Loading,
            modifier = Modifier
                .weight(1f)
                .testTag("ai_translate_button")
        ) {
            Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Translate")
        }
    }

    speechNote?.let { note ->
        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
    }

    when (state) {
        is AiTaskState.Loading -> LoadingBanner(state.statusMessage)
        is AiTaskState.Error -> ErrorBanner(state.message)
        is AiTaskState.Success -> {
            val res = state.data
            ResultCard(
                badge = "${res.detectedLanguage} → $targetLangName",
                mainText = res.translation,
                secondaryText = if (res.nuanceNote.isNotBlank()) "Note: ${res.nuanceNote}" else null,
                onPinClick = {
                    val sub = res.conciseSubtitle.ifBlank { res.translation }
                    onPin(sub, "${res.detectedLanguage} → $targetLangName")
                }
            )
        }
        else -> Unit
    }
}

@Composable
private fun FrameOcrTab(
    targetLangName: String,
    state: AiTaskState<FrameTranslationResult>,
    onCaptureFrame: () -> Bitmap?,
    onTranslateFrame: (Bitmap) -> Unit,
    onPin: (String, String) -> Unit
) {
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }

    Text(
        text = "Capture the live video frame to translate burned-in foreign subtitles, signs, news tickers, or CCTV text/timestamps.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    previewBitmap?.let { bmp ->
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "Captured video frame",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
        )
    }

    Button(
        onClick = {
            val captured = onCaptureFrame()
            if (captured != null) {
                previewBitmap = captured
                captureError = null
                onTranslateFrame(captured)
            } else {
                captureError = "Frame capture is ready once video frames are rendering. Wait a second and try again."
            }
        },
        enabled = state !is AiTaskState.Loading,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_capture_frame_button")
    ) {
        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Scan Current Frame → $targetLangName")
    }

    captureError?.let { ErrorBanner(it) }

    when (state) {
        is AiTaskState.Loading -> LoadingBanner(state.statusMessage)
        is AiTaskState.Error -> ErrorBanner(state.message)
        is AiTaskState.Success -> {
            val res = state.data
            ResultCard(
                badge = "FRAME · ${res.detectedLanguage} → $targetLangName",
                mainText = res.translatedText,
                secondaryText = buildString {
                    if (res.detectedText.isNotBlank()) append("Detected: ${res.detectedText}")
                    if (res.sceneSummary.isNotBlank()) {
                        if (isNotEmpty()) append("\n")
                        append("Scene: ${res.sceneSummary}")
                    }
                },
                onPinClick = { onPin(res.translatedText, "Frame → $targetLangName") }
            )
        }
        else -> Unit
    }
}

@Composable
private fun SubtitleFileTab(
    targetLangName: String,
    cueCount: Int,
    state: AiTaskState<String>,
    onPickFile: (Uri) -> Unit
) {
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickFile(uri)
    }

    Text(
        text = "Load any .SRT or .VTT subtitle file from your device. Gemini translates cues into $targetLangName and syncs them directly over the playing video.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Button(
        onClick = { filePicker.launch(arrayOf("*/*")) },
        enabled = state !is AiTaskState.Loading,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_pick_subtitle_button")
    ) {
        Icon(Icons.Filled.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Pick .SRT / .VTT & Translate")
    }

    if (cueCount > 0) {
        Text(
            text = "$cueCount subtitle cues loaded on player timeline.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.tertiary
        )
    }

    when (state) {
        is AiTaskState.Loading -> LoadingBanner(state.statusMessage)
        is AiTaskState.Error -> ErrorBanner(state.message)
        is AiTaskState.Success -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.tertiaryContainer)
                    .padding(14.dp)
            ) {
                Text(
                    text = state.data,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
        else -> Unit
    }
}

@Composable
private fun AskAiTab(
    targetLangName: String,
    state: AiTaskState<String>,
    onCaptureFrame: () -> Bitmap?,
    onAsk: (String, Bitmap?) -> Unit
) {
    var question by remember { mutableStateOf("") }

    OutlinedTextField(
        value = question,
        onValueChange = { question = it },
        label = { Text("Ask about this video or CCTV scene") },
        placeholder = { Text("What is happening on screen?") },
        minLines = 2,
        maxLines = 3,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_ask_input")
    )

    Button(
        onClick = { onAsk(question, onCaptureFrame()) },
        enabled = question.isNotBlank() && state !is AiTaskState.Loading,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_ask_button")
    ) {
        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Ask AI (Reply in $targetLangName)")
    }

    when (state) {
        is AiTaskState.Loading -> LoadingBanner(state.statusMessage)
        is AiTaskState.Streaming -> StreamingBanner(state.text)
        is AiTaskState.Error -> ErrorBanner(state.message)
        is AiTaskState.Success -> StreamingBanner(state.data)
        else -> Unit
    }
}

@Composable
private fun LoadingBanner(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary
        )
        Text(text = message, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(14.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

@Composable
private fun StreamingBanner(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ResultCard(
    badge: String,
    mainText: String,
    secondaryText: String?,
    onPinClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedButton(onClick = onPinClick) {
                Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Pin on Video", style = MaterialTheme.typography.labelSmall)
            }
        }
        Text(
            text = mainText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (!secondaryText.isNullOrBlank()) {
            Text(
                text = secondaryText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
