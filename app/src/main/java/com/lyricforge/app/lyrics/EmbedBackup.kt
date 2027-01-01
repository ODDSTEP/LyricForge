package com.lyricforge.app.lyrics

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.lyricforge.app.util.AppLogger
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 嵌入写回前的原文件副本（防写入中断把歌损坏且无兜底）。
 *
 * - 位置：公共「下载/LyricForge/backup/」，用户用文件管理器能直接拿到；
 *   Android 10+ 走 MediaStore.Downloads（无需存储权限），9 及以下走公共 File 写
 *   （口径与 AppLogger.writeToDownloads 一致）。
 * - 命名：`<原文件名>.<yyyyMMdd-HHmmssSSS>.bak`；
 * - 生命周期：写回成功由 TagWriter 删除副本；写回失败或进程中途被杀时保留，
 *   状态栏与日志会给出副本位置，用户可自行恢复。
 */
object EmbedBackup {
    private const val TAG = "EmbedBackup"
    private const val RELATIVE_SUBDIR = "LyricForge/backup"
    private const val BUFFER = 64 * 1024

    /** 一份副本的句柄：展示位置 + 删除动作（删除失败不影响主流程）。 */
    class Ref(val locationHint: String, val delete: () -> Boolean)

    /** 用户可见的备份目录描述（状态栏/提示里用）。 */
    const val DIR_HINT: String = "下载/LyricForge/backup"

    fun create(context: Context, src: File): Ref? = try {
        if (!src.isFile || src.length() <= 0L) {
            AppLogger.w(TAG, "备份源文件不可读: $src")
            null
        } else {
            val displayName = "${src.name}." +
                SimpleDateFormat("yyyyMMdd-HHmmssSSS", Locale.US).format(Date()) + ".bak"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                createViaMediaStore(context, src, displayName)
            } else {
                createViaFile(src, displayName)
            }
        }
    } catch (t: Throwable) {
        AppLogger.e(TAG, "创建备份失败: ${t.message}", t)
        null
    }

    private fun createViaMediaStore(context: Context, src: File, displayName: String): Ref? {
        val cv = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
            put(MediaStore.Downloads.RELATIVE_PATH,
                Environment.DIRECTORY_DOWNLOADS + "/" + RELATIVE_SUBDIR)
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
            ?: return null
        val ok = context.contentResolver.openOutputStream(uri)?.use { out ->
            src.inputStream().use { input -> input.copyTo(out, BUFFER) }
            true
        } ?: false
        if (!ok) {
            runCatching { context.contentResolver.delete(uri, null, null) }
            return null
        }
        AppLogger.i(TAG, "已创建备份: $displayName (${src.length()} 字节)")
        return Ref("$DIR_HINT/$displayName") {
            runCatching { context.contentResolver.delete(uri, null, null) }.isSuccess
        }
    }

    private fun createViaFile(src: File, displayName: String): Ref? {
        @Suppress("DEPRECATION")
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            RELATIVE_SUBDIR,
        )
        if (!dir.isDirectory && !dir.mkdirs()) return null
        val dest = File(dir, displayName)
        try {
            src.inputStream().use { input ->
                dest.outputStream().use { out -> input.copyTo(out, BUFFER) }
            }
        } catch (e: FileNotFoundException) {
            dest.delete()
            throw IOException("备份目录不可写: $dir", e)
        } catch (e: IOException) {
            dest.delete()
            throw e
        }
        AppLogger.i(TAG, "已创建备份: $displayName (${src.length()} 字节)")
        return Ref("$DIR_HINT/$displayName") { dest.delete() }
    }
}
