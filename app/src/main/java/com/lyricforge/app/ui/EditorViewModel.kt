package com.lyricforge.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lyricforge.app.audio.AudioDecoder
import com.lyricforge.app.data.ProjectStore
import com.lyricforge.app.data.Song
import com.lyricforge.app.lyrics.LyricDocument
import com.lyricforge.app.lyrics.LyricLine
import com.lyricforge.app.lyrics.LyricSource
import com.lyricforge.app.recognition.ModelManager
import com.lyricforge.app.recognition.VadSegmenter
import com.lyricforge.app.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 编辑器状态：每个区间 = 一句人声的起止时间 + 用户填的词 */
data class EditorState(
    val song: Song? = null,
    val doc: LyricDocument? = null,
    val source: LyricSource = LyricSource.MANUAL,
    val selectedLine: Int = -1,
    val playheadMs: Long = 0L,
    val status: String = "",
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val waveform: FloatArray? = null,
)

/**
 * 编辑器状态机：人声分段 → 点区间循环听 → 填词 → 微调起止 → 嵌入。
 * 所有改动走 pushUndo/commit，自动记录撤销历史。
 */
class EditorViewModel : ViewModel() {
    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    private val undoStack = ArrayDeque<LyricDocument>()
    private val redoStack = ArrayDeque<LyricDocument>()
    private val MAX_HISTORY = 200

    private var appContext: Context? = null

    fun attach(context: Context) { appContext = context.applicationContext }

    fun setStatus(msg: String) { _state.value = _state.value.copy(status = msg) }

    fun loadSong(song: Song, doc: LyricDocument? = null, source: LyricSource = LyricSource.MANUAL) {
        undoStack.clear(); redoStack.clear()
        val restored = appContext?.let { ProjectStore.load(it, song.path) }
        val finalDoc = doc ?: restored?.doc
        _state.value = EditorState(
            song = song,
            doc = finalDoc,
            source = restored?.source ?: source,
            status = if (finalDoc != null) "已载入 ${finalDoc.lines.size} 行" else "尚无内容：点「人声分段」自动标出人声起止",
        )
    }

    fun selectLine(index: Int) {
        _state.value = _state.value.copy(selectedLine = index)
    }

    fun setPlayhead(ms: Long) {
        _state.value = _state.value.copy(playheadMs = ms)
    }

    /** 整行起点平移（毫秒），负数为提前、正数为延后 */
    fun shiftLine(lineIndex: Int, deltaMs: Int) {
        val doc = _state.value.doc ?: return
        val line = doc.lines.getOrNull(lineIndex) ?: return
        val newStart = maxOf(0L, (line.startMs ?: 0L) + deltaMs)
        pushUndo()
        val newLines = doc.lines.toMutableList()
        newLines[lineIndex] = line.copy(
            startMs = newStart,
            endMs = line.endMs?.let { maxOf(newStart, it + deltaMs) },
        )
        commit(newLines)
    }

    /** 整行结束时间平移（毫秒），用于把区间收窄/放宽 */
    fun shiftLineEnd(lineIndex: Int, deltaMs: Int) {
        val doc = _state.value.doc ?: return
        val line = doc.lines.getOrNull(lineIndex) ?: return
        val start = line.startMs ?: 0L
        val baseEnd = line.endMs ?: (start + 3000L)
        val newEnd = maxOf(start + 100L, baseEnd + deltaMs)
        pushUndo()
        val newLines = doc.lines.toMutableList()
        newLines[lineIndex] = line.copy(endMs = newEnd)
        commit(newLines)
    }

    /** 删除某行（带撤销） */
    fun deleteLine(lineIndex: Int) {
        val doc = _state.value.doc ?: return
        if (lineIndex !in doc.lines.indices) return
        pushUndo()
        val newLines = doc.lines.toMutableList()
        newLines.removeAt(lineIndex)
        commit(newLines)
        val newSelected = when {
            newLines.isEmpty() -> -1
            lineIndex >= newLines.size -> newLines.size - 1
            else -> lineIndex
        }
        _state.value = _state.value.copy(selectedLine = newSelected,
            status = "已删除第 ${lineIndex + 1} 行（可撤销）")
    }

    /** 填写/修改某行文字 */
    fun setLineText(lineIndex: Int, text: String) {
        val doc = _state.value.doc ?: return
        val line = doc.lines.getOrNull(lineIndex) ?: return
        if (line.text == text) return
        pushUndo()
        val newLines = doc.lines.toMutableList()
        newLines[lineIndex] = line.copy(text = text)
        commit(newLines)
        _state.value = _state.value.copy(status = "第 ${lineIndex + 1} 行已写入")
    }

