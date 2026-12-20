package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.MediaFormat
import com.example.data.MediaItemEntity

@Composable
fun AddStreamDialog(
    existing: MediaItemEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        url: String,
        format: MediaFormat,
        isLive: Boolean,
        forceTcp: Boolean,
        username: String?,
        password: String?,
        notes: String
    ) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var url by remember { mutableStateOf(existing?.uri.orEmpty()) }
    var selectedFormat by remember { mutableStateOf(existing?.format ?: MediaFormat.RTSP) }
    var isLive by remember { mutableStateOf(existing?.isLiveStream ?: true) }
    var forceTcp by remember { mutableStateOf(existing?.forceRtspTcp ?: true) }
    var username by remember { mutableStateOf(existing?.username.orEmpty()) }
    var password by remember { mutableStateOf(existing?.password.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var urlError by remember { mutableStateOf<String?>(null) }

    val quickFormats = listOf(MediaFormat.RTSP, MediaFormat.HLS, MediaFormat.MP4, MediaFormat.AVI, MediaFormat.DVD)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "Add CCTV or Video Stream" else "Edit Stream",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Camera / Video Name") },
                    placeholder = { Text("Front Gate Camera") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stream_title_input")
                )

                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        urlError = null
                        if (it.isNotBlank()) {
                            val detected = MediaFormat.detect(it, title)
                            if (detected != MediaFormat.OTHER) {
                                selectedFormat = detected
                                if (detected.isLiveProtocol) isLive = true
                            }
                        }
                    },
                    label = { Text("Stream URL (RTSP / HLS / HTTP)") },
                    placeholder = { Text("rtsp://192.168.1.100:554/stream1") },
                    isError = urlError != null,
                    supportingText = urlError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stream_url_input")
                )

                Text(
                    text = "Format",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickFormats.take(3).forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickFormats.drop(3).forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (selectedFormat == MediaFormat.RTSP || url.startsWith("rtsp", ignoreCase = true)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("User (opt)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Force RTP over TCP", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Recommended for CCTV cameras behind routers/NAT.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = forceTcp,
                            onCheckedChange = { forceTcp = it }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Checkbox(
                        checked = isLive,
                        onCheckedChange = { isLive = it }
                    )
                    Text("Treat as live CCTV / broadcast feed", style = MaterialTheme.typography.bodyMedium)
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Location / Codec Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedUrl = url.trim()
                    if (trimmedUrl.isEmpty() || !trimmedUrl.contains("://")) {
                        urlError = "Enter a valid URL starting with rtsp://, http://, https://, or content://"
                        return@Button
                    }
                    onSave(title, trimmedUrl, selectedFormat, isLive, forceTcp, username, password, notes)
                },
                modifier = Modifier.testTag("save_stream_button")
            ) {
                Text(if (existing == null) "Save Stream" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
