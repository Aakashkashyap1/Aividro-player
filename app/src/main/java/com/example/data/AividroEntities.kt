package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "media_items")
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val uri: String,
    val formatName: String,
    val isLiveStream: Boolean = false,
    val isSampleStream: Boolean = false,
    val forceRtspTcp: Boolean = false,
    val username: String? = null,
    val password: String? = null,
    val notes: String = "",
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val posterKey: String = "cinema",
    val lastPlayedAt: Long = System.currentTimeMillis(),
    val addedAt: Long = System.currentTimeMillis()
) {
    val format: MediaFormat
        get() = runCatching { MediaFormat.valueOf(formatName) }.getOrDefault(MediaFormat.detect(uri, title))

    val playbackUri: String
        get() = buildRtspUriWithAuth(uri, username, password)
}

@Entity(tableName = "translation_history")
data class TranslationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaTitle: String,
    val mode: String,
    val sourceLanguage: String,
    val targetLanguage: String,
    val sourceText: String,
    val translatedText: String,
    val createdAt: Long = System.currentTimeMillis()
)
