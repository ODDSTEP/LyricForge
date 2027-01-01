package com.lyricforge.app.ui.components

import android.graphics.Rect
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import com.lyricforge.app.R
import com.lyricforge.app.ui.theme.LocalLfPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * 尺寸全部取自锤子音乐 SmartisanMusic-Revived：
 * title_bar_height=50dp、title_bar_shadow_height=14dp、listview_item_height=60dp、
 * listview_items_margin_left=18dp、listview_dividerHeight=0.67dp、
 * SectionLetterHeader 高 26dp（分组字母栏）。
 */
val LfTitleBarHeight = 50.dp
val LfBottomBarHeight = 48.dp
val LfShadowHeight = 14.dp
val LfListRowHeight = 60.dp
val LfSectionHeaderHeight = 26.dp

/**
 * 长按提示状态：纯工具界面里按钮多为短标签，长按弹出一条说明气泡告诉用户它干什么。
 * 由 AppNav 在根部提供，任意可点击组件传 hint 即可。
 */
@Stable
class LfHintState {
    var message by mutableStateOf<String?>(null)
    var seq by mutableIntStateOf(0)

    fun show(msg: String) {
        message = msg
        seq++
    }
}

val LocalLfHint = staticCompositionLocalOf<LfHintState?> { null }

/**
 * 用 Android Drawable 绘制资源层（原版 SmartisanDrawablePainter / DrawablePainterOwner 的最小等价物）。
 * 注意：painterResource 只支持 VectorDrawable 与位图，不能加载 <bitmap tileMode="repeat"> 这类 XML
 * drawable（会抛 IllegalArgumentException）；9-patch（.9.png）也必须经 Drawable 才能按标记拉伸。
 * 统一用 ContextCompat 取 Drawable，在 drawBehind 里 setBounds 后绘制。
 */
@Composable
private fun LfDrawableLayer(
    resId: Int,
    modifier: Modifier = Modifier,
    flip: Boolean = false,
) {
    val context = LocalContext.current
    val drawable = remember(resId, context) { ContextCompat.getDrawable(context, resId)?.mutate() }
    Box(
        modifier
            .graphicsLayer { scaleY = if (flip) -1f else 1f }
            .drawBehind {
                drawable?.let { d ->
                    drawIntoCanvas { canvas ->
                        d.setBounds(0, 0, size.width.toInt(), size.height.toInt())
                        d.draw(canvas.nativeCanvas)
                    }
                }
            }
    )
}

/** 供页面内自定义 drawable（搜索胶囊 search_field.9.png 等）复用 */
@Composable
fun LfDrawableBackground(resId: Int, modifier: Modifier = Modifier) {
    LfDrawableLayer(resId, modifier)
}

/** 竖纹背景：原版 account_background.xml（<bitmap tileMode="repeat"> 包 common_bg.png，日/夜各一张） */
@Composable
private fun LfPageTexture(modifier: Modifier = Modifier) {
    LfDrawableLayer(R.drawable.lf_page_bg, modifier)
}

/** 顶栏向内容方向的 14dp 投影（原版 title_bar_shadow.9.png，压在内容之上、不占布局高度） */
@Composable
private fun LfChromeShadow(modifier: Modifier = Modifier, flip: Boolean = false) {
    LfDrawableLayer(R.drawable.lf_title_bar_shadow, modifier, flip)
}

/**
 * 页面骨架（对齐锤子音乐壳层）：
 * 1. 顶栏：状态栏区域与 50dp 标题栏同为 barBackground（纯白/夜 #292C31），二者无分界；
 *    14dp 投影从栏体下沿向下压住内容（不是占位白条）。
 * 2. 内容：weight(1f) 占满剩余高度，竖纹底 + 页面内容。
 * 3. 底栏（可选）：与顶栏同色，14dp 翻转投影画在栏体上方。
 * 4. 最上层：长按提示气泡。
 */
