# 歌词工坊 · LyricForge

<p align="center"><img src="docs/icon.png" width="160" alt="歌词工坊 LyricForge 图标"></p>

给本地歌曲手工制作逐句歌词、并把歌词嵌入歌曲文件的 Android 工具。

**不做语音识别。** 它只做四件事：

1. 自动标出每句人声从哪开始、到哪结束（人声活动检测 VAD）；
2. 点某个区间，就在这个区间里循环播放；
3. 你听着自己填词，可微调起止时间、删行、插行；
4. 把歌词写进歌曲文件本身，换播放器也能读到。

全程离线运行，不申请网络权限。

## 功能

- **扫描本机歌曲**：列出手机里的全部音频文件，支持搜索
- **人声分段**：一键检测人声起止，生成空白时间区间，时间已摆好、文字留给你
- **区间循环播放**：点任意一句即在该区间循环，直到点「停止循环」或切到另一句
- **边听边填词**：点「填」弹出输入框，对话框打开期间该区间继续循环播放
- **精细微调**：选中某句后，起点 / 终点可 ±10 / 50 / 100 ms 调整
- **区间管理**：删行、下方插行、清空，支持撤销 / 重做
- **波形显示**：真实 PCM 波形，循环区间高亮，点击波形定位播放位置
- **嵌入歌曲文件**：写入 ID3v2 `USLT`（标准 LRC 行级时间轴）与 `SYLT`（同步歌词帧）
- **写回前自动备份**：嵌入前先把原文件完整复制到「下载/LyricForge/backup/」；写回成功自动清理副本，失败保留以便恢复（可在设置页关闭）
- **工程自动保存**：编辑进度按歌曲保存，下次打开自动恢复
- **日间 / 夜间主题**：跟随系统切换

## 下载

前往 [Releases](https://github.com/ODDSTEP/LyricForge/releases) 下载最新 APK 安装。

- 包名：`com.lyricforge.app`
- 支持 Android 8.1 及以上
- 安装包已内置所需模型，打开即用

## 使用步骤

1. 打开 App，授予「读取音频」权限，选择一首歌
2. 点击「人声分段」，稍等片刻，页面出现一行行空白时间区间
3. 点某一行 → 该区间循环播放；听清后点「填」写下这一句的歌词
4. 时间不准就用「起点 / 终点 ±10/50/100ms」微调；多句少句用「删」或「下方插行」
5. 全部填完，点「嵌入文件」写入歌曲；之后用任意支持内嵌歌词的播放器都能跟着滚动

> 写回前会自动备份原文件到「下载/LyricForge/backup/」（写回成功自动清理，失败保留供恢复；首页「设置」里可关闭）。

## 构建

环境：JDK 21+、Android SDK（Platform 36、Build-Tools 36.0.0）。

```bash
git clone https://github.com/ODDSTEP/LyricForge.git
cd LyricForge

# 拉取构建依赖的原生库（约 56MB）
sh scripts/fetch-deps.sh

# 配置 Android SDK（设置 ANDROID_HOME 环境变量，或创建 local.properties 写入 sdk.dir=...）

./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Windows 下把 `./gradlew` 换成 `gradlew.bat`。

## 开发数据

开发过程统计（代码行数、版本迭代、提交记录、历史快照等）公开在独立仓库：

- 数据仓库：[ODDSTEP/LyricForge-dev-stats](https://github.com/ODDSTEP/LyricForge-dev-stats)
- 在线数据页：[oddstep.github.io/LyricForge-dev-stats](https://oddstep.github.io/LyricForge-dev-stats/)

## 致谢与借鉴

本项目基于以下开源项目，特此致谢：

| 项目 | 作者 / 组织 | 许可证 | 用途 |
| --- | --- | --- | --- |
| [SmartisanMusic-Revived](https://github.com/ODDSTEP/SmartisanMusic-Revived) | ODDSTEP | GPL-3.0 | 歌词解析与标签写入逻辑的借鉴来源，界面视觉规范参考其实现 |
| [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) | k2-fsa | Apache-2.0 | 人声活动检测的 Kotlin API 与运行时 |
| [Silero VAD](https://github.com/snakers4/silero-vad) | Silero Team | MIT | 人声检测模型 `silero_vad.onnx` |
| [jaudiotagger](https://bitbucket.org/ijabz/jaudiotagger) | Paul Taylor / JThink | LGPL | ID3v2 `USLT` / `SYLT` 读写 |
| [AndroidX Media3](https://github.com/androidx/media) | Android Open Source Project | Apache-2.0 | 音频播放 |
| [Jetpack Compose](https://developer.android.com/jetpack/compose) / [Kotlin](https://kotlinlang.org/) | Google / JetBrains | Apache-2.0 | 界面与开发语言 |

## 许可证

本项目以 **GNU General Public License v3.0** 发布，全文见 [LICENSE](LICENSE)。

## 已知限制

- 带强伴奏、和声或喊叫的歌曲，人声区间可能切得不准，可以手动删行、插行、微调时间
- 歌词嵌入支持 MP3 / FLAC / M4A 等常见格式，个别特殊格式可能不支持
- 不同播放器对内嵌歌词的显示方式不一样，部分播放器可能只显示逐句或不显示
- 使用中遇到问题，可在 App 内「日志」导出运行日志并提交 Issue
