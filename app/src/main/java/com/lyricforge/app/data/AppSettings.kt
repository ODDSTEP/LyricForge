package com.lyricforge.app.data

import android.content.Context

/**
 * 轻量设置存储（SharedPreferences）。当前只有「嵌入写回」相关开关；
 * 保持键名与默认值集中在这里，后续新增设置项继续挂在同一个对象上。
 */
object AppSettings {
    private const val FILE = "lyricforge_settings"
    private const val KEY_BACKUP_BEFORE_EMBED = "backup_before_embed"

    /** 默认值：写回用户歌曲文件前先备份原文件（防写入中断损坏，无兜底不可接受）。 */
    fun backupBeforeEmbed(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BACKUP_BEFORE_EMBED, true)

    fun setBackupBeforeEmbed(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_BACKUP_BEFORE_EMBED, value).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
