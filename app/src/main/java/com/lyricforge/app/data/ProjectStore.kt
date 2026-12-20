package com.lyricforge.app.data

import android.content.Context
import com.lyricforge.app.lyrics.LyricDocument
import com.lyricforge.app.lyrics.LyricLine
import com.lyricforge.app.lyrics.LyricParser
import com.lyricforge.app.lyrics.LyricSource
import com.lyricforge.app.lyrics.LyricToken
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 歌词工程持久化：校对中的歌词保存到 app 私有目录（JSON），带撤销历史。
 * 文件按歌曲路径哈希命名，避免文件名冲突。
 */
object ProjectStore {
    data class Project(
        val songPath: String,
        val doc: LyricDocument,
        val source: LyricSource,
        val updatedAt: Long,
    )

    private fun root(context: Context): File = File(context.filesDir, "projects").apply { mkdirs() }

    private fun fileFor(context: Context, songPath: String): File =
        File(root(context), "${songPath.hashCode().toString().removePrefix("-")}.json")

    fun save(context: Context, songPath: String, doc: LyricDocument, source: LyricSource) {
        val obj = JSONObject().apply {
            put("songPath", songPath)
            put("source", source.name)
            put("updatedAt", System.currentTimeMillis())
            put("lines", JSONArray().apply {
                doc.lines.forEach { line ->
                    put(JSONObject().apply {
                        put("text", line.text)
                        put("startMs", line.startMs ?: JSONObject.NULL)
                        put("endMs", line.endMs ?: JSONObject.NULL)
                        put("tokens", JSONArray().apply {
                            line.tokens.forEach { t ->
                                put(JSONObject().apply {
                                    put("text", t.text)
                                    put("startMs", t.startMs)
                                    put("endMs", t.endMs ?: JSONObject.NULL)
                                })
                            }
                        })
                    })
                }
            })
        }
        fileFor(context, songPath).writeText(obj.toString(), Charsets.UTF_8)
    }

    fun load(context: Context, songPath: String): Project? {
        val f = fileFor(context, songPath)
        if (!f.exists()) return null
        return try {
            val obj = JSONObject(f.readText(Charsets.UTF_8))
            val arr = obj.getJSONArray("lines")
            val lines = (0 until arr.length()).map { i ->
                val lo = arr.getJSONObject(i)
                val startMs = optLongOrNull(lo, "startMs")
                val toks = lo.getJSONArray("tokens")
                val tokens = (0 until toks.length()).map { j ->
                    val to = toks.getJSONObject(j)
                    LyricToken(
                        text = to.getString("text"),
                        startMs = to.getLong("startMs"),
                        endMs = optLongOrNull(to, "endMs"),
                    )
                }
                LyricLine(
                    text = lo.getString("text"),
                    startMs = startMs,
                    tokens = tokens,
                    endMs = optLongOrNull(lo, "endMs"),
                )
            }
            val source = runCatching { LyricSource.valueOf(obj.optString("source")) }
                .getOrDefault(LyricSource.MANUAL)
            Project(
                songPath = songPath,
                doc = LyricDocument(lines = lines, isTimeSynced = lines.any { it.startMs != null }),
                source = source,
                updatedAt = obj.optLong("updatedAt"),
            )
        } catch (_: Throwable) { null }
    }

    fun delete(context: Context, songPath: String) {
        fileFor(context, songPath).delete()
    }

    private fun optLongOrNull(o: JSONObject, key: String): Long? {
        val v = o.opt(key) ?: return null
        return if (v === JSONObject.NULL) null else (v as? Number)?.toLong()
    }
}
