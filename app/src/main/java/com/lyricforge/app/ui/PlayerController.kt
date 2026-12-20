package com.lyricforge.app.ui

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 播放控制器：支持「区间循环播放」。
 * 点某个歌词区间 → playRange(start, end) → 该区间内循环播放，直到用户点停止或切到别的区间。
 */
class PlayerController(context: Context) {
    val player: ExoPlayer = ExoPlayer.Builder(context).build()

    data class LoopRange(val startMs: Long, val endMs: Long)

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    /** 当前循环区间；null 表示普通整首播放 */
    private val _loopRange = MutableStateFlow<LoopRange?>(null)
    val loopRange: StateFlow<LoopRange?> = _loopRange.asStateFlow()

    init {
        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { _playing.value = isPlaying }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == androidx.media3.common.Player.STATE_READY) {
                    _durationMs.value = player.duration.coerceAtLeast(0)
                }
            }
        })
    }

    fun load(path: String, startMs: Long = 0L) {
        player.setMediaItem(MediaItem.fromUri(path))
        player.prepare()
        if (startMs > 0) player.seekTo(startMs)
    }

    fun play() { player.play() }
    fun pause() { player.pause() }
    fun toggle() { if (player.isPlaying) player.pause() else player.play() }

    /** 手动定位（波形点击、±2s）：退出区间循环，按整首播放理解 */
    fun seekTo(ms: Long) {
        _loopRange.value = null
        player.seekTo(ms.coerceAtLeast(0))
    }

    /** 在 [startMs, endMs] 区间内循环播放 */
    fun playRange(startMs: Long, endMs: Long) {
        val s = startMs.coerceAtLeast(0)
        // 区间至少 400ms，避免 end<=start 导致疯狂回跳
        val e = maxOf(endMs, s + 400L)
        _loopRange.value = LoopRange(s, e)
        player.seekTo(s)
        player.play()
    }

    /** 停止区间循环（不暂停播放；要继续整个区间外播请用 seekTo / 清空） */
    fun stopLoop(pause: Boolean = true) {
        _loopRange.value = null
        if (pause) player.pause()
    }

    fun tick() {
        val pos = player.currentPosition.coerceAtLeast(0)
        _positionMs.value = pos
        val loop = _loopRange.value
        if (loop != null && player.isPlaying && pos >= loop.endMs) {
            // 到达区间尾 → 跳回区间头，继续循环
            player.seekTo(loop.startMs)
        }
    }

    fun release() {
        _loopRange.value = null
        player.release()
    }
}