@Composable
fun LfScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: List<Pair<String, () -> Unit>> = emptyList(),
    actionHints: Map<String, String> = emptyMap(),
    bottomBar: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pal = LocalLfPalette.current
    val hintState = LocalLfHint.current

    LaunchedEffect(hintState?.seq) {
        if (hintState?.message != null) {
            delay(2800)
            hintState.message = null
        }
    }

    Box(Modifier.fillMaxSize().background(pal.pageBackground)) {
        Column(Modifier.fillMaxSize()) {
            // 1) 顶栏：状态栏 + 标题栏同一底色；投影压在内容上（Out of bounds 绘制，不占位）
            Box(Modifier.fillMaxWidth().zIndex(4f)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(pal.barBackground)
                        .statusBarsPadding(),
                ) {
                    TitleBarContent(title = title, onBack = onBack, actions = actions, actionHints = actionHints)
                }
                LfChromeShadow(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = LfShadowHeight)
                        .fillMaxWidth()
                        .height(LfShadowHeight),
                )
            }

            // 2) 内容：竖纹底 + 页面内容，高度由 weight 明确给定
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LfPageTexture(Modifier.fillMaxSize())
                Column(Modifier.fillMaxSize()) { content() }
            }

            // 3) 底栏：与顶栏同色；翻转投影画在栏体上方。
            // 注意：底栏背景只铺满自身（不能再用 fillMaxSize 的子节点，否则会吃掉整屏高度）。
            if (bottomBar != null) {
                Box(Modifier.fillMaxWidth().zIndex(4f)) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .background(pal.barBackground),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().height(LfBottomBarHeight),
                            verticalAlignment = Alignment.CenterVertically,
                            content = bottomBar,
                        )
                    }
                    LfChromeShadow(
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = -LfShadowHeight)
                            .fillMaxWidth()
                            .height(LfShadowHeight),
                        flip = true,
                    )
                }
            }
        }

        // 4) 长按提示气泡
        val hintMsg = hintState?.message
        if (hintMsg != null) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(6f)
                    .navigationBarsPadding()
                    .padding(
                        start = 24.dp,
                        end = 24.dp,
                        bottom = (if (bottomBar != null) LfBottomBarHeight else 0.dp) + 10.dp,
                    )
            ) {
                Text(
                    hintMsg,
                    color = Color.White,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .background(Color(0xE6242424), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun TitleBarContent(
    title: String,
    onBack: (() -> Unit)?,
    actions: List<Pair<String, () -> Unit>>,
    actionHints: Map<String, String>,
) {
    val pal = LocalLfPalette.current
    Box(Modifier.fillMaxWidth().height(LfTitleBarHeight)) {
        if (onBack != null) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(36.dp)
                    .lfPressable(pressedBg = Color.Transparent, hint = "返回上一页", onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                BackChevron(color = pal.titleColor)
            }
        }
        Text(
            title,
            color = pal.titleColor,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 64.dp),
        )
        Row(
            Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEach { (label, onClick) ->
                LfTextAction(
                    label = label,
                    onClick = onClick,
                    hint = actionHints[label],
                    color = pal.actionBlue,
                )
            }
        }
    }
}

@Composable
private fun BackChevron(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val stroke = 2.2.dp.toPx()
        val path = Path().apply {
            moveTo(size.width * 0.64f, size.height * 0.18f)
            lineTo(size.width * 0.32f, size.height * 0.50f)
            lineTo(size.width * 0.64f, size.height * 0.82f)
        }
        drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** 0.67dp 细分隔线（原版 listview_dividerHeight / listview_divider_color） */
@Composable
fun LfDivider(
    modifier: Modifier = Modifier,
    startInset: Dp = 0.dp,
    endInset: Dp = 0.dp,
    color: Color = LocalLfPalette.current.divider,
) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = startInset, end = endInset)
            .height(0.67.dp)
            .background(color)
    )
}

