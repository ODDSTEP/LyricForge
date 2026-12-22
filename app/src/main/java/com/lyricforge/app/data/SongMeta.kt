package com.lyricforge.app.data

import java.io.File

/**
 * 元数据兜底：MediaStore 在没写 ID3 标签时会原样返回 "<unknown>"。
 * 这里做本地化 + 从文件名/路径反推，避免列表里出现一屏 "<unknown>"。
 */
object SongMeta {
    private val UNKNOWN = setOf(
        "", "<unknown>", "unknown", "<unknown artist>", "unknown artist",
        "未知", "未知艺术家", "未知歌手", "n/a", "null",
    )
    private val UNKNOWN_ALBUM = UNKNOWN + setOf("<unknown album>", "unknown album", "未知专辑")

    private fun clean(raw: String?, fallback: String, unknownSet: Set<String> = UNKNOWN): String {
        val v = raw?.trim().orEmpty()
        return if (v.lowercase() in unknownSet) fallback else v
    }

    data class Result(val title: String, val artist: String, val album: String, val format: String)

    /** 从 MediaStore 原始值 + 文件路径反推出可直接展示的三元组 */
    fun normalize(titleRaw: String?, artistRaw: String?, albumRaw: String?, path: String): Result {
        val file = File(path)
        val fileName = file.nameWithoutExtension.ifBlank { titleRaw.orEmpty() }
        val format = file.extension.uppercase().ifBlank { "音频" }

        val rawTitle = clean(titleRaw, fileName)
        val artistKnown = clean(artistRaw, "") != ""
        val albumKnown = clean(albumRaw, "", UNKNOWN_ALBUM) != ""

        var title = rawTitle
        var artist = clean(artistRaw, "未知歌手")
        var album = clean(albumRaw, "", UNKNOWN_ALBUM)

        if (!artistKnown) {
            val inferred = inferArtistAndTitle(rawTitle)
            artist = inferred.first
            title = inferred.second
        }
        if (!albumKnown) {
            album = file.parentFile?.name?.takeIf { it.isNotBlank() } ?: "未知专辑"
        }
        return Result(title, artist, album, format)
    }

    /** "01 - Katy Perry - California Gurls" / "008.李宗盛 - 阿宗三件事" → 歌手 + 干净标题 */
    private fun inferArtistAndTitle(raw: String): Pair<String, String> {
        val text = raw.trim()
        val dashSplit = text.split(Regex("\\s+-\\s+"), limit = 3)

        // 01 - Katy Perry - California Gurls
        if (dashSplit.size == 3 && dashSplit[0].matches(Regex("^\\d{1,4}\\s*[-.]?\\s*$"))) {
            val a = clean(dashSplit[1], "未知歌手")
            if (a != "未知歌手") return a to dashSplit[2]
        }

        var t = text
        // 008.李宗盛 / 01 天蒙光 / 01-Katy Perry
        Regex("^\\d{1,4}\\s*[.\\-]?\\s*").find(t)?.let { t = t.removeRange(it.range).trim() }
        val parts = t.split(Regex("\\s+-\\s+"), limit = 2)
        if (parts.size == 2) {
            val a = clean(parts[0], "未知歌手")
            if (a != "未知歌手") return a to parts[1]
        }
        return "未知歌手" to t.ifBlank { "未命名歌曲" }
    }
}