    /** 在某行下方插入空区间（时间取两行之间，可再微调） */
    fun insertLineAfter(lineIndex: Int) {
        val doc = _state.value.doc
        pushUndo()
        val lines = (doc?.lines ?: emptyList()).toMutableList()
        val cur = lines.getOrNull(lineIndex)
        val next = lines.getOrNull(lineIndex + 1)
        val curEnd = cur?.endMs
        val curStart = cur?.startMs
        val nextStart = next?.startMs
        val start = when {
            curEnd != null -> curEnd
            curStart != null && nextStart != null -> (curStart + nextStart) / 2
            curStart != null -> curStart + 1000
            else -> 0L
        }
        lines.add(lineIndex + 1, LyricLine(text = "", startMs = start, endMs = start + 2000))
        commit(lines)
        _state.value = _state.value.copy(selectedLine = lineIndex + 1, status = "已插入空区间")
    }

    /** 清空全部行（带撤销） */
    fun clearAllLines() {
        val doc = _state.value.doc ?: return
        if (doc.lines.isEmpty()) return
        pushUndo()
        commit(emptyList())
        _state.value = _state.value.copy(selectedLine = -1,
            status = "已清空全部 ${doc.lines.size} 行（可撤销）")
    }

    /**
     * 人声分段：Silero VAD 检测人声起止，生成空白区间（时间摆好，文字自己填）。
     * 这是本 APP 唯一的自动辅助。
     */
    fun generateVadSegments() {
        val song = _state.value.song ?: return
        val ctx = appContext ?: return
        viewModelScope.launch {
            setStatus("人声分段中…")
            AppLogger.i("VAD", "开始人声分段: ${song.path}")
            try {
                val segments = withContext(Dispatchers.IO) {
                    if (!ModelManager.isReady(ctx, ModelManager.VAD)) {
                        ModelManager.prepare(ctx, ModelManager.VAD) { _, _ -> }
                    }
                    val pcm = AudioDecoder.decode(song.path)
                    VadSegmenter.detect(ModelManager.modelPath(ctx, ModelManager.VAD.id), pcm)
                }
                AppLogger.i("VAD", "人声分段结果: ${segments.size} 段")
                if (segments.isEmpty()) {
                    setStatus("未检测到人声段（伴奏可能盖过人声），可下方插行手动标时间")
                    return@launch
                }
                pushUndo()
                val lines = segments.map { LyricLine(text = "", startMs = it.startMs, endMs = it.endMs) }
                val newDoc = LyricDocument(lines = lines, isTimeSynced = true)
                _state.value = _state.value.copy(
                    doc = newDoc,
                    source = LyricSource.VAD,
                    selectedLine = -1,
                    status = "标出 ${lines.size} 段人声：点区间循环听，边听边填词",
                )
            } catch (e: Throwable) {
                AppLogger.e("VAD", "人声分段失败", e)
                setStatus("人声分段失败: ${e.message}")
            }
        }
    }

    private fun commit(newLines: List<LyricLine>) {
        val old = _state.value.doc
        val base = old ?: LyricDocument(lines = emptyList(), isTimeSynced = true)
        val newDoc = base.copy(lines = newLines, isTimeSynced = true)
        _state.value = _state.value.copy(
            doc = newDoc,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(), // pushUndo 已清空 redo 栈
        )
    }

    private fun pushUndo() {
        _state.value.doc?.let {
            undoStack.addLast(it)
            if (undoStack.size > MAX_HISTORY) undoStack.removeFirst()
        }
        redoStack.clear()
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        _state.value.doc?.let { redoStack.addLast(it) }
        _state.value = _state.value.copy(
            doc = prev,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
        )
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        _state.value.doc?.let { undoStack.addLast(it) }
        _state.value = _state.value.copy(
            doc = next,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
        )
    }

    /** 异步解码波形供时间轴显示（真实 PCM） */
    fun decodeWaveform() {
        val song = _state.value.song ?: return
        viewModelScope.launch {
            val pcm = try {
                withContext(Dispatchers.IO) {
                    AudioDecoder.decode(song.path)
                }
            } catch (e: Throwable) {
                setStatus("波形解码失败: ${e.message}")
                return@launch
            }
            // 降采样到约 4000 点用于绘制
            val step = maxOf(1, pcm.samples.size / 4000)
            val wave = FloatArray(pcm.samples.size / step) { i -> pcm.samples[i * step] }
            _state.value = _state.value.copy(waveform = wave)
        }
    }

    fun persist() {
        val s = _state.value
        val song = s.song ?: return
        val doc = s.doc ?: return
        appContext?.let { ProjectStore.save(it, song.path, doc, s.source) }
        setStatus("工程已保存")
    }
}
