package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MediaItemEntity::class, TranslationHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AividroDatabase : RoomDatabase() {
    abstract fun aividroDao(): AividroDao

    companion object {
        @Volatile
        private var INSTANCE: AividroDatabase? = null

        fun getInstance(context: Context): AividroDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AividroDatabase::class.java,
                    "aividro_player.db"
                ).build().also { INSTANCE = it }
            }

        val DEFAULT_PUBLIC_SAMPLES: List<MediaItemEntity> = listOf(
            MediaItemEntity(
                title = "Big Buck Bunny (Live HLS)",
                uri = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                formatName = MediaFormat.HLS.name,
                isLiveStream = true,
                isSampleStream = true,
                notes = "Verified public HLS adaptive stream (.m3u8) for CCTV & Multi-View testing.",
                posterKey = "cctv",
                lastPlayedAt = System.currentTimeMillis() - 60_000L
            ),
            MediaItemEntity(
                title = "Sintel Trailer (Open MP4)",
                uri = "https://media.w3.org/2010/05/sintel/trailer.mp4",
                formatName = MediaFormat.MP4.name,
                isLiveStream = false,
                isSampleStream = true,
                notes = "Verified W3C public MP4 — ideal for testing playback & AI subtitles.",
                durationMs = 52_000L,
                posterKey = "cinema",
                lastPlayedAt = System.currentTimeMillis() - 120_000L
            ),
            MediaItemEntity(
                title = "Tears of Steel (HD HLS)",
                uri = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
                formatName = MediaFormat.HLS.name,
                isLiveStream = true,
                isSampleStream = true,
                notes = "Verified public HD HLS stream for multi-feed monitoring & frame OCR.",
                posterKey = "harbor",
                lastPlayedAt = System.currentTimeMillis() - 180_000L
            ),
            MediaItemEntity(
                title = "Tears of Steel (DASH H.264)",
                uri = "https://storage.googleapis.com/wvmedia/clear/h264/tears/tears.mpd",
                formatName = MediaFormat.DASH.name,
                isLiveStream = false,
                isSampleStream = true,
                notes = "Verified public adaptive MPEG-DASH (.mpd) H.264 test stream.",
                durationMs = 734_000L,
                posterKey = "cinema",
                lastPlayedAt = System.currentTimeMillis() - 240_000L
            ),
            MediaItemEntity(
                title = "Big Buck Bunny (MP4)",
                uri = "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
                formatName = MediaFormat.MP4.name,
                isLiveStream = false,
                isSampleStream = true,
                notes = "Verified lightweight ExoPlayer sample MP4 for quad Multi-View.",
                durationMs = 596_000L,
                posterKey = "harbor",
                lastPlayedAt = System.currentTimeMillis() - 300_000L
            )
        )
    }
}
