package com.example.hardware

import com.example.data.SrtCue

object SrtParser {

    private val timingRegex = Regex(
        """(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})"""
    )
    private val tagRegex = Regex("""<[^>]+>|\{\\[^}]+\}""")

    fun parse(rawContent: String): List<SrtCue> {
        val normalized = rawContent.replace("\uFEFF", "").replace("\r\n", "\n").replace('\r', '\n')
        val blocks = normalized.split(Regex("""\n{2,}"""))
        val cues = mutableListOf<SrtCue>()
        var idx = 1

        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            if (lines.first().startsWith("WEBVTT", ignoreCase = true) ||
                lines.first().startsWith("NOTE", ignoreCase = true)
            ) {
                continue
            }

            val timingLineIdx = lines.indexOfFirst { timingRegex.containsMatchIn(it) }
            if (timingLineIdx < 0) continue

            val match = timingRegex.find(lines[timingLineIdx]) ?: continue
            val startMs = parseTimestampMs(
                hoursRaw = match.groupValues[1],
                minRaw = match.groupValues[2],
                secRaw = match.groupValues[3],
                msRaw = match.groupValues[4]
            )
            val endMs = parseTimestampMs(
                hoursRaw = match.groupValues[5],
                minRaw = match.groupValues[6],
                secRaw = match.groupValues[7],
                msRaw = match.groupValues[8]
            )

            val text = lines.drop(timingLineIdx + 1)
                .joinToString(" ")
                .replace(tagRegex, "")
                .replace(Regex("""\s+"""), " ")
                .trim()

            if (text.isNotEmpty() && endMs >= startMs) {
                cues.add(SrtCue(index = idx++, startMs = startMs, endMs = endMs, text = text))
            }
        }
        return cues
    }

    private fun parseTimestampMs(
        hoursRaw: String,
        minRaw: String,
        secRaw: String,
        msRaw: String
    ): Long {
        val hours = hoursRaw.removeSuffix(":").toLongOrNull() ?: 0L
        val mins = minRaw.toLongOrNull() ?: 0L
        val secs = secRaw.toLongOrNull() ?: 0L
        val ms = msRaw.toLongOrNull() ?: 0L
        return ((hours * 3600L) + (mins * 60L) + secs) * 1000L + ms
    }
}
