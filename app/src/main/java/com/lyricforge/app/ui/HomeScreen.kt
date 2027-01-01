package com.lyricforge.app.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyricforge.app.R
import com.lyricforge.app.data.Song
import com.lyricforge.app.data.SongRepository
import com.lyricforge.app.lyrics.LyricDocument
import com.lyricforge.app.lyrics.LyricSource
import com.lyricforge.app.ui.components.LfDrawableBackground
import com.lyricforge.app.ui.components.LfListRow
import com.lyricforge.app.ui.components.LfScaffold
import com.lyricforge.app.ui.components.LfSectionHeader
import com.lyricforge.app.ui.components.LfSectionHeaderText
import com.lyricforge.app.ui.components.LfTextAction
import com.lyricforge.app.ui.components.lfPressable
import com.lyricforge.app.ui.theme.LocalLfPalette

/**
 * 首页：顶栏（与状态栏同底色）+ 原版搜索条（白底 50dp、胶囊搜索框 32dp）+ 通栏白底列表。
 * 列表行规格取自原版 SmartisanSongRow：高 60dp、左缩进 18dp、标题 16sp #353539、
 * 副行 13sp #A4A7AC（格式徽章 PNG + “歌手 - 专辑”）、右侧原版 btn_more 图标。
 */
@Composable
fun HomeScreen(
    onOpenEditor: (Song, LyricDocument?, LyricSource) -> Unit,
    onOpenSettings: () -> Unit = {},
    onExportLog: () -> Unit = {},
) {
    val pal = LocalLfPalette.current
    val context = LocalContext.current
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var filter by remember { mutableStateOf("") }
    var hasPermission by remember { mutableStateOf(hasAudioPermission(context)) }
    var infoSong by remember { mutableStateOf<Song?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(hasPermission) {
        if (hasPermission) songs = SongRepository.scan(context)
    }

    val shown = songs.filter {
        it.title.contains(filter, true) || it.artist.contains(filter, true) || it.album.contains(filter, true)
    }

    LfScaffold(
        title = "歌词工坊",
        actions = listOf("设置" to onOpenSettings, "日志" to onExportLog),
        actionHints = mapOf(
            "设置" to "嵌入写回等全局开关，例如写回前是否自动备份原文件",
            "日志" to "导出运行日志。遇到问题时把日志发给开发者，方便定位",
        ),
    ) {
        if (!hasPermission) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    "需要读取本机音乐",
                    color = pal.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "授予权限后，这里会列出你手机里的全部歌曲",
                    color = pal.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                LfTextAction(
                    label = "授予音频读取权限",
                    onClick = {
                        permissionLauncher.launch(
                            if (android.os.Build.VERSION.SDK_INT >= 33)
                                android.Manifest.permission.READ_MEDIA_AUDIO
                            else android.Manifest.permission.READ_EXTERNAL_STORAGE
                        )
                    },
                    hint = "授予读取音频权限后，才能扫描手机里的歌曲",
                    fontSize = 16,
                    bold = true,
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                // 搜索条：原版 SearchTopBar 规格——白底通栏高 50dp，左右 6dp，
                // 胶囊搜索框高 32dp（search_field.9.png），左侧放大镜、右侧取消 X。
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .background(pal.barBackground)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LfSearchField(
                        value = filter,
                        onValueChange = { filter = it },
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier
                            .size(30.dp)
                            .lfPressable(
                                pressedBg = Color.Transparent,
                                hint = "清空搜索关键词",
                                onClick = { filter = "" },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painterResource(R.drawable.lf_search_cancel),
                            contentDescription = "清空搜索",
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                    item(key = "section") {
                        LfSectionHeader {
                            LfSectionHeaderText(
                                if (filter.isBlank()) "本地歌曲（${songs.size}）" else "匹配结果（${shown.size}）",
                                Modifier.weight(1f),
                            )
                            Text(
                                "重新扫描",
                                color = pal.actionBlue,
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .lfPressable(
                                        pressedBg = Color.Transparent,
                                        hint = "重新扫描本机音乐，新加入的歌曲会出现在列表里",
                                        onClick = { songs = SongRepository.scan(context) },
                                    )
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (shown.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                if (songs.isEmpty()) "没有扫描到歌曲" else "没有匹配的歌曲",
                                color = pal.textPlaceholder,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                            )
                        }
                    } else {
                        itemsIndexed(shown, key = { _, song -> song.id }) { idx, song ->
                            LfListRow(
                                index = idx,
                                count = shown.size,
                                hint = "点一下：进入这首歌的歌词编辑",
                                onClick = { onOpenEditor(song, null, LyricSource.MANUAL) },
                            ) {
                                Column(Modifier.weight(1f)) {
                                    // 原版 SmartisanSongRow：标题 text_size_large 16sp / setting_item_text_color
                                    Text(
                                        song.title,
                                        color = pal.textPrimary,
                                        fontSize = 16.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        // 原版 audio_quality_*.png 徽章（WAV 67x55 / FLAC 78x55 @xxhdpi），end 6dp
                                        badgeResFor(song.format)?.let { badge ->
                                            Image(
                                                painterResource(badge),
                                                contentDescription = song.format,
                                                modifier = Modifier.padding(end = 6.dp),
                                            )
                                        }
                                        // 原版 list_text_color_small + text_size_micro(13sp)，格式「歌手 - 专辑」
                                        Text(
                                            "${song.artist} - ${song.album}",
                                            color = pal.textSecondary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                // 原版行尾 btn_more.png（90x90 @xxhdpi = 30dp）
                                Image(
                                    painterResource(R.drawable.lf_btn_more),
                                    contentDescription = "更多",
                                    modifier = Modifier
                                        .size(30.dp)
                                        .lfPressable(
                                            pressedBg = Color.Transparent,
                                            hint = "查看这首歌的文件信息",
                                            onClick = { infoSong = song },
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    infoSong?.let { song ->
        AlertDialog(
            onDismissRequest = { infoSong = null },
            containerColor = pal.cardSurface,
            shape = RoundedCornerShape(10.dp),
            title = { Text(song.title, color = pal.textPrimary, fontSize = 16.sp) },
            text = {
                Column {
                    Text("歌手：${song.artist}", color = pal.textSecondary, fontSize = 13.sp)
                    Text("专辑：${song.album}", color = pal.textSecondary, fontSize = 13.sp)
                    Text("格式：${song.format}　时长：${fmtDuration(song.durationMs)}", color = pal.textSecondary, fontSize = 13.sp)
                    Text("路径：${song.path}", color = pal.textSecondary, fontSize = 13.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { infoSong = null }) { Text("关闭", color = pal.actionBlue, fontSize = 14.sp) }
            },
        )
    }
}

/**
 * 原版 SearchField（GlobalSearchScreen.kt）：BasicTextField 高 32dp，
 * 背景 search_field.9.png，左图标 search_bar_left_icon.png（宽 24dp、高 30dp、start 6dp），
 * 文本 start 36dp，输入文字 15sp。
 */
@Composable
private fun LfSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pal = LocalLfPalette.current
    val focusManager: FocusManager = LocalFocusManager.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = pal.textPrimary, fontSize = 15.sp),
        cursorBrush = SolidColor(pal.accentRed),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        modifier = modifier.height(32.dp),
        decorationBox = { innerTextField ->
            Box(Modifier.fillMaxSize()) {
                LfDrawableBackground(R.drawable.lf_search_field, Modifier.matchParentSize())
                Image(
                    painterResource(R.drawable.lf_search_icon),
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 6.dp)
                        .width(24.dp)
                        .height(30.dp),
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .padding(start = 36.dp, end = if (value.isNotEmpty()) 30.dp else 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            "搜索歌曲、歌手或专辑",
                            color = pal.textPlaceholder,
                            fontSize = 14.sp,
                            maxLines = 1,
                        )
                    }
                    innerTextField()
                }
                if (value.isNotEmpty()) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .align(Alignment.CenterEnd)
                            .lfPressable(
                                pressedBg = Color.Transparent,
                                hint = "清空搜索关键词",
                                onClick = { onValueChange("") },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painterResource(R.drawable.lf_search_clear),
                            contentDescription = "清空",
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }
        },
    )
}

/** 原版 audio_quality_*.png 徽章映射（MP3/M4A 等原版无徽章的不显示） */
private fun badgeResFor(format: String): Int? = when (format.uppercase()) {
    "WAV" -> R.drawable.lf_badge_wav
    "FLAC" -> R.drawable.lf_badge_flac
    "APE" -> R.drawable.lf_badge_ape
    "AIFF", "AIFF-C" -> R.drawable.lf_badge_aiff
    "ALAC" -> R.drawable.lf_badge_alac
    "CUE" -> R.drawable.lf_badge_cue
    "DSD", "DSF", "DFF" -> R.drawable.lf_badge_dsd
    else -> null
}

private fun fmtDuration(ms: Long): String {
    val totalSec = ms / 1000
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

private fun hasAudioPermission(context: Context): Boolean {
    val perm = if (android.os.Build.VERSION.SDK_INT >= 33)
        android.Manifest.permission.READ_MEDIA_AUDIO
    else android.Manifest.permission.READ_EXTERNAL_STORAGE
    return androidx.core.content.ContextCompat.checkSelfPermission(context, perm) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
}
