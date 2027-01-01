package com.lyricforge.app.lyrics

import android.util.Log
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.id3.AbstractID3v2Tag
import org.jaudiotagger.tag.id3.ID3v24Frame
import org.jaudiotagger.tag.id3.framebody.FrameBodySYLT
import java.io.File
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/**
 * 把歌词写回音频文件本体，让其它播放器也能读到并对轴。
 *
 * - USLT（FieldKey.LYRICS）：写「标准 LRC + 增强型 LRC 逐字」文本，跨播放器兼容性最好；
 *   锤子音乐能读增强型逐字，别的播放器至少能读行级滚动。
 * - SYLT（ID3v2 同步歌词帧）：contentType=1 歌词、timestampFormat=2 毫秒，逐音节时间戳。
 *   这是标准「自带字幕」帧，AIMP 等播放器可直接读。
 *
 * DFF/DSD/DST 等 jaudiotagger 不支持写的容器跳过，如实返回失败。
 */
object TagWriter {
    private const val TAG = "TagWriter"

    data class EmbedResult(val ok: Boolean, val message: String)

    /** 仅这些扩展名可写回文件（与锤子音乐 SongTagEditor 一致） */
    private val WritableExtensions = setOf(
        "mp3", "flac", "m4a", "m4b", "mp4", "m4p", "ogg", "oga", "opus", "wav", "wma",
        "aif", "aiff", "aifc", "dsf", "aax", "aac",
    )

    fun isSupported(fileName: String): Boolean =
        fileName.substringAfterLast('.', "").lowercase() in WritableExtensions

    /**
     * 嵌入歌词。
     * @param path 音频文件真实路径
     * @param doc 校对后的歌词文档
     * @param writeSylt 是否同时写 SYLT 逐音节帧（仅 ID3v2 容器有效，MP4/FLAC 无此帧）
     * @param createBackup 写回前备份原文件的工厂（传 null 则不备份）。备份创建失败时
     *   中止写回；写回成功自动删除副本，失败或中断时保留并在消息里给出副本位置，
     *   用户可在文件管理器用副本恢复原文件。
     */
    fun embed(
        path: String,
        doc: LyricDocument,
        writeSylt: Boolean = true,
        createBackup: ((File) -> EmbedBackup.Ref?)? = null,
    ): EmbedResult {
        val file = File(path)
        if (!file.exists()) return EmbedResult(false, "文件不存在: $path")
        if (!isSupported(file.name)) {
            return EmbedResult(false, "容器不支持写回标签: ${file.name.substringAfterLast('.')}")
        }

        var backup: EmbedBackup.Ref? = null
        if (createBackup != null) {
            backup = createBackup(file) ?: return EmbedResult(
                false,
                "原文件备份失败，已取消写回。可在设置页关闭「嵌入前备份」后重试",
            )
        }

        return try {
            val result = embedTag(file, doc, writeSylt)
            if (!result.ok) {
                return EmbedResult(false, result.message + backupKeepHint(backup))
            }
            backup?.delete()
            result
        } catch (e: Throwable) {
            Log.w(TAG, "嵌入失败: ${e.message}")
            EmbedResult(false, "嵌入失败: ${e.message ?: "未知错误"}" + backupKeepHint(backup))
        }
    }

    /** 写回失败/异常时提示副本位置（副本保留，供恢复）。 */
    private fun backupKeepHint(backup: EmbedBackup.Ref?): String =
        backup?.let { "。写回未生效，原文件已备份到 ${it.locationHint}，可用文件管理器恢复" } ?: ""

