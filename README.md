# 歌词工坊 · LyricForge

一个给本地歌曲**手工制作逐句歌词并嵌入歌曲文件**的 Android 工具。

定位很明确：**不做语音识别**。它只做四件事——

1. 用人声活动检测（VAD）自动标出「每句人声从哪开始、到哪结束」的时间区间；
2. 你点某个区间，播放器在**该区间内循环播放**；
3. 你听着自己填词，可微调起止时间（±10/50/100ms）、删区间、插区间，带撤销/重做；
4. 写完把歌词**嵌入歌曲文件本身**（ID3v2 USLT + SYLT），换任何支持内嵌歌词的播放器都能读到。

全程本地运行、不联网、不申请网络权限。

> 适用场景：歌曲本身没有内嵌歌词，或者你想给自己常听的歌做一份精确的手工歌词。

---

## 功能

- **扫描本机歌曲**：读取系统媒体库（MediaStore）列出全部音频文件，可按歌名/歌手搜索
- **人声分段**：内置 Silero VAD（629KB），一键生成所有「人声区间」，时间已摆好、文字留白
- **点区间循环播放**：点任意一句，就在该区间内循环，直到点「停止循环」或切到另一句
- **边听边填词**：点「填」弹出输入框，对话框打开期间该区间**继续循环播放**
- **精细时间微调**：选中某句后，起点 / 终点分别可 ±10 / 50 / 100 ms 调整
- **区间管理**：删行、下方插行、清空全部（全部可撤销/重做）
- **真实 PCM 波形**：波形图显示整首歌，循环区间高亮，点击波形定位
- **嵌入文件**：写入 ID3v2 `USLT`（标准 LRC，行级时间轴）与 `SYLT`（同步歌词帧），让第三方播放器跟随滚动
- **工程保存**：编辑中的歌词按歌曲保存在应用私有目录（JSON），下次打开自动恢复
- **日志导出**：页面右上角可一键导出运行日志，方便排查问题
- **界面**：参考 SmartisanMusic-Revived 的视觉语言，支持日间/夜间（跟随系统）

## 下载

前往 [Releases](../../releases) 下载最新 APK，直接安装即可。

- 包名：`com.lyricforge.app`
- 最低支持 Android 8.1（API 27），目标 API 36
- APK 内置 VAD 模型，无需联网下载任何东西

## 使用流程

1. 打开 App，授予「读取音频」权限，列表会出现本机歌曲
2. 点一首歌进入编辑页
3. 点顶部**「人声分段」**：稍等片刻，页面会出现一行行空白区间，格式如 `1.  00:12.30 ~ 00:15.80`
4. **点某一行** → 播放器开始在该区间循环播放；听清楚后点右侧**「填」**输入这一句的词
5. 时间不准：选中该行后用 `起点` / `终点` 的 ±10/50/100ms 微调；多/少一句用 `删` / `下方插行`
6. 全部填完，点底部**「嵌入文件」**写入歌曲文件，再用任意支持内嵌歌词的播放器验证

## 界面说明

- **首页**：歌单列表（歌名 / 歌手·专辑 / 时长），搜索框、重新扫描、日志导出
- **编辑器**：标题栏（歌名）、工具栏、波形与播放控制（红色圆形播放键）、起止微调、区间列表、底部操作栏（撤销 / 重做 / 保存 / 嵌入文件）

## 构建

### 环境要求

- JDK 21+（开发环境为 JDK 22）
- Android SDK：Platform 36、Build-Tools 36.0.0、Platform-Tools
- Gradle 由仓库自带 wrapper 提供（9.5.0）

### 步骤

