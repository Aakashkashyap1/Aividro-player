package com.example.data

object SubtitleParser {
    private val TIME_LINE_REGEX = Regex(
        """(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})"""
    )

    fun parse(rawContent: String): List<SubtitleCue> {
        val normalized = rawContent
            .replace("\uFEFF", "")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trim()
        if (normalized.isEmpty()) return emptyList()

        val blocks = normalized.split(Regex("\n\\s*\n"))
        val cues = mutableListOf<SubtitleCue>()
        var nextIndex = 1

        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty() || lines.first().startsWith("WEBVTT", ignoreCase = true)) continue
            if (lines.first().startsWith("NOTE", ignoreCase = true)) continue

            val timeIdx = lines.indexOfFirst { TIME_LINE_REGEX.containsMatchIn(it) }
            if (timeIdx == -1) continue

            val match = TIME_LINE_REGEX.find(lines[timeIdx]) ?: continue
            val startMs = toMillis(
                hours = match.groupValues[1],
                minutes = match.groupValues[2],
                seconds = match.groupValues[3],
                millis = match.groupValues[4]
            )
            val endMs = toMillis(
                hours = match.groupValues[5],
                minutes = match.groupValues[6],
                seconds = match.groupValues[7],
                millis = match.groupValues[8]
            )
            val text = lines.drop(timeIdx + 1)
                .joinToString("\n")
                .replace(Regex("<[^>]+>"), "")
                .trim()

            if (text.isNotEmpty() && endMs >= startMs) {
                val parsedId = if (timeIdx > 0) lines[timeIdx - 1].toIntOrNull() else null
                cues.add(
                    SubtitleCue(
                        index = parsedId ?: nextIndex,
                        startMs = startMs,
                        endMs = endMs,
                        originalText = text
                    )
                )
                nextIndex++
            }
        }
        return cues
    }

    fun activeCueAt(cues: List<SubtitleCue>, positionMs: Long): SubtitleCue? =
        cues.firstOrNull { positionMs in it.startMs..it.endMs }

    private fun toMillis(hours: String, minutes: String, seconds: String, millis: String): Long {
        val h = hours.trimEnd(':').toLongOrNull() ?: 0L
        val m = minutes.toLongOrNull() ?: 0L
        val s = seconds.toLongOrNull() ?: 0L
        val ms = millis.toLongOrNull() ?: 0L
        return ((h * 3600L) + (m * 60L) + s) * 1000L + ms
    }
}