/**
 * 按压反馈：无波纹，按下换底色；禁用态不响应。
 * 传 hint 时长按弹出说明气泡（带轻微震动）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.lfPressable(
    enabled: Boolean = true,
    pressedBg: Color = LocalLfPalette.current.surfaceSoft,
    hint: String? = null,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hintState = LocalLfHint.current
    val haptic = LocalHapticFeedback.current
    val base = this.background(if (pressed && enabled) pressedBg else Color.Transparent)
    if (!enabled) return base
    return if (hint != null) {
        base.combinedClickable(
            interactionSource = source,
            indication = null,
            onClick = onClick,
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                hintState?.show(hint)
            },
        )
    } else {
        base.clickable(interactionSource = source, indication = null, onClick = onClick)
    }
}

/** 纯文字操作按钮（无底、按下变浅），可长按看说明 */
@Composable
fun LfTextAction(
    label: String,
    onClick: () -> Unit,
    hint: String? = null,
    enabled: Boolean = true,
    color: Color = LocalLfPalette.current.actionBlue,
    fontSize: Int = 15,
    bold: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val pal = LocalLfPalette.current
    val fg = if (enabled) color else pal.disabled
    Box(
        modifier
            .padding(horizontal = 4.dp)
            .lfPressable(enabled = enabled, pressedBg = Color.Transparent, hint = hint, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = fg,
            fontSize = fontSize.sp,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/** 轻量文本芯片（±时间步进按钮）：浅灰底、小圆角、长按给说明 */
@Composable
fun LfChip(
    label: String,
    onClick: () -> Unit,
    hint: String? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val pal = LocalLfPalette.current
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .lfPressable(enabled = enabled, pressedBg = Color.Transparent, hint = hint, onClick = onClick)
            .background(pal.surfaceSoft, RoundedCornerShape(4.dp))
            .padding(horizontal = 7.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = pal.textPrimary, fontSize = 12.sp)
    }
}

/** 圆形播放/暂停按钮：品牌红底白图形，长按给说明 */
@Composable
fun LfPlayButton(
    playing: Boolean,
    onClick: () -> Unit,
    hint: String? = null,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    val pal = LocalLfPalette.current
    Box(
        modifier
            .size(size)
            .lfPressable(pressedBg = Color.Transparent, hint = hint, onClick = onClick)
            .background(pal.accentRed, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.42f)) {
            if (playing) {
                val barW = this.size.width * 0.26f
                val gap = this.size.width * 0.16f
                val h = this.size.height
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(this.size.width / 2 - gap / 2 - barW, 0f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 4, barW / 4),
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(this.size.width / 2 + gap / 2, 0f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 4, barW / 4),
                )
            } else {
                val path = Path().apply {
                    moveTo(this@Canvas.size.width * 0.14f, 0f)
                    lineTo(this@Canvas.size.width, this@Canvas.size.height * 0.5f)
                    lineTo(this@Canvas.size.width * 0.14f, this@Canvas.size.height)
                    close()
                }
                drawPath(path, Color.White)
            }
        }
    }
}

/**
 * 按字母分组条（原版 SectionLetterHeader）：通栏 26dp、背景 smartlist_header_bg
 * （浅 #FBFBFB / 夜 #292C31）、左缩进 18dp、13.5sp 文字色 #9A000000 / 夜 #F2F2F2。
 * 歌曲列表的分组标题、编辑器吸顶的「歌词区间」标题都用它。
 */
