package com.lyricforge.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.lyricforge.app.data.AppSettings
import com.lyricforge.app.lyrics.EmbedBackup
import com.lyricforge.app.lyrics.TagWriter
import com.lyricforge.app.recognition.ModelManager
import com.lyricforge.app.ui.EditorScreen
import com.lyricforge.app.ui.EditorViewModel
import com.lyricforge.app.ui.HomeScreen
import com.lyricforge.app.ui.PlayerController
import com.lyricforge.app.ui.SettingsScreen
import com.lyricforge.app.ui.components.LfHintState
import com.lyricforge.app.ui.components.LocalLfHint
import com.lyricforge.app.ui.theme.LfTheme
import com.lyricforge.app.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLogger.init(this)
        AppLogger.checkUnfinishedPhase(this)
        AppLogger.i("App", "=== LyricForge 启动 ===")
        AppLogger.phase(this, "启动-检查崩溃报告")
        val crash = AppLogger.readCrashReport(this)
        AppLogger.phase(this, "启动-加载界面")
        setContent {
            LfTheme {
                var showCrash by remember { mutableStateOf(crash != null) }
                if (showCrash && crash != null) {
                    CrashReportScreen(
                        report = crash,
                        onContinue = {
                            AppLogger.clearCrashReport(this)
                            showCrash = false
                        },
                    )
                } else {
                    AppNav()
                }
            }
        }
    }
}

/** 上次崩溃报告界面：极简，只用系统控件，不依赖任何图片/自定义资源，避免它自己也崩。 */
@Composable
private fun CrashReportScreen(report: String, onContinue: () -> Unit) {
    val context = LocalContext.current
    val scroll = rememberScrollState()
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(Color.White)
            .verticalScroll(scroll)
            .padding(16.dp)
    ) {
        Text("检测到上次启动崩溃", color = Color(0xFFD84315), fontSize = 19.sp)
        Text(
            "请把下面的信息复制发给开发者，或到手机「下载」目录找 LyricForge_崩溃报告.txt。",
            fontSize = 13.sp,
            color = Color(0xFF666666),
            modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
        )
        Text(
            report,
            fontSize = 11.sp,
            color = Color(0xFF222222),
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFF5F5F5))
                .padding(8.dp),
        )
        Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Button(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("崩溃报告", report))
                Toast.makeText(context, "已复制崩溃报告", Toast.LENGTH_SHORT).show()
            }) { Text("复制报告") }
            Button(
                onClick = onContinue,
                modifier = Modifier.padding(start = 8.dp),
            ) { Text("继续进入") }
        }
    }
}

@Composable
fun AppNav() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    AppLogger.phase(context, "AppNav-开始")
    val nav = rememberNavController()
    val vm: EditorViewModel = viewModel()
    LaunchedEffect(Unit) { vm.attach(context) }

    AppLogger.phase(context, "AppNav-构造播放器")
    val player = remember { PlayerController(context) }
    // 长按说明气泡：全局共享，任何一个带 hint 的按钮长按都会弹到当前页面
    val hintState = remember { LfHintState() }

    AppLogger.phase(context, "AppNav-组合NavHost")
    CompositionLocalProvider(LocalLfHint provides hintState) {
        NavHost(navController = nav, startDestination = "home") {
            composable("home") {
                AppLogger.phase(context, "HomeScreen-组合开始")
                HomeScreen(
                    onOpenEditor = { song, doc, source ->
                        vm.loadSong(song, doc, source)
                        player.load(song.path)
                        nav.navigate("editor")
                    },
                    onOpenSettings = { nav.navigate("settings") },
                    onExportLog = { shareLog(context) },
                )
            }
            composable("settings") {
                SettingsScreen(onBack = { nav.popBackStack() })
            }
            composable("editor") {
                EditorScreen(
                    vm = vm,
                    player = player,
                    onBack = { nav.popBackStack() },
                    onEmbed = {
                        val s = vm.state.value
                        if (s.song != null && s.doc != null) {
                            val song = s.song
                            val doc = s.doc
                            AppLogger.i("Embed", "嵌入开始: ${song.path}")
                            scope.launch {
                                // 备份 + 写大文件都在 IO 线程，主线程只收结果
                                val r = withContext(Dispatchers.IO) {
                                    val createBackup: ((File) -> EmbedBackup.Ref?)? =
                                        if (AppSettings.backupBeforeEmbed(context)) {
                                            { src -> EmbedBackup.create(context, src) }
                                        } else null
                                    TagWriter.embed(song.path, doc, writeSylt = true, createBackup = createBackup)
                                }
                                AppLogger.i("Embed", "嵌入结果: ok=${r.ok} msg=${r.message}")
                                vm.setStatus(r.message)
                            }
                        }
                    },
                    onExportLog = { shareLog(context) },
                )
            }
        }
    }
}

/** 分享日志文件，方便真机抓日志 */
private fun shareLog(context: android.content.Context) {
    try {
        val f = AppLogger.logFile(context)
        if (!f.exists()) { AppLogger.w("Log", "日志文件不存在"); return }
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "LyricForge 日志")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "导出日志"))
    } catch (e: Throwable) {
        AppLogger.e("Log", "导出日志失败", e)
    }
}