```bash
# 1. 克隆
git clone https://github.com/ODDSTEP/LyricForge.git
cd LyricForge

# 2. 拉取构建所需的第三方原生库（约 56MB，不纳入仓库）
sh scripts/fetch-deps.sh

# 3. 配置 SDK 路径（任选其一）
#    设置环境变量 ANDROID_HOME，或创建 local.properties 写入 sdk.dir=...

# 4. 构建与测试
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Windows 下把 `./gradlew` 换成 `gradlew.bat`；`scripts/fetch-deps.sh` 可手动执行其中的下载命令，或直接下载
[sherpa-onnx-2.0.4.aar](https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-2.0.4.aar)
放到 `app/libs/`。

> APK 当前使用 debug key 签名（方便侧载安装）。正式分发请自备 JKS 签名，**不要把签名文件提交到仓库**。

## 仓库说明：提交什么 / 不提交什么

**提交进仓库：**
- `app/src/` 全部源码（Kotlin / 资源 / 单元测试）
- `app/src/main/assets/models/vad/silero_vad.onnx`（629KB 的 VAD 模型）
- Gradle 构建脚本与 wrapper（`gradlew`、`gradlew.bat`、`gradle/wrapper/`）
- `scripts/fetch-deps.sh`、`README.md`、`LICENSE`、`.gitignore`

**不提交（已在 `.gitignore` 中排除）：**
- `build/`、`app/build/`、`.gradle/`、`.kotlin/` 等构建产物与缓存
- `local.properties`（含本机 SDK 路径）
- `app/libs/*.aar`（56MB 第三方原生库，由脚本拉取）
- 任何 keystore / 签名文件、日志、IDE 配置
- 内部开发笔记（`AGENTS.md`）

**不在源码仓库里、而是放在 Releases：**
- 编译好的 APK 安装包

## 项目结构

```
app/src/main/java/com/lyricforge/app/
├── App.kt                     # 入口、导航、日志导出
├── audio/AudioDecoder.kt      # MediaCodec 解码为 16kHz 单声道 PCM
├── data/
│   ├── SongRepository.kt      # MediaStore 扫描本地歌曲
│   └── ProjectStore.kt        # 编辑工程持久化（JSON）
├── lyrics/
│   ├── LyricModels.kt         # 行/字/文档数据模型
│   ├── LyricParser.kt         # LRC / 增强LRC / YRC 解析与生成
│   └── TagWriter.kt           # USLT + SYLT 写入歌曲文件
├── recognition/
│   ├── ModelManager.kt        # 内置 VAD 模型释放到私有目录
│   └── VadSegmenter.kt        # Silero VAD 人声分段
├── ui/
│   ├── HomeScreen.kt          # 首页歌曲列表
│   ├── EditorScreen.kt        # 编辑页（区间循环播放 + 填词 + 微调）
│   ├── EditorViewModel.kt     # 编辑器状态机（撤销/重做）
│   ├── PlayerController.kt    # ExoPlayer 封装，区间循环播放
│   ├── WaveformView.kt        # PCM 波形自绘
│   ├── components/            # 通用 UI 组件（标题栏/分隔线/按钮等）
│   └── theme/LfTheme.kt       # 日间/夜间配色令牌
└── util/AppLogger.kt          # 文件日志 + 导出
```

## 致谢与借鉴

本项目站在以下开源项目之上，特此致谢：

| 项目 | 作者 / 组织 | 许可证 | 本项目如何使用 |
| --- | --- | --- | --- |
| [SmartisanMusic-Revived](https://github.com/ODDSTEP/SmartisanMusic-Revived) | ODDSTEP | GPL-3.0 | **代码与设计借鉴来源**：LRC / 增强 LRC / YRC 解析逻辑、USLT 歌词读写封装改写移植自其 `LyricsTextParser.kt` / `EmbeddedLyrics.kt` / `SongTagEditor.kt`；界面配色、标题栏、列表行、交互规范对照其 `ui/theme` 与 `ui/components` 实现。因借鉴了该项目代码，本项目整体同样以 GPL-3.0 发布。 |
| [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) | k2-fsa | Apache-2.0 | 使用其 Android AAR 的 VAD Kotlin API 与 onnxruntime 原生运行时 |
| [Silero VAD](https://github.com/snakers4/silero-vad) | Silero Team | MIT | 语音活动检测模型 `silero_vad.onnx`（随 APK 内置） |
| [jaudiotagger](https://bitbucket.org/ijabz/jaudiotagger) | Paul Taylor / JThink | LGPL | ID3v2 `USLT` / `SYLT` 标签读写 |
| [AndroidX Media3](https://github.com/androidx/media) | Android Open Source Project | Apache-2.0 | 音频播放（ExoPlayer） |
| [Jetpack Compose](https://developer.android.com/jetpack/compose) / [Kotlin](https://kotlinlang.org/) | Google / JetBrains | Apache-2.0 | 界面与开发语言 |

感谢以上所有作者的无私分享。

## 许可证

本项目以 **GNU General Public License v3.0** 发布，全文见 [LICENSE](LICENSE)。
你可以自由使用、修改、分发，但分发衍生作品时须同样以 GPL-3.0 开源并保留版权与致谢声明。

## 已知限制

- 人声分段依赖 Silero VAD，对带强伴奏/和声/喊叫的歌曲可能切得不准，可手动删行、插行、微调时间补救
- 嵌入写入依赖 `jaudiotagger` 支持的格式（MP3 / FLAC / M4A 等），部分特殊格式可能不支持
- 第三方播放器对逐句 LRC（USLT）和同步帧（SYLT）的支持不一，部分播放器可能只显示逐句或不显示
- 目前真机只验证过基础流程，未覆盖所有机型；如遇问题请导出日志提 Issue
- 当前 APK 为 debug 签名
