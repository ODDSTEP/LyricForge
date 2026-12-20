package com.lyricforge.app.lyrics

/**
 * 歌词数据模型。
 *
 * 与锤子音乐 EmbeddedLyrics 同构：行级时间戳 + 可选逐字 token。
 * 逐字 token 带 endTimestampMs，用于「某字加快/某句跳转」的精确微调。
 */
data class LyricToken(
    val text: String,
    val startMs: Long,
    val endMs: Long? = null,
)

data class LyricLine(
    val text: String,
    val startMs: Long? = null,
    val tokens: List<LyricToken> = emptyList(),
    /** 行结束时间（VAD 分段的段尾 / 用户填空的时间窗），不写进 LRC，仅编辑器用 */
    val endMs: Long? = null,
) {
    val isWordSynced: Boolean get() = tokens.isNotEmpty()
}

data class LyricDocument(
    val lines: List<LyricLine>,
    val isTimeSynced: Boolean,
) {
    val isWordSynced: Boolean get() = lines.any { it.isWordSynced }
}

/** 歌词来源（只保留手写与人声分段两种） */
enum class LyricSource(val label: String) {
    MANUAL("手动"),
    VAD("人声分段"),
}
