package com.lyricforge.app.util

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 文件日志：所有关键节点写盘，出问题可导出抓日志。
 * 日志位置：外部私有目录 Android/data/com.lyricforge.app/files/logs/
 * 界面「导出日志」按钮会把日志文件分享出去。
 */
object AppLogger {
    private const val LOG_FILE = "lyricforge.log"
    private const val MAX_BYTES = 5 * 1024 * 1024 // 单文件 5MB，超出则截断重开
    private val fmt = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.getDefault())
    private data class Entry(val level: String, val tag: String, val msg: String)

    fun logDir(context: Context): File {
        val dir = File(context.getExternalFilesDir(null), "logs")
        dir.mkdirs()
        return dir
    }

    fun logFile(context: Context): File = File(logDir(context), LOG_FILE)

    @Synchronized
    fun d(tag: String, msg: String) = write("D", tag, msg)

    @Synchronized
    fun i(tag: String, msg: String) = write("I", tag, msg)

    @Synchronized
    fun w(tag: String, msg: String) = write("W", tag, msg)

    @Synchronized
    fun e(tag: String, msg: String) = write("E", tag, msg)

    @Synchronized
    fun e(tag: String, msg: String, throwable: Throwable) =
        write("E", tag, "$msg\n${throwable.stackTraceToString()}")

    private fun write(level: String, tag: String, msg: String) {
        val line = "${fmt.format(Date())} $level/$tag: $msg\n"
        try {
            val f = logFileInternal ?: return
            if (f.exists() && f.length() > MAX_BYTES) f.writeText("")
            f.appendText(line)
        } catch (_: Throwable) { /* 日志失败不能影响主流程 */ }
    }

    /** 在 Application/Activity 初始化时调用，注入 context 拿到文件路径 */
    private var logFileInternal: File? = null
    fun init(context: Context) { logFileInternal = logFile(context.applicationContext) }

    /** 读取全部日志（用于界面导出） */
    @Synchronized
    fun readAll(context: Context): String = try {
        logFile(context).readText()
    } catch (_: Throwable) { "（日志为空或无法读取）" }

    /** 清空日志 */
    @Synchronized
    fun clear(context: Context) {
        try { logFile(context).writeText("") } catch (_: Throwable) {}
    }

    /**
     * 阶段标记：native 崩溃（SIGSEGV）Kotlin 抓不到，日志会戛然而止。
     * 每进入一个关键阶段写 phase，完成后写 DONE；下次启动检测未完成阶段即可定位崩溃点。
     */
    private fun phaseFile(context: Context) = File(logDir(context), "phase.txt")

    @Synchronized
    fun phase(context: Context, name: String) {
        try { phaseFile(context).writeText("${fmt.format(Date())} PHASE $name") } catch (_: Throwable) {}
        i("Phase", "进入阶段: $name")
    }

    @Synchronized
    fun phaseDone(context: Context) {
        try { phaseFile(context).writeText("DONE") } catch (_: Throwable) {}
        i("Phase", "阶段完成（清除标记）")
    }

    /** 启动时调用：若上次阶段未 DONE，说明上次异常中断，写进日志 */
    @Synchronized
    fun checkUnfinishedPhase(context: Context) {
        try {
            val f = phaseFile(context)
            if (f.exists()) {
                val v = f.readText().trim()
                if (v.isNotEmpty() && v != "DONE") {
                    w("Phase", "⚠ 检测到上次异常中断在阶段: $v（native 崩溃或进程被杀）")
                    f.writeText("DONE")
                }
            }
        } catch (_: Throwable) {}
    }
}
