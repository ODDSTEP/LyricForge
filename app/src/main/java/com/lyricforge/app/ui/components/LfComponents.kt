package com.lyricforge.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyricforge.app.ui.theme.LocalLfPalette

/** 0.67dp 细分隔线（锤子风格 hairline），可指定左侧缩进 */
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

/** 按压缩放 + 按压底色反馈，替代 Material 水波纹，更接近锤子原生手感 */
@Composable
fun Modifier.lfPressable(
    enabled: Boolean = true,
    pressedBg: Color = LocalLfPalette.current.surfaceSoft,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    return this
        .background(if (pressed && enabled) pressedBg else Color.Transparent)
        .then(
            if (enabled) {
                Modifier.clickable(
                    interactionSource = source,
                    indication = null,
                    onClick = onClick,
                )
            } else Modifier
        )
}

/** 顶栏：50dp 高、居中标题、左侧返回箭头、右侧文字操作 */
@Composable
fun LfTitleBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: List<Pair<String, () -> Unit>> = emptyList(),
    actionColor: Color = LocalLfPalette.current.actionBlue,
) {
    val pal = LocalLfPalette.current
    Box(
        Modifier
            .fillMaxWidth()
            .background(pal.barBackground)
            .height(50.dp)
    ) {
        if (onBack != null) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .size(44.dp)
                    .lfPressable(pressedBg = pal.surfaceSoft, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                BackChevron(color = pal.textPrimary)
            }
        }
        Text(
            title,
            color = pal.textPrimary,
            fontSize = 17.sp,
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
                LfTextAction(label = label, onClick = onClick, color = actionColor)
            }
        }
    }
    LfDivider()
}

@Composable
private fun BackChevron(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val stroke = 2.dp.toPx()
        val path = Path().apply {
            moveTo(size.width * 0.64f, size.height * 0.20f)
            lineTo(size.width * 0.34f, size.height * 0.50f)
            lineTo(size.width * 0.64f, size.height * 0.80f)
        }
        drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** 纯文字操作按钮（锤子确认键风格：无底、按压变浅） */
@Composable
fun LfTextAction(
    label: String,
    onClick: () -> Unit,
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
            .lfPressable(enabled = enabled, pressedBg = Color.Transparent, onClick = onClick)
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

/** 轻量文本芯片（±时间步进按钮）：浅灰底、小圆角、按压加深 */
@Composable
fun LfChip(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val pal = LocalLfPalette.current
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .lfPressable(enabled = enabled, pressedBg = Color.Transparent, onClick = onClick)
            .background(pal.surfaceSoft, RoundedCornerShape(4.dp))
            .padding(horizontal = 7.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = pal.textPrimary, fontSize = 12.sp)
    }
}

/** 圆形播放/暂停按钮：品牌红底白图形 */
@Composable
fun LfPlayButton(
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    val pal = LocalLfPalette.current
    Box(
        modifier
            .size(size)
            .lfPressable(pressedBg = Color.Transparent, onClick = onClick)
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
                // 三角形略微右移，视觉重心居中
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

/** 占位：保持 Row 内间距一致 */
@Composable
fun LfGap(width: Dp) = Spacer(Modifier.width(width))
