package com.example.data

import java.util.Locale

enum class MediaFormat(val label: String, val isLiveProtocol: Boolean = false) {
    RTSP("RTSP", true),
    HLS("HLS", true),
    DASH("DASH", true),
    MP4("MP4"),
    MKV("MKV"),
    AVI("AVI"),
    DVD("DVD/VOB"),
    MPEG_TS("MPEG-TS"),
    FLV("FLV"),
    WEBM("WEBM"),
    MOV("MOV"),
    OTHER("VIDEO");

    companion object {
        fun detect(uri: String, displayName: String = ""): MediaFormat {
            val lower = "$displayName $uri".lowercase(Locale.ROOT)
            return when {
                uri.lowercase(Locale.ROOT).startsWith("rtsp://") ||
                    uri.lowercase(Locale.ROOT).startsWith("rtsps://") -> RTSP
                lower.contains(".m3u8") || lower.contains("hls") -> HLS
                lower.contains(".mpd") -> DASH
                lower.contains(".avi") -> AVI
                lower.contains(".vob") || lower.contains(".ifo") || lower.contains(".iso") ||
                    lower.contains(".mpg") || lower.contains(".mpeg") || lower.contains("dvd") -> DVD
                lower.contains(".mkv") -> MKV
                lower.contains(".ts") || lower.contains(".m2ts") -> MPEG_TS
                lower.contains(".flv") -> FLV
                lower.contains(".webm") -> WEBM
                lower.contains(".mov") -> MOV
                lower.contains(".mp4") || lower.contains(".m4v") -> MP4
                else -> OTHER
            }
        }
    }
}

enum class MediaFilter(val label: String) {
    ALL("All"),
    CCTV("CCTV"),
    AVI("AVI"),
    DVD("DVD"),
    HLS("HLS"),
    VIDEO("MP4/MKV")
}

data class SubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val originalText: String,
    val translatedText: String? = null
)

data class TargetLanguage(
    val code: String,
    val name: String,
    val nativeName: String
)

object SupportedLanguages {
    val ALL: List<TargetLanguage> = listOf(
        TargetLanguage("en", "English", "English"),
        TargetLanguage("hi", "Hindi", "हिन्दी"),
        TargetLanguage("es", "Spanish", "Español"),
        TargetLanguage("fr", "French", "Français"),
        TargetLanguage("de", "German", "Deutsch"),
        TargetLanguage("ja", "Japanese", "日本語"),
        TargetLanguage("ko", "Korean", "한국어"),
        TargetLanguage("zh", "Chinese (Simplified)", "简体中文"),
        TargetLanguage("ar", "Arabic", "العربية"),
        TargetLanguage("ru", "Russian", "Русский"),
        TargetLanguage("pt", "Portuguese", "Português"),
        TargetLanguage("it", "Italian", "Italiano"),
        TargetLanguage("tr", "Turkish", "Türkçe"),
        TargetLanguage("id", "Indonesian", "Bahasa Indonesia"),
        TargetLanguage("bn", "Bengali", "বাংলা"),
        TargetLanguage("ta", "Tamil", "தமிழ்"),
        TargetLanguage("ur", "Urdu", "اردو"),
        TargetLanguage("th", "Thai", "ไทย")
    )

    fun byCode(code: String): TargetLanguage =
        ALL.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ALL.first()
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun buildRtspUriWithAuth(rawUrl: String, username: String?, password: String?): String {
    val trimmed = rawUrl.trim()
    if (username.isNullOrBlank() || !trimmed.startsWith("rtsp", ignoreCase = true)) {
        return trimmed
    }
    if (trimmed.contains("@")) return trimmed
    val schemeEnd = trimmed.indexOf("://")
    if (schemeEnd == -1) return trimmed
    val scheme = trimmed.substring(0, schemeEnd + 3)
    val rest = trimmed.substring(schemeEnd + 3)
    val creds = if (!password.isNullOrBlank()) "$username:$password" else username
    return "$scheme$creds@$rest"
}
