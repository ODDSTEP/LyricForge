package com.lyricforge.app.data

import android.content.Context
import android.net.Uri
import android.provider.MediaStore

/** 设备上的一首歌曲 */
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val format: String,
    val path: String,
    val durationMs: Long,
    val uri: Uri,
)

/** 用 MediaStore 扫描设备音频文件（复用锤子音乐同款数据源口径） */
object SongRepository {
    fun scan(context: Context): List<Song> {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.IS_MUSIC,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        val sort = "${MediaStore.Audio.Media.TITLE} ASC"
        val result = mutableListOf<Song>()
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection, selection, null, sort,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val path = cursor.getString(dataCol) ?: continue
                val meta = SongMeta.normalize(
                    titleRaw = cursor.getString(titleCol),
                    artistRaw = cursor.getString(artistCol),
                    albumRaw = cursor.getString(albumCol),
                    path = path,
                )
                result += Song(
                    id = id,
                    title = meta.title,
                    artist = meta.artist,
                    album = meta.album,
                    format = meta.format,
                    path = path,
                    durationMs = cursor.getLong(durCol),
                    uri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString()),
                )
            }
        }
        return result
    }
}
