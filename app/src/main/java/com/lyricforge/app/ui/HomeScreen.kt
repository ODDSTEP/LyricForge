package com.lyricforge.app.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyricforge.app.data.Song
import com.lyricforge.app.data.SongRepository
import com.lyricforge.app.lyrics.LyricDocument
import com.lyricforge.app.lyrics.LyricSource
import com.lyricforge.app.ui.components.LfDivider
import com.lyricforge.app.ui.components.LfTextAction
import com.lyricforge.app.ui.components.LfTitleBar
import com.lyricforge.app.ui.components.lfPressable
import com.lyricforge.app.ui.theme.LocalLfPalette

/** 首页：锤子音乐列表风格——白底、居中标题栏、细线分隔、17sp 标题 + 12sp 副标题 */
@Composable
fun HomeScreen(
    onOpenEditor: (Song, LyricDocument?, LyricSource) -> Unit,
    onExportLog: () -> Unit = {},
) {
    val pal = LocalLfPalette.current
    val context = LocalContext.current
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var filter by remember { mutableStateOf("") }
    var hasPermission by remember { mutableStateOf(hasAudioPermission(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(hasPermission) {
        if (hasPermission) songs = SongRepository.scan(context)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(pal.pageBackground)
            .statusBarsPadding()
    ) {
        LfTitleBar(
            title = "歌词工坊",
            actions = listOf("日志" to onExportLog),
        )

        if (!hasPermission) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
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
                    fontSize = 16,
                    bold = true,
                )
            }
        } else {
            // 搜索框：浅灰底 + 小圆角
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .height(36.dp)
                    .background(pal.surfaceSoft, RoundedCornerShape(4.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    singleLine = true,
                    textStyle = TextStyle(color = pal.textPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(pal.accentRed),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (filter.isEmpty()) {
                                Text("搜索歌曲", color = pal.textPlaceholder, fontSize = 14.sp)
                            }
                            inner()
                        }
                    },
                )
                if (filter.isNotEmpty()) {
                    LfTextAction(label = "清", onClick = { filter = "" }, color = pal.textSecondary, fontSize = 13)
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "全部歌曲 (${songs.size})",
                    color = pal.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                LfTextAction(
                    label = "重新扫描",
                    onClick = { songs = SongRepository.scan(context) },
                    fontSize = 13,
                )
            }

            LazyColumn(Modifier.fillMaxSize().navigationBarsPadding()) {
                items(songs.filter {
                    it.title.contains(filter, true) || it.artist.contains(filter, true)
                }) { song ->
                    Column {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .lfPressable(pressedBg = pal.surfaceSoft) {
                                    onOpenEditor(song, null, LyricSource.MANUAL)
                                }
                                .padding(start = 18.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    song.title,
                                    color = pal.textPrimary,
                                    fontSize = 17.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" · "),
                                    color = pal.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (song.durationMs > 0) {
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    fmtDuration(song.durationMs),
                                    color = pal.textSecondary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        LfDivider(startInset = 18.dp)
                    }
                }
                if (songs.isEmpty()) {
                    item {
                        Text(
                            "没有扫描到歌曲",
                            color = pal.textPlaceholder,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 60.dp),
                        )
                    }
                }
            }
        }
    }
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
