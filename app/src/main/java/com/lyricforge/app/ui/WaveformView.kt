package com.lyricforge.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.lyricforge.app.ui.components.LocalLfHint
import com.lyricforge.app.ui.theme.LocalLfPalette
import kotlin.math.abs

/**
 * 波形自绘：真实 PCM 包络 + 播放头定位 + 当前循环区间高亮。
 * 点波形 = 定位并退出循环；长按 = 弹出说明。
 */
@Composable
fun WaveformView(
    samples: FloatArray?,
    playheadMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    loopStartMs: Long? = null,
    loopEndMs: Long? = null,
    hint: String? = null,
) {
    val pal = LocalLfPalette.current
    val bgColor = pal.surfaceSoft
    val barColor = pal.waveformBar
    val accent = pal.accentRed
    val hintState = LocalLfHint.current
    val haptic = LocalHapticFeedback.current

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .pointerInput(durationMs, hint) {
                detectTapGestures(
                    onTap = { offset ->
                        if (durationMs > 0) {
                            val ratio = (offset.x / size.width).coerceIn(0f, 1f)
                            onSeek((ratio * durationMs).toLong())
                        }
                    },
                    onLongPress = {
                        if (hint != null) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            hintState?.show(hint)
                        }
                    },
                )
            }
    ) {
        val w = size.width
        val h = size.height
        val radius = 4.dp.toPx()
        drawRoundRect(color = bgColor, cornerRadius = CornerRadius(radius, radius))

        // 循环区间底色
        if (durationMs > 0 && loopStartMs != null && loopEndMs != null) {
            val x0 = (loopStartMs.toFloat() / durationMs).coerceIn(0f, 1f) * w
            val x1 = (loopEndMs.toFloat() / durationMs).coerceIn(0f, 1f) * w
            drawRect(
                color = accent.copy(alpha = 0.12f),
                topLeft = Offset(x0, 0f),
                size = Size(maxOf(x1 - x0, 1f), h),
            )
        }

        val wave = samples
        if (wave != null && wave.isNotEmpty()) {
            val bars = 160
            val step = maxOf(1, wave.size / bars)
            for (i in 0 until bars) {
                val start = i * step
                val end = minOf(start + step, wave.size)
                var peak = 0f
                for (j in start until end) peak = maxOf(peak, abs(wave[j]))
                val x = (i.toFloat() / bars) * w
                val barH = maxOf(1.5f, peak * h * 0.78f)
                val tMs = (x / w) * durationMs
                val inLoop = durationMs > 0 && loopStartMs != null && loopEndMs != null &&
                    tMs >= loopStartMs.toFloat() && tMs <= loopEndMs.toFloat()
                drawLine(
                    color = if (inLoop) accent.copy(alpha = 0.85f) else barColor,
                    start = Offset(x, (h - barH) / 2),
                    end = Offset(x, (h + barH) / 2),
                    strokeWidth = maxOf(1f, w / bars * 0.62f),
                )
            }
        }
        if (durationMs > 0) {
            val x = (playheadMs.toFloat() / durationMs).coerceIn(0f, 1f) * w
            drawLine(accent, Offset(x, 0f), Offset(x, h), strokeWidth = 2.dp.toPx())
        }
    }
}
