package com.example.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import com.example.data.MediaFormat
import com.example.data.MediaItemEntity

object MediaPlayerHelper {

    private const val PLAYER_USER_AGENT = "AividroPlayer/1.0 (Linux; Android) Media3ExoPlayer"

    @OptIn(UnstableApi::class)
    private fun createDataSourceFactory(context: Context): DefaultDataSource.Factory {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(PLAYER_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
        return DefaultDataSource.Factory(context, httpFactory)
    }

    @OptIn(UnstableApi::class)
    fun buildPlayer(
        context: Context,
        lowLatencyMode: Boolean = false
    ): ExoPlayer {
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)

        val mediaSourceFactory = DefaultMediaSourceFactory(
            createDataSourceFactory(context),
            extractorsFactory
        )

        val loadControl = if (lowLatencyMode) {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(1_500, 8_000, 500, 1_000)
                .build()
        } else {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(15_000, 50_000, 1_500, 3_000)
                .build()
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, !lowLatencyMode)
            .setHandleAudioBecomingNoisy(!lowLatencyMode)
            .build()
    }

    @OptIn(UnstableApi::class)
    fun prepareMedia(
        player: ExoPlayer,
        item: MediaItemEntity,
        preferRtspTcp: Boolean,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true
    ) {
        val resolvedUri = item.playbackUri
        val mediaItem = MediaItem.fromUri(Uri.parse(resolvedUri))
        val isRtsp = resolvedUri.startsWith("rtsp://", ignoreCase = true) ||
            resolvedUri.startsWith("rtsps://", ignoreCase = true)

        if (isRtsp) {
            val useTcp = item.forceRtspTcp || preferRtspTcp
            val rtspSource = RtspMediaSource.Factory()
                .setForceUseRtpTcp(useTcp)
                .setTimeoutMs(8_000L)
                .createMediaSource(mediaItem)
            player.setMediaSource(rtspSource)
        } else {
            player.setMediaItem(mediaItem, if (item.isLiveStream) C.TIME_UNSET else startPositionMs)
        }
        player.playWhenReady = autoPlay
        player.prepare()
    }

    @OptIn(UnstableApi::class)
    fun explainPlaybackError(error: PlaybackException, item: MediaItemEntity): String {
        val format = item.format
        val cause = error.cause
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Unable to connect to the stream. Check your network, camera IP, or RTSP port."
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
                val statusCode = (cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
                val codeSuffix = if (statusCode != null) " (HTTP $statusCode)" else ""
                when (statusCode) {
                    401 -> "Authentication required$codeSuffix. Check the stream username and password."
                    403 -> "Access denied by stream server$codeSuffix. The URL may have expired or blocked playback."
                    404 -> "Stream not found on server$codeSuffix. Verify the link path is correct."
                    else -> "Stream server returned an HTTP error$codeSuffix. Verify the URL and login credentials."
                }
            }
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                when (format) {
                    MediaFormat.AVI ->
                        "This AVI file uses a legacy codec/container layout not supported by your device's hardware extractor. Try remuxing to MP4/MKV (H.264/AAC) or use AI Translate on its subtitle/transcript."
                    MediaFormat.DVD ->
                        "Encrypted DVD/ISO menus cannot be decoded directly by Android MediaCodec. Open individual unencrypted .VOB/.MPG video segments instead."
                    else ->
                        "Unsupported container format (${format.label}). Android Media3 plays MP4, MKV, WebM, MPEG-TS, MPEG-PS, FLV, HLS, DASH, and H.264 RTSP natively."
                }
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
                "This video's codec profile exceeds your device's built-in MediaCodec decoder. If this is an RTSP CCTV camera, set the camera sub-stream to H.264 + AAC."
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
                "Media stream header could not be parsed. For RTSP cameras behind a router/NAT, toggle Force RTP/TCP and retry."
            else ->
                error.localizedMessage ?: "Playback failed (code ${error.errorCodeName})."
        }
    }
}
