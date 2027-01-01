package com.lyricforge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyricforge.app.data.AppSettings
import com.lyricforge.app.lyrics.EmbedBackup
import com.lyricforge.app.ui.components.LfCard
import com.lyricforge.app.ui.components.LfDivider
import com.lyricforge.app.ui.components.LfScaffold
import com.lyricforge.app.ui.components.LfSectionHeader
import com.lyricforge.app.ui.components.LfSectionHeaderText
import com.lyricforge.app.ui.components.LfSwitch
import com.lyricforge.app.ui.components.lfPressable
import com.lyricforge.app.ui.theme.LocalLfPalette

/**
 * 设置页：当前只有「嵌入写回」一节。行规格沿用编辑器来源行口径——
 * 17sp 主标题 + 13.5sp 说明，开关为原版 SwitchEx 位图组件（LfSwitch）。
 */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val pal = LocalLfPalette.current
    val context = LocalContext.current
    var backupOn by remember { mutableStateOf(AppSettings.backupBeforeEmbed(context)) }

    LfScaffold(title = "设置", onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LfSectionHeader {
                LfSectionHeaderText("嵌入写回")
            }
            LfCard {
                Column(Modifier.fillMaxWidth()) {
                    // 开关行：整行可点（与原版设置行一致，点击行体切换开关）
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .lfPressable(
                                pressedBg = pal.rowPressed,
                                hint = "开启后，每次把歌词写进歌曲文件前，先把原文件完整复制一份到 ${EmbedBackup.DIR_HINT}，防止写入被中断时把歌弄坏",
                                onClick = {
                                    val next = !backupOn
                                    backupOn = next
                                    AppSettings.setBackupBeforeEmbed(context, next)
                                },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "嵌入前备份原文件",
                            color = pal.textPrimary,
                            fontSize = 17.sp,
                            modifier = Modifier.weight(1f),
                        )
                        LfSwitch(
                            checked = backupOn,
                            onCheckedChange = { next ->
                                backupOn = next
                                AppSettings.setBackupBeforeEmbed(context, next)
                            },
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                    LfDivider(modifier = Modifier.padding(top = 2.dp))
                    Text(
                        "备份放在 ${EmbedBackup.DIR_HINT}（文件管理器可见），"
                            + "写回成功自动清理副本；写回失败或被中断时副本保留，"
                            + "状态栏会给出位置，可用副本恢复原文件。",
                        color = pal.textSecondary,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 2.dp),
                    )
                    Text(
                        if (backupOn) "当前：写回前自动备份" else "当前：直接写回（无备份兜底）",
                        color = if (backupOn) pal.actionBlue else pal.textSecondary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                    )
                }
            }
        }
    }
}
