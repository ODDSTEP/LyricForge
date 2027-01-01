package com.lyricforge.app.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * 嵌入写回的备份生命周期（第 3 条整改）：
 * - 备份创建失败 → 中止写回（原文件不动）；
 * - 写回失败/中断 → 副本保留且消息给出位置；
 * - 写回成功 → 副本自动删除；
 * - 不传 createBackup → 行为与 v0.5.0 一致（消息不含备份字样）。
 */
class TagWriterBackupTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun doc(timeSynced: Boolean = false): LyricDocument = LyricDocument(
        lines = listOf(
            LyricLine(text = "第一句"),
            LyricLine(text = "第二句"),
        ),
        isTimeSynced = timeSynced,
    )

    private fun deleteLoggingRef(log: MutableList<String>) = EmbedBackup.Ref(
        locationHint = "下载/LyricForge/backup/song.mp3.20270102-000000000.bak",
    ) { log.add("delete"); true }

    /** 16 字节非法音频：jaudiotagger 解析必失败，用于测写回失败路径。 */
    private fun brokenMp3(): File =
        tmp.newFile("song.mp3").apply { writeBytes(ByteArray(16)) }

    /**
     * 合法最小 MP3：无 ID3 头 + 100 帧 MPEG1 Layer III 44.1kHz 128kbps（每帧 417 字节），
     * jaudiotagger 可读取、可建默认 tag 并 commit。
     */
    private fun minimalMp3(): File = tmp.newFile("ok.mp3").apply {
        val frame = ByteArray(417)
        frame[0] = 0xFF.toByte(); frame[1] = 0xFB.toByte(); frame[2] = 0x90.toByte()
        writeBytes(ByteArray(417 * 100) { frame[it % 417] })
    }

    @Test
    fun backupCreateFailAbortsWrite() {
        val f = brokenMp3()
        var factoryCalls = 0
        val r = TagWriter.embed(f.path, doc(), writeSylt = true, createBackup = { factoryCalls++; null })
        assertEquals(1, factoryCalls)
        assertFalse(r.ok)
        assertTrue(r.message.contains("备份失败"))
        assertTrue(r.message.contains("已取消写回"))
    }

    @Test
    fun writeFailKeepsBackupAndReportsLocation() {
        val f = brokenMp3()
        val deleted = mutableListOf<String>()
        var factoryCalls = 0
        val r = TagWriter.embed(f.path, doc(), writeSylt = true, createBackup = {
            factoryCalls++; deleteLoggingRef(deleted)
        })
        assertEquals(1, factoryCalls)
        assertFalse(r.ok)
        assertTrue("副本应保留，删除日志=$deleted", deleted.isEmpty())
        assertTrue(r.message.contains("LyricForge/backup"))
        assertTrue(r.message.contains("嵌入失败"))
    }

    @Test
    fun noBackupKeepsV050Behavior() {
        val f = brokenMp3()
        val r = TagWriter.embed(f.path, doc())
        assertFalse(r.ok)
        assertFalse(r.message.contains("备份"))
        assertFalse(r.message.contains("LyricForge/backup"))
    }

    @Test
    fun writeSuccessDeletesBackup() {
        val f = minimalMp3()
        val before = f.length()
        val deleted = mutableListOf<String>()
        val r = TagWriter.embed(f.path, doc(timeSynced = false), writeSylt = true, createBackup = {
            deleteLoggingRef(deleted)
        })
        assertTrue("应写入成功: ${r.message}", r.ok)
        assertTrue("成功后副本应删除", deleted == listOf("delete"))
        val after = f.readBytes()
        assertTrue(
            "写回后应带 ID3 标签（before=$before after=${after.size}）",
            after.size > 3 && after[0] == 'I'.code.toByte() && after[1] == 'D'.code.toByte() && after[2] == '3'.code.toByte(),
        )
    }
}