@Composable
fun LfSectionHeader(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val pal = LocalLfPalette.current
    Row(
        modifier
            .fillMaxWidth()
            .height(LfSectionHeaderHeight)
            .background(pal.sectionHeaderBg)
            .padding(start = 18.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** 分组条里的标题文字（13.5sp，原版 SectionLetterHeader 字号） */
@Composable
fun LfSectionHeaderText(text: String, modifier: Modifier = Modifier) {
    val pal = LocalLfPalette.current
    Text(
        text,
        color = pal.sectionHeaderText,
        fontSize = 13.5.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** 卡片上方的分组标题（13.5sp 粗体、#80000000 / 夜间 #9FA1A4） */
@Composable
fun LfSectionTitle(text: String, modifier: Modifier = Modifier) {
    val pal = LocalLfPalette.current
    Text(
        text,
        color = pal.sectionTitleColor,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier,
    )
}

/**
 * 列表式行（锤子音乐歌曲行原版规格）：通栏白底、固定 60dp 高、左缩进 18dp、
 * 按压换 list_selection_background、底部 0.67dp 细线（listview_divider_color）。
 * 歌曲列表与歌词区间列表共用，行高完全一致。
 */
@Composable
fun LfListRow(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    hint: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val pal = LocalLfPalette.current
    // 通栏白底在下，调用方传入的 modifier（选中/循环高亮底色）叠在上面
    Column(Modifier.fillMaxWidth().background(pal.cardSurface).then(modifier)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(LfListRowHeight)
                .then(
                    if (onClick != null) {
                        Modifier.lfPressable(pressedBg = pal.rowPressed, hint = hint, onClick = onClick)
                    } else Modifier
                )
                .padding(start = 18.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        LfDivider()
    }
}

/**
 * 通用白卡片（原版 OnlineCard / smartisanShadowBackground 规格）：
 * - 外距：仅水平 12dp（list_item_left_right_margin），上下间距由页面统一控制，
 *   保证卡片到顶栏 / 卡片之间 / 卡片到分组标题栏的间距都与左右边距同为 12dp
 * - 形状：10dp 圆角 + 1px #14000000 / 夜 #14FFFFFF 描边（group_list_single_with_border）
 * - 阴影：list_content_item_single_shadow.9.png（按 9-patch padding 向外扩出，不是随手画的渐变）
 * - 内距：水平 14dp、垂直 12dp
 */
@Composable
fun LfCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pal = LocalLfPalette.current
    val context = LocalContext.current
    val shadow = remember(context) {
        ContextCompat.getDrawable(context, R.drawable.lf_card_shadow)?.mutate()
    }
    val pad = remember(shadow) {
        Rect().also { if (shadow != null) shadow.getPadding(it) }
    }
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .drawBehind {
                shadow?.let { s ->
                    s.setBounds(
                        -pad.left,
                        -pad.top,
                        size.width.toInt() + pad.right,
                        size.height.toInt() + pad.bottom,
                    )
                    drawIntoCanvas { canvas -> s.draw(canvas.nativeCanvas) }
                }
                val radius = 10.dp.toPx()
                drawRoundRect(
                    color = pal.cardSurface,
                    cornerRadius = CornerRadius(radius, radius),
                )
                drawRoundRect(
                    color = pal.cardBorder,
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = 1f),
                )
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        content = content,
    )
}

/** 分组列表的一行卡片（保留给多行拼接场景）：首行圆上角、末行圆下角、中间方角 */
@Composable
fun LfCardRow(
    index: Int,
    count: Int,
    background: Color,
    modifier: Modifier = Modifier,
    pressedBg: Color = LocalLfPalette.current.surfaceSoft,
    hint: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val pal = LocalLfPalette.current
    val shape = when {
        count <= 1 -> RoundedCornerShape(10.dp)
        index == 0 -> RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)
        index == count - 1 -> RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)
        else -> RoundedCornerShape(0.dp)
    }
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(shape)
            .background(background)
            .then(
                if (onClick != null) {
                    Modifier.lfPressable(pressedBg = pressedBg, hint = hint, onClick = onClick)
                } else Modifier
            )
            .border(Dp.Hairline, pal.cardBorder, shape),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

// ============================================================================
// 开关（LfSwitch）：位图、尺寸、拖拽与回落动画逐项取自 SmartisanMusic-Revived
// 的 SmartisanSwitch（SwitchEx：198×144 mask + 286×144 滑块位图，按 /3 dp 渲染），
// 仅去掉多主题色相替换逻辑（LyricForge 单主题，直接用原版位图），不发明样式。
// ============================================================================

/** 开关与其所在设置行共享的状态：一次手势只产生一次回调。 */
@Stable
class LfSwitchState internal constructor(
    checked: Boolean,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val currentChecked: () -> Boolean,
    private val currentEnabled: () -> Boolean,
    private val onCheckedChange: (Boolean) -> Unit,
    private val haptic: () -> Unit,
) {
    var position by mutableFloatStateOf(if (checked) 1f else 0f)
        private set

    var shadowAlpha by mutableFloatStateOf(0f)
        private set

    var pressed by mutableStateOf(false)
        private set

    private var settling = false
    private var disposed = false
    private var pendingTarget: Boolean? = null
    private var generation = 0
    private var animationJob: kotlinx.coroutines.Job? = null
    private var callbackJob: kotlinx.coroutines.Job? = null
    private var shadowJob: kotlinx.coroutines.Job? = null

    fun begin(): Boolean {
        if (disposed || settling || !currentEnabled()) return false
        shadowJob?.cancel()
        shadowAlpha = 1f
        pressed = true
        return true
    }

    fun dragTo(fraction: Float) {
        position = fraction.coerceIn(0f, 1f)
    }

    fun toggle() {
        if (!disposed && currentEnabled()) {
            finish(!(pendingTarget ?: currentChecked()), fadeShadow = false)
        }
    }

    fun finish(target: Boolean, fadeShadow: Boolean = true) {
        pressed = false
        if (disposed || !currentEnabled()) return
        if (fadeShadow) {
            shadowJob?.cancel()
            shadowAlpha = 1f
            shadowJob = scope.launch {
                Animatable(1f).animateTo(0f, tween(200, easing = LfSwitchShadowEasing)) {
                    shadowAlpha = value
                }
            }
        }
        val currentGeneration = ++generation
        pendingTarget = target
        animationJob?.cancel()
        val targetPosition = if (target) 1f else 0f
        val duration = lfSwitchSettleMillis(position, targetPosition)
        settling = true
        animationJob = scope.launch {
            try {
                Animatable(position).animateTo(
                    targetPosition,
                    tween(duration, easing = LinearEasing),
                ) {
                    position = value
                }
            } finally {
                if (generation == currentGeneration) {
                    settling = false
                    if (pendingTarget == null) synchronize(currentChecked())
                }
            }
        }
        callbackJob?.cancel()
        callbackJob = scope.launch {
            try {
                delay(20)
                if (target != currentChecked()) {
                    onCheckedChange(target)
                    haptic()
                }
                // 允许属主先把新值发布出来，再结束临时视觉状态
                withFrameNanos {}
            } finally {
                if (generation == currentGeneration) {
                    pendingTarget = null
                    synchronize(currentChecked())
                }
            }
        }
    }

    fun synchronize(checked: Boolean) {
        if (!pressed && !settling && pendingTarget == null) position = if (checked) 1f else 0f
    }

    fun dispose() {
        generation++
        disposed = true
        animationJob?.cancel()
        callbackJob?.cancel()
        shadowJob?.cancel()
    }
}

@Composable
fun rememberLfSwitchState(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
): LfSwitchState {
    val scope = rememberCoroutineScope()
    val latestChecked = rememberUpdatedState(checked)
    val latestEnabled = rememberUpdatedState(enabled)
    val callback = rememberUpdatedState(onCheckedChange)
    val host = LocalView.current
    val state = remember(scope, host) {
        LfSwitchState(
            checked,
            scope,
            { latestChecked.value },
            { latestEnabled.value },
            { callback.value(it) },
            { host.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) },
        )
    }
    LaunchedEffect(checked) { state.synchronize(checked) }
    DisposableEffect(state) { onDispose { state.dispose() } }
    return state
}

/**
 * 原版 SwitchEx 开关：66×52dp 画布，198×144 mask / 286×144 滑块位图按 /3 渲染；
 * 开启后右侧「蓝色小圆点」画在 switch_ex_bottom 位图里，日/夜由资源限定符切换。
 */
@Composable
fun LfSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    state: LfSwitchState = rememberLfSwitchState(checked, enabled, onCheckedChange),
) {
    val bottom = ImageBitmap.imageResource(R.drawable.switch_ex_bottom)
    val mask = ImageBitmap.imageResource(R.drawable.switch_ex_mask)
    val frame = ImageBitmap.imageResource(R.drawable.switch_ex_frame)
    val framePressed = ImageBitmap.imageResource(R.drawable.switch_ex_frame_pressed)
    val button = ImageBitmap.imageResource(R.drawable.switch_ex_unpressed)
    val buttonPressed = ImageBitmap.imageResource(R.drawable.switch_ex_pressed)
    val currentChecked by rememberUpdatedState(checked)
    Canvas(
        modifier
            .size(66.dp, 52.dp)
            .clipToBounds()
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                if (!enabled) disabled()
                onClick {
                    if (enabled) state.toggle()
                    enabled
                }
            }
            .pointerInput(enabled, state) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    if (!state.begin()) return@awaitEachGesture
                    val initial = if (currentChecked) 1f else 0f
                    var last = down
                    try {
                        do {
                            val event = awaitPointerEvent()
                            last = event.changes.firstOrNull { it.id == down.id } ?: break
                            state.dragTo(
                                initial + (last.position.x - down.position.x) / (88f / 3f).dp.toPx()
                            )
                            last.consume()
                        } while (last.pressed)
                    } finally {
                        // SwitchEx 把 ACTION_CANCEL 视作抬起，包括跨过阈值的情况
                        state.finish(
                            lfSwitchTarget(
                                currentChecked,
                                state.position,
                                last.position - down.position,
                                last.uptimeMillis - down.uptimeMillis,
                                viewConfiguration.touchSlop,
                            )
                        )
                    }
                }
            }
    ) {
        val h = 48.dp.toPx().roundToInt()
        val w = 66.dp.toPx().roundToInt()
        val slideWidth = (286f / 3f).dp.toPx().roundToInt()
        val y = 2.dp.toPx().roundToInt()
        val shift = (-(88f / 3f).dp.toPx() * (1f - state.position)).roundToInt()
        val alpha = if (enabled) 1f else 191f / 255f
        drawIntoCanvas {
            it.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), Paint().apply { this.alpha = alpha })
        }
        drawImage(mask, dstOffset = IntOffset(0, y), dstSize = IntSize(w, h), alpha = alpha)
        drawImage(
            bottom,
            dstOffset = IntOffset(shift, y),
            dstSize = IntSize(slideWidth, h),
            alpha = alpha,
            blendMode = BlendMode.SrcIn,
        )
        drawImage(frame, dstOffset = IntOffset(0, y), dstSize = IntSize(w, h), alpha = alpha)
        if (state.shadowAlpha > 0f)
            drawImage(
                framePressed,
                dstOffset = IntOffset(0, y),
                dstSize = IntSize(w, h),
                alpha = state.shadowAlpha,
            )
        drawImage(
            if (state.shadowAlpha == 1f) buttonPressed else button,
            dstOffset = IntOffset(shift, y),
            dstSize = IntSize(slideWidth, h),
            alpha = alpha,
        )
        drawIntoCanvas { it.restore() }
    }
}

internal fun lfSwitchTarget(
    checked: Boolean,
    position: Float,
    delta: Offset,
    elapsedMillis: Long,
    touchSlop: Float,
): Boolean =
    if (abs(delta.x) >= touchSlop || abs(delta.y) >= touchSlop || elapsedMillis >= 300L)
        position > .5f
    else !checked

internal fun lfSwitchSettleMillis(position: Float, target: Float): Int =
    (abs(target - position) * (88f / 3f) / 350f * 1000f).roundToInt()

private val LfSwitchShadowEasing = Easing { ((cos((it + 1) * PI) / 2.0) + .5).toFloat() }
