package com.lyricforge.app.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 解析器回归测试：验证 LRC / 增强 LRC / YRC 的时间轴口径（移植自锤子音乐已验证实现） */
class LyricParserTest {

    @Test
    fun parseStandardLrc() {
        val text = """
            [ar:歌手]
            [ti:歌名]
            [00:01.50]第一句
            [00:03.20]第二句
            [00:05.00]第三句
        """.trimIndent()
        val doc = LyricParser.parse(text)!!
        assertTrue(doc.isTimeSynced)
        assertEquals(3, doc.lines.size)
        assertEquals(1500L, doc.lines[0].startMs!!)
        assertEquals("第一句", doc.lines[0].text)
        assertEquals(3200L, doc.lines[1].startMs!!)
    }

    @Test
    fun parseEnhancedLrcWordSync() {
        val text = "[00:01.00]<00:01.00>我<00:01.50>爱<00:02.00>你"
        val doc = LyricParser.parse(text)!!
        assertTrue(doc.isWordSynced)
        assertEquals("我爱你", doc.lines[0].text)
        assertEquals(3, doc.lines[0].tokens.size)
        assertEquals(1000L, doc.lines[0].tokens[0].startMs)
        assertEquals(1500L, doc.lines[0].tokens[1].startMs)
        assertEquals(2000L, doc.lines[0].tokens[1].endMs!!) // 后一个时间戳即本字结束
        assertEquals(null, doc.lines[0].tokens[2].endMs) // 末字无后续时间戳，endMs 为 null
    }

    @Test
    fun parseYrc() {
        val text = "[1000,2000](1000,500)我(1500,500)爱"
        val doc = LyricParser.parse(text)!!
        assertTrue(doc.isWordSynced)
        assertEquals("我爱", doc.lines[0].text)
        assertEquals(1000L, doc.lines[0].tokens[0].startMs)
        assertEquals(1500L, doc.lines[0].tokens[0].endMs!!)
    }

    @Test
    fun parseOffset() {
        val text = "[offset:500]\n[00:01.00]你好"
        val doc = LyricParser.parse(text)!!
        assertEquals(1500L, doc.lines[0].startMs!!)
    }

    @Test
    fun exportEnhancedLrcRoundTrip() {
        val doc = LyricDocument(
            lines = listOf(
                LyricLine("我爱你", 1000L, listOf(
                    LyricToken("我", 1000L, 1500L),
                    LyricToken("爱", 1500L, 2000L),
                    LyricToken("你", 2000L, 2500L),
                )),
            ),
            isTimeSynced = true,
        )
        val lrc = LyricParser.toEnhancedLrc(doc)
        val reparsed = LyricParser.parse(lrc)!!
        assertTrue(reparsed.isWordSynced)
        assertEquals("我爱你", reparsed.lines[0].text)
        assertEquals(3, reparsed.lines[0].tokens.size)
    }
}
