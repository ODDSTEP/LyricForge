package com.lyricforge.app.audio

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * 用 Android 系统解码器把任意音频文件解码为 16kHz 单声道 float PCM。
 * sherpa-onnx 的 ASR 与 Forced Alignment 都要求 16kHz 单声道 float 输入。
 *
 * 解码链路：MediaExtractor 取轨 → MediaCodec 解码到 PCM 16bit → 重采样到 16k → 混单声道 → float。
 */
object AudioDecoder {
    private const val TARGET_RATE = 16_000

    data class PcmAudio(
        val samples: FloatArray,
        val sampleRate: Int = TARGET_RATE,
        val durationMs: Long,
    )

    fun decode(path: String, targetRate: Int = TARGET_RATE): PcmAudio {
        val extractor = MediaExtractor()
        extractor.setDataSource(path)
        val trackIndex = selectAudioTrack(extractor)
        if (trackIndex < 0) error("未找到音频轨道")
        extractor.selectTrack(trackIndex)
        val inputFormat = extractor.getTrackFormat(trackIndex)
        val mime = inputFormat.getString(MediaFormat.KEY_MIME)
            ?: error("音频轨道无 MIME")
        val sourceRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channelCount = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

        val codec = MediaCodec.createDecoderByType(mime)
        val format = MediaFormat.createAudioFormat(mime, sourceRate, channelCount)
        if (inputFormat.containsKey(MediaFormat.KEY_AAC_PROFILE)) {
            format.setInteger(
                MediaFormat.KEY_AAC_PROFILE,
                inputFormat.getInteger(MediaFormat.KEY_AAC_PROFILE),
            )
        }
        codec.configure(format, null, null, 0)
        codec.start()

        val outPcm = java.io.ByteArrayOutputStream()
        val info = MediaCodec.BufferInfo()
        val timeoutUs = 10_000L
        var sawEos = false
        var ptsUs = 0L

        while (!sawEos) {
            val inIndex = codec.dequeueInputBuffer(timeoutUs)
            if (inIndex >= 0) {
                val inBuf = codec.getInputBuffer(inIndex) ?: break
                inBuf.clear()
                val size = extractor.readSampleData(inBuf, 0)
                if (size < 0) {
                    codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    sawEos = true
                } else {
                    ptsUs = extractor.sampleTime
                    codec.queueInputBuffer(inIndex, 0, size, ptsUs, 0)
                    extractor.advance()
                }
            }
            drainOutput(codec, info, timeoutUs, outPcm)
        }

        var done = false
        while (!done) {
            done = drainOutput(codec, info, timeoutUs, outPcm) == OutputResult.END
        }

        codec.stop()
        codec.release()
        extractor.release()

        val bytes = outPcm.toByteArray()
        // 解码结果是 PCM 16bit、sourceRate、channelCount
        val shortBuf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val mono = downmixToMono(shortBuf, channelCount)
        val resampled = resample(mono, sourceRate, targetRate)
        val floats = FloatArray(resampled.size) { resampled[it] / 32768f }
        val durationMs = (floats.size * 1000L) / targetRate
        return PcmAudio(floats, targetRate, durationMs)
    }

    private enum class OutputResult { CONTINUE, END }

    private fun drainOutput(
        codec: MediaCodec,
        info: MediaCodec.BufferInfo,
        timeoutUs: Long,
        out: java.io.ByteArrayOutputStream,
    ): OutputResult {
        val index = codec.dequeueOutputBuffer(info, timeoutUs)
        when {
            index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED || index == MediaCodec.INFO_TRY_AGAIN_LATER -> return OutputResult.CONTINUE
            index == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> return OutputResult.CONTINUE
            index >= 0 -> {
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                    codec.releaseOutputBuffer(index, false)
                    return OutputResult.END
                }
                val buf = codec.getOutputBuffer(index) ?: return OutputResult.CONTINUE
                buf.position(info.offset)
                buf.limit(info.offset + info.size)
                val byteArr = ByteArray(info.size)
                buf.get(byteArr)
                out.write(byteArr)
                codec.releaseOutputBuffer(index, false)
            }
        }
        return OutputResult.CONTINUE
    }

    private fun selectAudioTrack(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i
        }
        return -1
    }

    /** 多声道混合为单声道（取平均，避免溢出） */
    private fun downmixToMono(src: java.nio.ShortBuffer, channels: Int): ShortArray {
        val frames = src.remaining() / channels
        val out = ShortArray(frames)
        val tmp = FloatArray(channels)
        for (f in 0 until frames) {
            var sum = 0f
            for (c in 0 until channels) {
                tmp[c] = src.get().toFloat()
                sum += tmp[c]
            }
            val avg = sum / channels
            out[f] = avg.coerceIn(-32768f, 32767f).roundToInt().toShort()
        }
        return out
    }

    /** 线性插值重采样 */
    private fun resample(src: ShortArray, fromRate: Int, toRate: Int): ShortArray {
        if (fromRate == toRate) return src
        val ratio = fromRate.toDouble() / toRate
        val outLen = (src.size / ratio).roundToInt()
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * ratio
            val i0 = pos.toInt().coerceAtMost(src.size - 1)
            val i1 = (i0 + 1).coerceAtMost(src.size - 1)
            val frac = pos - i0
            val v = src[i0] * (1 - frac) + src[i1] * frac
            out[i] = v.roundToInt().toShort()
        }
        return out
    }
}
