package com.lyricforge.app.lyrics

import kotlin.math.max

/**
 * 歌词文本解析器：支持标准 LRC、增强型 LRC（逐字）、YRC（QQ音乐逐字）。
 *
 * 逻辑移植自锤子音乐 LyricsTextParser.kt（已在真机验证），保持同一套时间轴口径，
 * 保证本工具导出的文本能被锤子音乐正确渲染。
 */
object LyricParser {
    private val LrcTimestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val EnhancedLrcTimestampRegex = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>""")
    private val LrcOffsetRegex = Regex("""^\[offset:([+-]?\d+)]$""", RegexOption.IGNORE_CASE)
    private val LrcMetadataRegex = Regex(
        """^\[(ar|al|ti|by|offset|re|ve|la|length):.*]$""",
        RegexOption.IGNORE_CASE,
    )
    private val YrcLineRegex = Regex("""^\[(\d+),(\d+)](.*)$""")
    private val YrcTokenRegex = Regex("""\((\d+),(\d+)(?:,\d+)?\)([^()]*)""")

    fun parse(rawText: String?): LyricDocument? = parseDocument(rawText)

    private fun parseDocument(rawText: String?): LyricDocument? {
        val normalized = normalize(rawText)
        if (normalized.isEmpty()) return null

        var offsetMs = 0L
        val timedLines = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<String>()

        normalized.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                plainLines += ""
                return@forEach
            }
            LrcOffsetRegex.matchEntire(trimmed)?.let { match ->
                offsetMs = match.groupValues[1].toLongOrNull() ?: offsetMs
                return@forEach
            }
            if (LrcMetadataRegex.matches(trimmed)) return@forEach

            parseYrcLine(trimmed, offsetMs)?.let { line ->
                timedLines += line
                return@forEach
            }

            val timestamps = LrcTimestampRegex.findAll(trimmed).toList()
            val withoutLrc = LrcTimestampRegex.replace(trimmed, "")
            val enhanced = parseEnhancedLine(withoutLrc, offsetMs)
            if (timestamps.isNotEmpty() || enhanced != null) {
                val text = enhanced?.text ?: stripInline(withoutLrc).trim()
                timestamps.forEach { m ->
                    timedLines += LyricLine(
                        text = text,
                        startMs = max(0L, parseTimestamp(m) + offsetMs),
                        tokens = enhanced?.tokens.orEmpty(),
                    )
                }
                if (timestamps.isEmpty() && enhanced != null) timedLines += enhanced
                return@forEach
            }
            plainLines += stripInline(trimmed).trim()
        }

        if (timedLines.isNotEmpty()) {
            return LyricDocument(
                lines = normalizeLines(timedLines.sortedBy { it.startMs ?: Long.MAX_VALUE }),
                isTimeSynced = true,
            )
        }

        val normalizedPlain = normalizeLines(plainLines.map { LyricLine(text = it) })
        if (normalizedPlain.isEmpty()) return null
        return LyricDocument(lines = normalizedPlain, isTimeSynced = false)
    }

    private fun parseEnhancedLine(raw: String, offsetMs: Long): LyricLine? {
        val matches = EnhancedLrcTimestampRegex.findAll(raw).toList()
        if (matches.isEmpty()) return null
        val tokens = matches.mapIndexedNotNull { index, match ->
            val textStart = match.range.last + 1
            val textEnd = matches.getOrNull(index + 1)?.range?.first ?: raw.length
            val tokenText = raw.substring(textStart, textEnd)
            if (tokenText.isEmpty()) return@mapIndexedNotNull null
            val start = max(0L, parseTimestamp(match) + offsetMs)
            val end = matches.getOrNull(index + 1)?.let { max(0L, parseTimestamp(it) + offsetMs) }
            LyricToken(text = tokenText, startMs = start, endMs = end)
        }.trimDisplayTokens()
        val text = tokens.joinToString("") { it.text }.trim()
        if (text.isBlank()) return null
        return LyricLine(text = text, startMs = tokens.firstOrNull()?.startMs, tokens = tokens)
    }

    private fun parseYrcLine(raw: String, offsetMs: Long): LyricLine? {
        val lineMatch = YrcLineRegex.matchEntire(raw) ?: return null
        val lineStart = lineMatch.groupValues[1].toLongOrNull() ?: return null
        val lineDuration = lineMatch.groupValues[2].toLongOrNull() ?: 0L
        val body = lineMatch.groupValues[3]
        val tokens = YrcTokenRegex.findAll(body).mapNotNull { m ->
            val rawStart = m.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            val duration = m.groupValues[2].toLongOrNull() ?: 0L
            val tokenText = m.groupValues[3]
            if (tokenText.isEmpty()) return@mapNotNull null
            val start = (if (rawStart >= lineStart) rawStart else lineStart + rawStart)
            LyricToken(
                text = tokenText,
                startMs = max(0L, start + offsetMs),
                endMs = max(0L, start + duration + offsetMs),
            )
        }.toList().trimDisplayTokens()
        val text = if (tokens.isNotEmpty()) tokens.joinToString("") { it.text }.trim()
                   else YrcTokenRegex.replace(body, "").trim()
        if (text.isBlank()) return null
        val lineStartMs = max(0L, lineStart + offsetMs)
        return LyricLine(
            text = text,
            startMs = lineStartMs,
            tokens = tokens.ifEmpty {
                listOf(LyricToken(text, lineStartMs, max(0L, lineStart + lineDuration + offsetMs)))
            },
        )
    }

    private fun List<LyricToken>.trimDisplayTokens(): List<LyricToken> =
        dropWhile { it.text.isBlank() }.dropLastWhile { it.text.isBlank() }

    private fun stripInline(raw: String): String =
        EnhancedLrcTimestampRegex.replace(YrcTokenRegex.replace(raw, ""), "")

    private fun normalizeLines(lines: List<LyricLine>): List<LyricLine> {
        if (lines.isEmpty()) return emptyList()
        val result = mutableListOf<LyricLine>()
        lines.forEach { line ->
            val t = line.text.trim()
            if (t.isEmpty()) {
                if (result.isNotEmpty() && result.last().text.isNotBlank()) {
                    result += line.copy(text = "", tokens = emptyList())
                }
            } else {
                result += line.copy(text = t)
            }
        }
        while (result.firstOrNull()?.text?.isBlank() == true) result.removeAt(0)
        while (result.lastOrNull()?.text?.isBlank() == true) result.removeAt(result.lastIndex)
        return result
    }

    private fun normalize(raw: String?): String = raw
        ?.replace("\uFEFF", "")
        ?.replace("\u0000", "")
        ?.replace(Regex("(?i)<br\\s*/?>"), "\n")
        ?.replace("\r\n", "\n")
        ?.replace('\r', '\n')
        ?.trim()
        .orEmpty()

    private fun parseTimestamp(m: MatchResult): Long {
        val min = m.groupValues[1].toLongOrNull() ?: 0L
        val sec = m.groupValues[2].toLongOrNull() ?: 0L
        val frac = m.groupValues.getOrNull(3).orEmpty()
        val fracMs = when (frac.length) {
            0 -> 0L
            1 -> frac.toLong() * 100L
            2 -> frac.toLong() * 10L
            else -> frac.take(3).toLong()
        }
        return min * 60_000L + sec * 1_000L + fracMs
    }

    /** 生成标准 LRC（行级）+ 增强型 LRC 逐字（同一行内嵌 <mm:ss.xx>），供 USLT 写入 */
    fun toEnhancedLrc(doc: LyricDocument): String {
        val sb = StringBuilder()
        doc.lines.forEach { line ->
            val start = line.startMs ?: 0L
            sb.append('[').append(fmtLrc(start)).append(']')
            if (line.tokens.isNotEmpty()) {
                line.tokens.forEach { token ->
                    sb.append('<').append(fmtLrc(token.startMs)).append('>').append(token.text)
                }
            } else {
                sb.append(line.text)
            }
            sb.append('\n')
        }
        return sb.toString().trim()
    }

    /** 生成纯标准 LRC（行级），跨播放器兼容性最好 */
    fun toPlainLrc(doc: LyricDocument): String {
        val sb = StringBuilder()
        doc.lines.forEach { line ->
            val start = line.startMs ?: 0L
            sb.append('[').append(fmtLrc(start)).append(']').append(line.text).append('\n')
        }
        return sb.toString().trim()
    }

    private fun fmtLrc(ms: Long): String {
        val totalCs = max(0L, ms) / 10
        val min = totalCs / 6000
        val sec = (totalCs / 100) % 60
        val cs = totalCs % 100
        return "%02d:%02d.%02d".format(min, sec, cs)
    }
}
