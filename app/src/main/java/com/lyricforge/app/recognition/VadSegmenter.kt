package com.lyricforge.app.recognition

import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.TenVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import com.lyricforge.app.audio.AudioDecoder
import com.lyricforge.app.util.AppLogger
import java.io.File

/**
 * 人声分段（VAD）：用 Silero VAD 检测「哪里有人声、从哪到哪」。
 * 给「自己写字幕」做时间辅助：输出每段起止毫秒，用户只管在对应时间段填文字。
 *
 * 注意：Silero VAD 对「带伴奏的歌唱」检测不是 100% 准确（伴奏/和声/喊叫都可能影响），
 * 它只是最低限度的时间参考；用户可以手动改时间、拆行、删行。
 */
object VadSegmenter {
    private const val TAG = "VadSegmenter"
    private const val SAMPLE_RATE = 16_000
    private const val WINDOW_SIZE = 512

    data class Segment(val startMs: Long, val endMs: Long)

    /**
     * 检测人声段。
     * @param modelDir 含 silero_vad.onnx 的目录
     * @param pcm 16kHz 单声道 float PCM
     */
    fun detect(modelDir: File, pcm: AudioDecoder.PcmAudio): List<Segment> {
        val modelFile = File(modelDir, "silero_vad.onnx")
        AppLogger.i(TAG, "VAD 模型: ${modelFile.absolutePath} 存在=${modelFile.exists()}")

        val silero = SileroVadModelConfig(
            modelFile.absolutePath,
            0.5f,   // threshold
            0.25f,  // minSilenceDuration(秒)
            0.25f,  // minSpeechDuration(秒)
            WINDOW_SIZE,
            10.0f,  // maxSpeechDuration(秒)：单段最长 10 秒，超长会切开
        )
        val cfg = VadModelConfig(
            silero,
            TenVadModelConfig(),
            SAMPLE_RATE,
            1,
            "cpu",
            false,
        )
        val vad = Vad(null, cfg)
        val segments = mutableListOf<Segment>()
        try {
            val samples = pcm.samples
            var i = 0
            while (i < samples.size) {
                val n = minOf(WINDOW_SIZE, samples.size - i)
                val buf = if (n == WINDOW_SIZE) samples.copyOfRange(i, i + n)
                else FloatArray(n).also { System.arraycopy(samples, i, it, 0, n) }
                vad.acceptWaveform(buf)
                while (!vad.empty()) {
                    val seg = vad.front()
                    val startSample = seg.start
                    val endSample = startSample + seg.samples.size
                    segments += Segment(
                        startMs = startSample * 1000L / SAMPLE_RATE,
                        endMs = endSample * 1000L / SAMPLE_RATE,
                    )
                    vad.pop()
                }
                i += WINDOW_SIZE
            }
            vad.flush()
            while (!vad.empty()) {
                val seg = vad.front()
                val startSample = seg.start
                val endSample = startSample + seg.samples.size
                segments += Segment(
                    startMs = startSample * 1000L / SAMPLE_RATE,
                    endMs = endSample * 1000L / SAMPLE_RATE,
                )
                vad.pop()
            }
            AppLogger.i(TAG, "VAD 完成: ${segments.size} 段")
            return segments
        } finally {
            vad.release()
        }
    }
}
