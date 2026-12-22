package com.lyricforge.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyricforge.app.lyrics.LyricLine
import com.lyricforge.app.ui.components.LfCard
import com.lyricforge.app.ui.components.LfChip
import com.lyricforge.app.ui.components.LfDivider
import com.lyricforge.app.ui.components.LfListRow
import com.lyricforge.app.ui.components.LfPlayButton
import com.lyricforge.app.ui.components.LfScaffold
import com.lyricforge.app.ui.components.LfSectionHeader
import com.lyricforge.app.ui.components.LfSectionHeaderText
import com.lyricforge.app.ui.components.LfTextAction
import com.lyricforge.app.ui.components.lfPressable
import com.lyricforge.app.ui.theme.LocalLfPalette
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * 编辑器（锤子音乐视觉体系）：点区间 → 该区间循环播放 → 听写填词。
 * 布局规则：
 * - 整个页面是一个 LazyColumn：来源工具卡、波形卡都随列表一起滚走；
 * - 滚到「歌词区间」后，它像原版 SectionLetterHeader 一样吸顶固定；
 * - 行与原版歌曲行同规格（60dp、白底、0.67dp 细线），最后一行紧贴底栏，没有尾部空白。
 */
@OptIn(ExperimentalFoundationApi::class)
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

    LfScaffold(
        title = state.song?.title ?: "未选择歌曲",
        onBack = onBack,
        actions = listOf("日志" to onExportLog),
        actionHints = mapOf("日志" to "导出运行日志。遇到问题时把日志发给开发者，方便定位"),
        bottomBar = {
            LfTextAction(
                "撤销",
                onClick = { vm.undo() },
                hint = "撤销上一步操作",
                enabled = state.canUndo,
                color = pal.textSecondary,
                fontSize = 14,
            )
            LfTextAction(
                "重做",
                onClick = { vm.redo() },
                hint = "恢复刚撤销的那一步",
                enabled = state.canRedo,
                color = pal.textSecondary,
                fontSize = 14,
            )
            Spacer(Modifier.weight(1f))
            LfTextAction(
                "保存",
                onClick = { vm.persist() },
                hint = "保存编辑进度，下次打开这首歌自动恢复",
                enabled = doc != null,
                fontSize = 14,
            )
            LfTextAction(
                "嵌入文件",
                onClick = onEmbed,
                hint = "把歌词写进歌曲文件（行级 LRC + 同步歌词帧），换其他播放器也能跟着滚动",
                enabled = lines.isNotEmpty(),
                color = pal.accentRed,
                fontSize = 15,
                bold = true,
            )
        },
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            // 卡片区：顶部距顶栏 12dp、两卡之间 12dp、底部到「歌词区间」标题栏 12dp，
            // 与卡片左右各 12dp 的外边距完全一致。
            item(key = "top_cards") {
                Column(
                    Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 1) 来源 / 工具卡：按原版设置行口径——17sp 主标题 + 13.5sp 说明 + 14sp 操作
                    LfCard {
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().height(24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("来源：${state.source.label}", color = pal.textPrimary, fontSize = 17.sp)
                                Spacer(Modifier.weight(1f))
                                if (lines.isNotEmpty()) {
                                    Text("共 ${lines.size} 段", color = pal.textSecondary, fontSize = 13.5.sp)
                                }
                            }
                            if (state.status.isNotEmpty()) {
                                Text(
                                    state.status,
                                    color = pal.actionBlue,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                )
                            }
                            LfDivider(modifier = Modifier.padding(top = 10.dp))
                            Row(
                                Modifier.fillMaxWidth().height(40.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                            ) {
                                ToolTextAction(
                                    label = "人声分段",
                                    color = pal.actionBlue,
                                    hint = "自动检测每一句人声从哪开始、到哪结束，生成空白时间区间（会替换当前列表，可撤销）",
                                    onClick = { vm.generateVadSegments() },
                                )
                                ToolTextAction(
                                    label = "下方插行",
                                    color = pal.actionBlue,
                                    enabled = state.selectedLine >= 0,
                                    hint = "在当前选中的句子下方，插入一个空白时间区间",
                                    onClick = { vm.insertLineAfter(state.selectedLine) },
                                )
                                Spacer(Modifier.weight(1f))
                                ToolTextAction(
                                    label = "清空",
                                    color = pal.accentRed,
                                    enabled = lines.isNotEmpty(),
                                    hint = "清空全部时间区间和已填文字（可撤销）",
                                    onClick = { vm.clearAllLines() },
                                )
                            }
                        }
                    }

                    // 2) 波形 / 播放控制卡：同样跟着列表滚走
                    LfCard {
                        Column(Modifier.fillMaxWidth()) {
                            WaveformView(
                            samples = state.waveform,
                            playheadMs = state.playheadMs,
                            durationMs = state.song?.durationMs ?: 0L,
                            onSeek = { player.seekTo(it) },
                            modifier = Modifier.fillMaxWidth(),
                            loopStartMs = loop?.startMs,
                            loopEndMs = loop?.endMs,
                            hint = "点一下：把播放位置跳到那里（会退出区间循环）",
                        )
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LfTextAction(
                                "-2秒",
                                onClick = { player.seekTo(state.playheadMs - 2000) },
                                hint = "播放位置后退 2 秒（会退出区间循环）",
                                color = pal.textSecondary,
                                fontSize = 14,
                            )
                            Spacer(Modifier.width(18.dp))
                            LfPlayButton(
                                playing = isPlaying,
                                onClick = { player.toggle() },
                                hint = if (isPlaying) "暂停播放" else "播放；如果正在区间循环则继续循环",
                            )
                            Spacer(Modifier.width(18.dp))
                            LfTextAction(
                                "+2秒",
                                onClick = { player.seekTo(state.playheadMs + 2000) },
                                hint = "播放位置前进 2 秒（会退出区间循环）",
                                color = pal.textSecondary,
                                fontSize = 14,
                            )
                        }
                        if (loop != null) {
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 2.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "循环 ${fmtMs(loop.startMs)} ~ ${fmtMs(loop.endMs)}",
                                    color = pal.accentRed,
                                    fontSize = 13.sp,
                                )
                                LfTextAction(
                                    "停止循环",
                                    onClick = { player.stopLoop() },
                                    hint = "停在当前位置，退出区间循环",
                                    fontSize = 13,
                                )
                            }
                        } else {
                            Text(
                                "点任意一句 → 该区间循环播放，边听边填词",
                                color = pal.textPlaceholder,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            )
                        }
                        LfDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            if (selected != null) {
                                Text(
                                    "第 ${state.selectedLine + 1} 句   起点 ${fmtMs(selected.startMs)}   终点 ${fmtMs(selected.endMs)}",
                                    color = pal.textSecondary,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            } else {
                                Text(
                                    "选中一句后可微调起点、终点",
                                    color = pal.textTertiary,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                            StepperRow("起点", "这一句的起点", selected != null) { vm.shiftLine(state.selectedLine, it) }
                            StepperRow("终点", "这一句的终点", selected != null) { vm.shiftLineEnd(state.selectedLine, it) }
                        }
                    }
                    }
                }
            }

            // 3) 歌词区间：吸顶分组标题（原版字母栏样式）+ 通栏列表行
            if (lines.isEmpty()) {
                item(key = "empty") {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 52.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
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
                }
            } else {
                stickyHeader(key = "lyric_section") {
                    LfSectionHeader {
                        LfSectionHeaderText("歌词区间（${lines.size}）")
                    }
                }
                itemsIndexed(
                    lines,
                    key = { idx, line -> "line_${line.startMs}_${line.endMs}_$idx" },
                ) { idx, line ->
                    val active = idx == state.selectedLine
                    val looping = loop != null && loop.startMs == line.startMs
                    val start = line.startMs
                    val end = line.endMs ?: lines.getOrNull(idx + 1)?.startMs
                    val inNow = start != null && state.playheadMs >= start && (end == null || state.playheadMs < end)
                    val rowBg = when {
                        looping -> pal.loopHighlight
                        active -> pal.rowHighlight
                        else -> pal.cardSurface
                    }
                    LfListRow(
                        index = idx,
                        count = lines.size,
                        modifier = Modifier.background(rowBg),
                        hint = "点一下：循环播放这一句的时间区间，边听边填词",
                        onClick = { listenLine(idx, lines) },
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (line.text.isBlank()) "点此循环听，填词" else line.text,
                                color = when {
                                    inNow -> pal.accentRed
                                    line.text.isBlank() -> pal.textPlaceholder
                                    else -> pal.textPrimary
                                },
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${idx + 1}.  ${fmtMs(start)} ~ ${fmtMs(end)}",
                                    color = if (looping || inNow) pal.accentRed else pal.textSecondary,
                                    fontSize = 13.sp,
                                )
                                if (looping) {
                                    Text("  循环中", color = pal.accentRed, fontSize = 13.sp)
                                }
                            }
                        }
                        LfTextAction(
                            "填",
                            onClick = {
                                listenLine(idx, lines)
                                editingIndex = idx
                                editingText = line.text
                            },
                            hint = "给这一句填词（输入框打开期间这一句会继续循环播放，边听边写）",
                            fontSize = 14,
                        )
                        LfTextAction(
                            "删",
                            onClick = { vm.deleteLine(idx) },
                            hint = "删除这一句的时间区间（可撤销）",
                            color = pal.accentRed,
                            fontSize = 14,
                        )
                    }
                }
            }
        }
    }

    // 填词对话框（打开期间该区间继续循环，边听边写）
    if (editingIndex >= 0) {
        val editLine = state.doc?.lines?.getOrNull(editingIndex)
        AlertDialog(
            onDismissRequest = { editingIndex = -1 },
            containerColor = pal.cardSurface,
            shape = RoundedCornerShape(10.dp),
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
                        focusedContainerColor = pal.cardSurface,
                        unfocusedContainerColor = pal.cardSurface,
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

/**
 * 工具卡里的文字操作：贴着卡片内边线起排（无额外水平内距，与 17sp 标题同一左起线），
 * 字号统一 14sp（原版 button_text_size），右端「清空」与右侧「共 N 段」同一右起线。
 */
@Composable
private fun ToolTextAction(
    label: String,
    color: Color,
    hint: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val pal = LocalLfPalette.current
    Text(
        label,
        color = if (enabled) color else pal.disabled,
        fontSize = 14.sp,
        modifier = Modifier
            .lfPressable(enabled = enabled, pressedBg = Color.Transparent, hint = hint, onClick = onClick)
            .padding(vertical = 8.dp),
    )
}

@Composable
private fun StepperRow(
    label: String,
    hintPrefix: String,
    enabled: Boolean,
    onStep: (Int) -> Unit,
) {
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
                hint = "$hintPrefix：${if (step > 0) "往后延" else "往前移"} ${abs(step)} 毫秒",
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
