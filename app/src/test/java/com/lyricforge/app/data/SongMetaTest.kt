package com.lyricforge.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SongMetaTest {

    @Test
    fun unknownArtistInferredFromFileName() {
        val m = SongMeta.normalize("<unknown>", "<unknown>", "<unknown>", "/sdcard/Music/008.李宗盛 - 阿宗三件事.mp3")
        assertEquals("阿宗三件事", m.title)
        assertEquals("李宗盛", m.artist)
        assertEquals("Music", m.album)
        assertEquals("MP3", m.format)
    }

    @Test
    fun numberedDashTitleInferred() {
        val m = SongMeta.normalize("01 - Katy Perry - California Gurls", "<unknown>", "", "/sdcard/欧美流行/01 - Katy Perry - California Gurls.flac")
        assertEquals("California Gurls", m.title)
        assertEquals("Katy Perry", m.artist)
        assertEquals("欧美流行", m.album)
        assertEquals("FLAC", m.format)
    }

    @Test
    fun noArtistKeepsCleanTitle() {
        val m = SongMeta.normalize("01 伴侣", "<unknown>", "CD1", "/sdcard/伴侣/01 伴侣.wav")
        assertEquals("伴侣", m.title)
        assertEquals("未知歌手", m.artist)
        assertEquals("CD1", m.album)
        assertEquals("WAV", m.format)
    }

    @Test
    fun knownMetadataUntouched() {
        val m = SongMeta.normalize("一诺千年", "阿杜", "一诺千年", "/sdcard/一诺千年.mp3")
        assertEquals("一诺千年", m.title)
        assertEquals("阿杜", m.artist)
        assertEquals("一诺千年", m.album)
    }
}
