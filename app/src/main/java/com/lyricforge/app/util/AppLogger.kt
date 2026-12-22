package com.lyricforge.app.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 文件日志：所有关键节点写盘，出问题可导出抓日志。
 * - 私有日志：Android/data/com.lyricforge.app/files/logs/lyricforge.log
 * - 崩溃时：额外把「崩溃报告」写到手机公共「下载」目录（ LyricForge_崩溃报告.txt ），
 *   用任意文件管理器都能看到，不依赖 App 能否再次打开。
 */
object AppLogger {
    private const val LOG_FILE = "lyricforge.log"
    private const val CRASH_FILE = "crash_report.txt"
    private const val MAX_BYTES = 5 * 1024 * 1024
    private val fmt = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.getDefault())

    fun logDir(context: Context): File {
        val dir = File(context.getExternalFilesDir(null), "logs")
        dir.mkdirs()
        return dir
    }

    fun logFile(context: Context): File = File(logDir(context), LOG_FILE)
    private fun crashFile(context: Context) = File(logDir(context), CRASH_FILE)

    @Synchronized fun d(tag: String, msg: String) = write("D", tag, msg)
    @Synchronized fun i(tag: String, msg: String) = write("I", tag, msg)
    @Synchronized fun w(tag: String, msg: String) = write("W", tag, msg)
    @Synchronized fun e(tag: String, msg: String) = write("E", tag, msg)
    @Synchronized fun e(tag: String, msg: String, t: Throwable) = write("E", tag, "$msg\n${t.stackTraceToString()}")

    private fun write(level: String, tag: String, msg: String) {
        val line = "${fmt.format(Date())} $level/$tag: $msg\n"
        try {
            val f = logFileInternal ?: return
            if (f.exists() && f.length() > MAX_BYTES) f.writeText("")
            f.appendText(line)
        } catch (_: Throwable) {}
    }

    private var logFileInternal: File? = null
    fun init(context: Context) {
        logFileInternal = logFile(context.applicationContext)
        installCrashHandler(context.applicationContext)
    }

    /** 全局崩溃捕获：把堆栈写私有日志 + 公共下载目录，供下次启动或文件管理器读取。 */
    @Synchronized
    private fun installCrashHandler(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val stack = throwable.stackTraceToString()
                val report = buildString {
                    append("LyricForge 崩溃报告\n")
                    append("时间: ${fmt.format(Date())}\n")
                    append("线程: ${thread.name}\n")
                    append("异常: ${throwable.javaClass.name}\n")
                    append("信息: ${throwable.message}\n\n")
                    append(stack)
                }
                e("CRASH", "线程[${thread.name}] ${throwable.message}", throwable)
                // 1) 私有目录留一份，供「崩溃报告界面」下次启动读取
                crashFile(context).writeText(report)
                // 2) 公共下载目录留一份，用户用文件管理器直接可见
                writeToDownloads(context, report)
                phaseDone(context)
            } catch (_: Throwable) {}
            previous?.uncaughtException(thread, throwable)
        }
    }

    /** 写到公共「下载」目录（Android 10+ 用 MediaStore，低版本用公共 File），无需存储权限。 */
    private fun writeToDownloads(context: Context, content: String) {
        val name = "LyricForge_崩溃报告.txt"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cv = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                dir.mkdirs()
                File(dir, name).writeText(content)
            }
        } catch (_: Throwable) {}
    }

    /** 上次崩溃报告（无则 null），供启动界面展示 */
    @Synchronized fun readCrashReport(context: Context): String? = try {
        val f = crashFile(context)
        if (f.exists() && f.length() > 0) f.readText() else null
    } catch (_: Throwable) { null }

    /** 清除崩溃报告（用户已看过/已记录后调用） */
    @Synchronized fun clearCrashReport(context: Context) {
        try { crashFile(context).writeText("") } catch (_: Throwable) {}
    }

    @Synchronized fun readAll(context: Context): String = try {
        logFile(context).readText()
    } catch (_: Throwable) { "（日志为空或无法读取）" }

    @Synchronized fun clear(context: Context) {
        try { logFile(context).writeText("") } catch (_: Throwable) {}
    }

    private fun phaseFile(context: Context) = File(logDir(context), "phase.txt")

    @Synchronized fun phase(context: Context, name: String) {
        try { phaseFile(context).writeText("${fmt.format(Date())} PHASE $name") } catch (_: Throwable) {}
        i("Phase", "进入阶段: $name")
    }

    @Synchronized fun phaseDone(context: Context) {
        try { phaseFile(context).writeText("DONE") } catch (_: Throwable) {}
        i("Phase", "阶段完成（清除标记）")
    }

    @Synchronized fun checkUnfinishedPhase(context: Context) {
        try {
            val f = phaseFile(context)
            if (f.exists()) {
                val v = f.readText().trim()
                if (v.isNotEmpty() && v != "DONE") {
                    w("Phase", "⚠ 上次异常中断在阶段: $v")
                    f.writeText("DONE")
                }
            }
        } catch (_: Throwable) {}
    }
}
