package com.lyricforge.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.lyricforge.app.lyrics.TagWriter
import com.lyricforge.app.recognition.ModelManager
import com.lyricforge.app.ui.EditorScreen
import com.lyricforge.app.ui.EditorViewModel
import com.lyricforge.app.ui.HomeScreen
import com.lyricforge.app.ui.PlayerController
import com.lyricforge.app.ui.theme.LfTheme
import com.lyricforge.app.util.AppLogger

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLogger.init(this)
        AppLogger.checkUnfinishedPhase(this)
        AppLogger.i("App", "=== LyricForge 启动 ===")
        // 清理历史版本遗留的 ASR/FA 大模型目录，释放手机空间
        Thread { ModelManager.cleanupLegacyModels(this) }.start()
        setContent { LfTheme { AppNav() } }
    }
}

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val context = LocalContext.current
    val vm: EditorViewModel = viewModel()
    LaunchedEffect(Unit) { vm.attach(context) }

    val player = remember { PlayerController(context) }

    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onOpenEditor = { song, doc, source ->
                    vm.loadSong(song, doc, source)
                    player.load(song.path)
                    nav.navigate("editor")
                },
                onExportLog = { shareLog(context) },
            )
        }
        composable("editor") {
            EditorScreen(
                vm = vm,
                player = player,
                onBack = { nav.popBackStack() },
                onEmbed = {
                    val s = vm.state.value
                    if (s.song != null && s.doc != null) {
                        AppLogger.i("Embed", "嵌入开始: ${s.song.path}")
                        val r = TagWriter.embed(s.song.path, s.doc, writeSylt = true)
                        AppLogger.i("Embed", "嵌入结果: ok=${r.ok} msg=${r.message}")
                        vm.setStatus(r.message)
                    }
                },
                onExportLog = { shareLog(context) },
            )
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