    /** 原有的标签写入实现（v0.5.0 口径不动），供 embed 编制备份生命周期。 */
    private fun embedTag(file: File, doc: LyricDocument, writeSylt: Boolean): EmbedResult {
        return try {
            val audioFile = AudioFileIO.read(file)
            var tag = audioFile.tag
            // 注意：必须用 tagOrCreateAndSetDefault。getTagOrCreateDefault 只创建对象不挂回文件，
            // 对原本无标签的歌曲 commit 会静默跳过（JVM 实测：41700 字节文件前后零变化），
            // 这正是 v0.5.0「嵌入成功但其它播放器读不到」的根因。
            if (tag == null) tag = audioFile.tagOrCreateAndSetDefault
            if (tag == null) return EmbedResult(false, "无法创建标签")

            // 1) USLT：标准 LRC + 增强逐字，作为跨播放器主通道
            val lrcText = LyricParser.toEnhancedLrc(doc)
            tag.setField(FieldKey.LYRICS, lrcText.trim())

            // 2) SYLT：ID3v2 同步歌词帧（仅 v2.3/v2.4 tag 支持）
            var syltWritten = false
            if (writeSylt && tag is AbstractID3v2Tag && doc.isTimeSynced) {
                runCatching {
                    val syltBytes = buildSyltPayload(doc)
                    val body = FrameBodySYLT(
                        3,        // UTF-8
                        "eng",    // 语言
                        2,        // 时间戳格式：毫秒
                        1,        // 内容类型：歌词
                        "LyricForge",
                        syltBytes,
                    )
                    val frame = ID3v24Frame("SYLT")
                    frame.body = body
                    tag.setFrame(frame)
                    syltWritten = true
                }.onFailure { Log.w(TAG, "SYLT 写入失败（USLT 已写）: ${it.message}") }
            }

            audioFile.commit()
            val detail = if (syltWritten) "USLT + SYLT 已写入" else "USLT 已写入（SYLT 不适用于此容器）"
            Log.i(TAG, "歌词已嵌入: ${file.name} (${doc.lines.size} 行, $detail)")
            EmbedResult(true, detail)
        } catch (e: Throwable) {
            Log.w(TAG, "嵌入失败: ${e.message}")
            EmbedResult(false, "嵌入失败: ${e.message ?: "未知错误"}")
        }
    }

    /**
     * 构造 SYLT payload：每个音节 = UTF-8 文本 + 0x00 + 4 字节大端毫秒时间戳。
     * 行尾用换行符（时间戳取下一行起点或本行末字），保持时间顺序。
     */
    private fun buildSyltPayload(doc: LyricDocument): ByteArray {
        val out = ByteArrayOutputStream()
        val lines = doc.lines.filter { it.startMs != null }
        var cursorMs = 0L // 保证时间戳严格非递减（ID3 SYLT 要求按时间排序）
        lines.forEachIndexed { index, line ->
            val tokens = if (line.tokens.isNotEmpty()) line.tokens
                         else listOf(LyricToken(line.text, line.startMs ?: 0L))
            val nextLineStart = lines.getOrNull(index + 1)?.startMs
            tokens.forEach { token ->
                out.write(token.text.toByteArray(StandardCharsets.UTF_8))
                out.write(0) // UTF-8 字符串的同步分隔符
                // ID3 SYLT 时间戳标记该文本「开始显示」的时刻
                val ts = maxOf(token.startMs, cursorMs)
                writeTimestamp(out, ts)
                cursorMs = ts
            }
            // 行尾换行：独立 sync，时间戳取下一行起点，且不小于上一个 token
            val newlineTs = maxOf(nextLineStart ?: (cursorMs + 1L), cursorMs + 1L)
            "\n".toByteArray(StandardCharsets.UTF_8).let { out.write(it) }
            out.write(0)
            writeTimestamp(out, newlineTs)
            cursorMs = newlineTs
        }
        return out.toByteArray()
    }

    private fun writeTimestamp(out: ByteArrayOutputStream, ms: Long) {
        val v = ms.coerceIn(0, 0xFFFFFFFFL).toInt()
        out.write((v ushr 24) and 0xFF)
        out.write((v ushr 16) and 0xFF)
        out.write((v ushr 8) and 0xFF)
        out.write(v and 0xFF)
    }

    /** 读取文件里已嵌入的 LRC 文本，用于回显 */
    fun readEmbedded(path: String): String? = try {
        val file = File(path)
        if (!file.exists()) null
        else AudioFileIO.read(file).tag?.getFirst(FieldKey.LYRICS)?.takeIf { it.isNotBlank() }
    } catch (_: Throwable) { null }
}
