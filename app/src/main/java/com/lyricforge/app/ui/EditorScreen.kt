package com.lyricforge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyricforge.app.lyrics.LyricLine
import com.lyricforge.app.ui.components.LfChip
import com.lyricforge.app.ui.components.LfDivider
import com.lyricforge.app.ui.components.LfPlayButton
import com.lyricforge.app.ui.components.LfTextAction
import com.lyricforge.app.ui.components.LfTitleBar
import com.lyricforge.app.ui.components.lfPressable
import com.lyricforge.app.ui.theme.LocalLfPalette
import kotlinx.coroutines.delay

/**
 * 编辑器（锤子音乐视觉体系）：点区间 → 该区间循环播放 → 听写填词。
 * 人声起止由 VAD 标好；可微调起止时间、删区间、插区间，最后嵌入歌曲文件。
 */
@Composable
fun EditorScreen(
    vm: EditorViewModel,
    player: PlayerController,
    onBack: () -> Unit,
    onEmbed: () -> Unit,
    onExportLog: () -> Unit = {},
) {
    val pal = LocalLfPalette.current
    val state by vm.state.collectAsState()
    val position by player.positionMs.collectAsState()
    val isPlaying by player.playing.collectAsState()
    val loopRange by player.loopRange.collectAsState()
    var editingIndex by remember { mutableStateOf(-1) }
    var editingText by remember { mutableStateOf("") }

    LaunchedEffect(state.song?.path) {
        state.song?.let { player.load(it.path) }
    }
    LaunchedEffect(Unit) {
        vm.decodeWaveform()
        while (true) {
            player.tick()
            delay(60)
        }
    }
    LaunchedEffect(position) { vm.setPlayhead(position) }

    /** 点击某行：选中 + 该区间循环播放 */
    fun listenLine(idx: Int, doc: List<LyricLine>) {
        val line = doc.getOrNull(idx) ?: return
        vm.selectLine(idx)
        val start = line.startMs ?: return
        val next = doc.getOrNull(idx + 1)
        val end = line.endMs
            ?: next?.startMs?.takeIf { it > start }
            ?: (start + 4000L)
        player.playRange(start, end)
    }

    val doc = state.doc
    val lines = doc?.lines.orEmpty()
    val selected = lines.getOrNull(state.selectedLine)
    val loop = loopRange

    Column(
        Modifier
            .fillMaxSize()
            .background(pal.pageBackground)
            .statusBarsPadding()
    ) {
        LfTitleBar(
            title = state.song?.title ?: "未选择歌曲",
            onBack = onBack,
            actions = listOf("日志" to onExportLog),
        )

        // 信息行
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
            Text("来源：${state.source.label}", color = pal.textSecondary, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            if (lines.isNotEmpty()) {
                Text("共 ${lines.size} 段", color = pal.textSecondary, fontSize = 12.sp)
            }
        }
        if (state.status.isNotEmpty()) {
            Text(
                state.status,
                color = pal.actionBlue,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            )
        }

        // 工具条
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LfTextAction("人声分段", onClick = { vm.generateVadSegments() })
            LfTextAction(
                "下方插行",
                onClick = { vm.insertLineAfter(state.selectedLine) },
                enabled = state.selectedLine >= 0,
            )
            Spacer(Modifier.weight(1f))
            LfTextAction(
                "清空",
                onClick = { vm.clearAllLines() },
                enabled = lines.isNotEmpty(),
                color = pal.accentRed,
            )
        }
        LfDivider()

        // 波形（含循环区间高亮）
        WaveformView(
            samples = state.waveform,
            playheadMs = state.playheadMs,
            durationMs = state.song?.durationMs ?: 0L,
            onSeek = { player.seekTo(it) },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp),
            loopStartMs = loop?.startMs,
            loopEndMs = loop?.endMs,
        )

        // 播放控制：-2秒 / 红色圆形播放键 / +2秒
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LfTextAction(
                "-2秒",
                onClick = { player.seekTo(state.playheadMs - 2000) },
                color = pal.textSecondary,
                fontSize = 14,
            )
            Spacer(Modifier.width(18.dp))
            LfPlayButton(playing = isPlaying, onClick = { player.toggle() })
            Spacer(Modifier.width(18.dp))
            LfTextAction(
                "+2秒",
                onClick = { player.seekTo(state.playheadMs + 2000) },
                color = pal.textSecondary,
                fontSize = 14,
            )
        }

        // 循环提示
        if (loop != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "循环 ${fmtMs(loop.startMs)} ~ ${fmtMs(loop.endMs)}",
                    color = pal.accentRed,
                    fontSize = 12.sp,
                )
                LfTextAction("停止循环", onClick = { player.stopLoop() }, fontSize = 12)
            }
        } else {
            Text(
                "点任意一句 → 该区间循环播放，边听边填词",
                color = pal.textPlaceholder,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            )
        }

        // 起止时间微调
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            if (selected != null) {
                Text(
                    "第 ${state.selectedLine + 1} 句   起点 ${fmtMs(selected.startMs)}   终点 ${fmtMs(selected.endMs)}",
                    color = pal.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            } else {
                Text(
                    "选中一句后可微调起点、终点",
                    color = pal.textTertiary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
            StepperRow("起点", selected != null) { vm.shiftLine(state.selectedLine, it) }
            StepperRow("终点", selected != null) { vm.shiftLineEnd(state.selectedLine, it) }
        }
        LfDivider()

        // 区间列表
        if (lines.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    "还没有内容",
                    color = pal.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "点上方「人声分段」，自动标出每句人声从哪开始、到哪结束\n然后点一句循环播放，听清楚了自己填词",
                    color = pal.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                itemsIndexed(lines) { idx, line ->
                    val active = idx == state.selectedLine
                    val looping = loop != null && loop.startMs == line.startMs
                    val start = line.startMs
                    val end = line.endMs ?: lines.getOrNull(idx + 1)?.startMs
                    val inNow = start != null && state.playheadMs >= start && (end == null || state.playheadMs < end)
                    val rowBg = when {
                        looping -> pal.loopHighlight
                        active -> pal.rowHighlight
                        else -> Color.Transparent
                    }
                    Column(Modifier.fillMaxWidth().background(rowBg)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .lfPressable(pressedBg = pal.surfaceSoft) { listenLine(idx, lines) }
                                .padding(start = 18.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${idx + 1}.  ${fmtMs(start)} ~ ${fmtMs(end)}",
                                        color = if (looping || inNow) pal.accentRed else pal.textSecondary,
                                        fontSize = 12.sp,
                                    )
                                    if (looping) {
                                        Text(
                                            "  循环中",
                                            color = pal.accentRed,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    if (line.text.isBlank()) "点此循环听，填词" else line.text,
                                    color = when {
                                        inNow -> pal.accentRed
                                        line.text.isBlank() -> pal.textPlaceholder
                                        else -> pal.textPrimary
                                    },
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp,
                                )
                            }
                            LfTextAction("填", onClick = {
                                listenLine(idx, lines)
                                editingIndex = idx
                                editingText = line.text
                            }, fontSize = 14)
                            LfTextAction("删", onClick = { vm.deleteLine(idx) }, color = pal.accentRed, fontSize = 14)
                        }
                        LfDivider(startInset = 18.dp)
                    }
                }
            }
        }

        // 底部操作栏
        LfDivider()
        Row(
            Modifier
                .fillMaxWidth()
                .background(pal.barBackground)
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LfTextAction("撤销", onClick = { vm.undo() }, enabled = state.canUndo, color = pal.textSecondary, fontSize = 14)
            LfTextAction("重做", onClick = { vm.redo() }, enabled = state.canRedo, color = pal.textSecondary, fontSize = 14)
            Spacer(Modifier.weight(1f))
            LfTextAction("保存", onClick = { vm.persist() }, enabled = doc != null, fontSize = 14)
            LfTextAction("嵌入文件", onClick = onEmbed, enabled = lines.isNotEmpty(), color = pal.accentRed, fontSize = 15, bold = true)
        }
    }

    // 填词对话框（打开期间该区间继续循环，边听边写）
    if (editingIndex >= 0) {
        val editLine = state.doc?.lines?.getOrNull(editingIndex)
        AlertDialog(
            onDismissRequest = { editingIndex = -1 },
            containerColor = pal.pageBackground,
            shape = RoundedCornerShape(6.dp),
            title = {
                Text(
                    "第 ${editingIndex + 1} 句   ${fmtMs(editLine?.startMs)} ~ ${fmtMs(editLine?.endMs)}",
                    color = pal.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                OutlinedTextField(
                    value = editingText,
                    onValueChange = { editingText = it },
                    placeholder = { Text("这一句听到的词", color = pal.textPlaceholder, fontSize = 15.sp) },
                    singleLine = false,
                    maxLines = 4,
                    textStyle = androidx.compose.ui.text.TextStyle(color = pal.textPrimary, fontSize = 15.sp),
                    shape = RoundedCornerShape(4.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = pal.actionBlue,
                        unfocusedBorderColor = pal.inputBorder,
                        cursorColor = pal.accentRed,
                        focusedContainerColor = pal.pageBackground,
                        unfocusedContainerColor = pal.pageBackground,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setLineText(editingIndex, editingText.trim())
                    editingIndex = -1
                }) { Text("确定", color = pal.actionBlue, fontSize = 15.sp) }
            },
            dismissButton = {
                TextButton(onClick = { editingIndex = -1 }) { Text("取消", color = pal.textSecondary, fontSize = 15.sp) }
            },
        )
    }
}

@Composable
private fun StepperRow(label: String, enabled: Boolean, onStep: (Int) -> Unit) {
    val pal = LocalLfPalette.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, color = pal.textSecondary, fontSize = 12.sp, modifier = Modifier.width(28.dp))
        listOf(-100, -50, -10, 10, 50, 100).forEach { step ->
            LfChip(
                label = if (step > 0) "+$step" else "$step",
                onClick = { onStep(step) },
                enabled = enabled,
            )
        }
    }
}

private fun fmtMs(ms: Long?): String {
    if (ms == null) return "--:--.--"
    val cs = ms / 10
    return "%02d:%02d.%02d".format(cs / 6000, (cs / 100) % 60, cs % 100)
}
