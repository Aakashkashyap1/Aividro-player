package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AividroDao {
    @Query("SELECT * FROM media_items ORDER BY lastPlayedAt DESC, addedAt DESC")
    fun observeAllMedia(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE isLiveStream = 1 ORDER BY addedAt DESC")
    fun observeLiveStreams(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getMediaById(id: Long): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE uri = :uri LIMIT 1")
    suspend fun getMediaByUri(uri: String): MediaItemEntity?

    @Query("SELECT COUNT(*) FROM media_items")
    suspend fun countMedia(): Int

    @Query("DELETE FROM media_items WHERE isSampleStream = 1 AND uri LIKE :uriPattern")
    suspend fun deleteSamplesMatching(uriPattern: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(item: MediaItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMedia(items: List<MediaItemEntity>)

    @Update
    suspend fun updateMedia(item: MediaItemEntity)

    @Delete
    suspend fun deleteMedia(item: MediaItemEntity)

    @Query("UPDATE media_items SET lastPositionMs = :positionMs, durationMs = :durationMs, lastPlayedAt = :playedAt WHERE id = :id")
    suspend fun updateProgress(id: Long, positionMs: Long, durationMs: Long, playedAt: Long)

    @Query("SELECT * FROM translation_history ORDER BY createdAt DESC LIMIT 100")
    fun observeTranslations(): Flow<List<TranslationHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTranslation(entry: TranslationHistoryEntity): Long

    @Query("DELETE FROM translation_history WHERE id = :id")
    suspend fun deleteTranslationById(id: Long)

    @Query("DELETE FROM translation_history")
    suspend fun clearAllTranslations()
}
