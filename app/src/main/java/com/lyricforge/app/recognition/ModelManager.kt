package com.lyricforge.app.recognition

import android.content.Context
import com.lyricforge.app.util.AppLogger
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * 模型管理器：只保留人声检测 VAD 模型（silero_vad.onnx，629KB），内置在 APK 的 assets/models/vad/。
 * 语音识别（ASR）与强制对齐（FA）模型已全部移除，不联网、无下载。
 *
 * Android 的 assets 条目没有真实文件系统路径，native 库无法直接读，
 * 因此首次使用时把 assets 里的模型复制到 app 私有目录 files/models/，之后直接用绝对路径。
 */
object ModelManager {
    private const val TAG = "ModelManager"

    data class ModelSpec(
        val id: String,
        val label: String,
        val assetDir: String,
        val requiredFiles: List<String>,
    )

    val VAD = ModelSpec(
        id = "silero_vad",
        label = "人声检测 VAD（内置）",
        assetDir = "models/vad",
        requiredFiles = listOf("silero_vad.onnx"),
    )

    fun modelsDir(context: Context): File = File(context.filesDir, "models").apply { mkdirs() }
    fun modelPath(context: Context, id: String): File = File(modelsDir(context), id)

    fun isReady(context: Context, spec: ModelSpec): Boolean {
        val dir = modelPath(context, spec.id)
        return spec.requiredFiles.all { File(dir, it).exists() && File(dir, it).length() > 0 }
    }

    /**
     * 从 assets 复制内置模型到私有目录（本地解压，无网络）。
     * 已复制过则直接跳过。回调进度 0..100。
     */
    fun prepare(context: Context, spec: ModelSpec, onProgress: (Int, String) -> Unit): Result<File> {
        return try {
            val destDir = modelPath(context, spec.id)
            destDir.mkdirs()
            var copied = 0
            val total = spec.requiredFiles.size
            spec.requiredFiles.forEach { name ->
                val dest = File(destDir, name)
                val assetPath = "${spec.assetDir}/$name"
                val assetSize = try { context.assets.open(assetPath).use { it.available().toLong() } } catch (_: Throwable) { -1L }
                if (dest.exists() && dest.length() == assetSize && assetSize > 0) {
                    AppLogger.i(TAG, "模型已存在，跳过: $assetPath")
                } else {
                    onProgress(((copied * 100) / total).coerceAtMost(95), "解压内置模型 $name …")
                    context.assets.open(assetPath).use { input ->
                        copyToFile(input, dest)
                    }
                    AppLogger.i(TAG, "模型已解压: $assetPath (${dest.length()} 字节)")
                }
                copied++
            }
            onProgress(100, "模型就绪")
            Result.success(destDir)
        } catch (e: Throwable) {
            AppLogger.e(TAG, "内置模型解压失败: ${spec.id}", e)
            Result.failure(e)
        }
    }

    /** 清理历史版本遗留的大模型目录（sensevoice / fa），释放空间 */
    fun cleanupLegacyModels(context: Context) {
        try {
            listOf("sensevoice_small", "fa_zh_large").forEach { id ->
                val dir = File(modelsDir(context), id)
                if (dir.exists()) {
                    dir.deleteRecursively()
                    AppLogger.i(TAG, "已清理旧模型目录: ${dir.absolutePath}")
                }
            }
        } catch (e: Throwable) {
            AppLogger.w(TAG, "清理旧模型失败: ${e.message}")
        }
    }

    private fun copyToFile(input: InputStream, dest: File) {
        FileOutputStream(dest).use { out ->
            val buf = ByteArray(256 * 1024)
            var n = input.read(buf)
            while (n > 0) { out.write(buf, 0, n); n = input.read(buf) }
            out.flush()
        }
    }
}
