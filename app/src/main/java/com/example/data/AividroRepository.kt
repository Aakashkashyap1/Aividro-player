package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aividroDataStore by preferencesDataStore(name = "aividro_settings")

data class PlayerPreferences(
    val defaultTargetLanguageCode: String = "en",
    val subtitleFontSizeSp: Float = 17f,
    val subtitleBgOpacity: Float = 0.78f,
    val preferRtspTcp: Boolean = true,
    val autoShowTranslatedSubs: Boolean = true
)

class AividroRepository(
    private val context: Context,
    private val dao: AividroDao
) {
    private object Keys {
        val TARGET_LANG = stringPreferencesKey("target_lang")
        val SUB_FONT_SIZE = floatPreferencesKey("sub_font_size")
        val SUB_BG_OPACITY = floatPreferencesKey("sub_bg_opacity")
        val PREFER_RTSP_TCP = booleanPreferencesKey("prefer_rtsp_tcp")
        val AUTO_SHOW_SUBS = booleanPreferencesKey("auto_show_subs")
    }

    val allMedia: Flow<List<MediaItemEntity>> = dao.observeAllMedia()
    val liveStreams: Flow<List<MediaItemEntity>> = dao.observeLiveStreams()
    val translationHistory: Flow<List<TranslationHistoryEntity>> = dao.observeTranslations()

    val preferences: Flow<PlayerPreferences> = context.aividroDataStore.data.map { prefs ->
        PlayerPreferences(
            defaultTargetLanguageCode = prefs[Keys.TARGET_LANG] ?: "en",
            subtitleFontSizeSp = prefs[Keys.SUB_FONT_SIZE] ?: 17f,
            subtitleBgOpacity = prefs[Keys.SUB_BG_OPACITY] ?: 0.78f,
            preferRtspTcp = prefs[Keys.PREFER_RTSP_TCP] ?: true,
            autoShowTranslatedSubs = prefs[Keys.AUTO_SHOW_SUBS] ?: true
        )
    }

    suspend fun seedDefaultsIfEmpty() {
        val removedBroken = dao.deleteSamplesMatching("%commondatastorage.googleapis.com/gtv-videos-bucket/%")
        if (dao.countMedia() == 0 || removedBroken > 0) {
            for (sample in AividroDatabase.DEFAULT_PUBLIC_SAMPLES) {
                if (dao.getMediaByUri(sample.uri) == null) {
                    dao.insertMedia(sample)
                }
            }
        }
    }

    suspend fun addOrUpdateMedia(item: MediaItemEntity): Long {
        val existing = dao.getMediaByUri(item.uri)
        return if (existing != null && item.id == 0L) {
            val updated = existing.copy(
                title = item.title,
                formatName = item.formatName,
                lastPlayedAt = System.currentTimeMillis()
            )
            dao.updateMedia(updated)
            updated.id
        } else if (item.id != 0L) {
            dao.updateMedia(item)
            item.id
        } else {
            dao.insertMedia(item)
        }
    }

    suspend fun getMediaById(id: Long): MediaItemEntity? = dao.getMediaById(id)

    suspend fun deleteMedia(item: MediaItemEntity) = dao.deleteMedia(item)

    suspend fun updatePlaybackProgress(id: Long, positionMs: Long, durationMs: Long) {
        if (id > 0L) {
            dao.updateProgress(id, positionMs.coerceAtLeast(0L), durationMs.coerceAtLeast(0L), System.currentTimeMillis())
        }
    }

    suspend fun toggleRtspTcp(item: MediaItemEntity) {
        dao.updateMedia(item.copy(forceRtspTcp = !item.forceRtspTcp))
    }

    suspend fun saveTranslation(entry: TranslationHistoryEntity) {
        dao.insertTranslation(entry)
    }

    suspend fun deleteTranslation(id: Long) {
        dao.deleteTranslationById(id)
    }

    suspend fun clearTranslationHistory() {
        dao.clearAllTranslations()
    }

    suspend fun setTargetLanguage(code: String) {
        context.aividroDataStore.edit { it[Keys.TARGET_LANG] = code }
    }

    suspend fun setSubtitleFontSize(sizeSp: Float) {
        context.aividroDataStore.edit { it[Keys.SUB_FONT_SIZE] = sizeSp.coerceIn(13f, 28f) }
    }

    suspend fun setSubtitleBgOpacity(opacity: Float) {
        context.aividroDataStore.edit { it[Keys.SUB_BG_OPACITY] = opacity.coerceIn(0.25f, 0.95f) }
    }

    suspend fun setPreferRtspTcp(preferTcp: Boolean) {
        context.aividroDataStore.edit { it[Keys.PREFER_RTSP_TCP] = preferTcp }
    }

    suspend fun setAutoShowTranslatedSubs(autoShow: Boolean) {
        context.aividroDataStore.edit { it[Keys.AUTO_SHOW_SUBS] = autoShow }
    }
}
