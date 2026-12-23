package com.example.data.repository

import com.example.data.model.LyricLine

object LyricsParser {

    private val lrcLineRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")

    /**
     * Parses raw LRC or plain text into LyricLine items.
     */
    fun parseRawText(raw: String): Pair<Boolean, List<LyricLine>> {
        val rawLines = raw.lines()
        val syncedLines = mutableListOf<LyricLine>()
        for (line in rawLines) {
            val match = lrcLineRegex.find(line.trim())
            if (match != null) {
                val min = match.groupValues[1].toLongOrNull() ?: 0L
                val sec = match.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = match.groupValues[3]
                val millis = when (fracStr.length) {
                    0 -> 0L
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    else -> fracStr.take(3).toLongOrNull() ?: 0L
                }
                val text = match.groupValues[4].trim()
                if (text.isNotEmpty()) {
                    syncedLines.add(LyricLine(min * 60_000L + sec * 1000L + millis, text))
                }
            }
        }
        if (syncedLines.isNotEmpty()) {
            return true to syncedLines.sortedBy { it.timestampMs ?: 0L }
        }
        val plain = rawLines.map { it.trim() }.filter { it.isNotEmpty() }.map { LyricLine(null, it) }
        return false to plain
    }

    fun serialize(lines: List<LyricLine>): String {
        return lines.joinToString("\n") { line ->
            val ts = line.timestampMs?.toString() ?: ""
            "$ts|${line.text.replace("\n", " ")}"
        }
    }

    fun deserialize(serialized: String): List<LyricLine> {
        if (serialized.isBlank()) return emptyList()
        return serialized.lines().mapNotNull { row ->
            val sep = row.indexOf('|')
            if (sep < 0) return@mapNotNull LyricLine(null, row)
            val ts = row.substring(0, sep).toLongOrNull()
            val text = row.substring(sep + 1)
            if (text.isBlank()) null else LyricLine(ts, text)
        }
    }
}
