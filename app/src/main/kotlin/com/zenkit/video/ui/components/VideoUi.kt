package com.zenkit.video.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.video.domain.VideoFormatter
import com.zenkit.video.ui.theme.LocalVideoPalette
import com.zenkit.video.ui.theme.VideoMotion
import com.zenkit.video.ui.theme.VideoShapes

/** 视频时长角标：黑色半透明胶囊 + m:ss，叠在缩略图右下角。 */
@Composable
fun VideoBadge(durationMs: Long, modifier: Modifier = Modifier) {
    if (durationMs <= 0L) return
    Box(
        modifier = modifier
            .background(Color(0x99000000), VideoShapes.Badge)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = VideoFormatter.formatDuration(durationMs),
            color = Color.White,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** 观看进度细条：轨道半透明，进度用强调色填充（用于缩略图底部或卡片内）。 */
@Composable
fun WatchProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 3.dp,
    trackColor: Color = Color(0x4D000000),
    color: Color? = null,
) {
    val palette = LocalVideoPalette.current
    val safe = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(height)
            .clip(VideoShapes.Pill)
            .background(trackColor),
    ) {
        if (safe > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(safe)
                    .background(color ?: palette.accent),
            )
        }
    }
}

/** 空状态：双层强调底色圆环 + 图标 + 标题 + 说明，出现时轻微弹入。 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVideoPalette.current
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val alpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = VideoMotion.mediumTween(),
        label = "emptyAlpha",
    )
    val scale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.92f,
        animationSpec = VideoMotion.SettleSpring,
        label = "emptyScale",
    )
    Column(
        modifier = modifier
            .padding(horizontal = 40.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(108.dp)
                .background(palette.accentSoft.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .background(palette.accentSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(38.dp),
                    tint = palette.onAccentSoft,
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 280.dp),
        )
    }
}

/** 胶囊筛选按钮：选中态橙色底 + 轻微抬升 + 按压缩放。 */
@Composable
fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val container by animateColorAsState(
        targetValue = if (selected) palette.accent else palette.surface,
        animationSpec = VideoMotion.mediumTween(),
        label = "pillContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) palette.onAccent else palette.text,
        animationSpec = VideoMotion.mediumTween(),
        label = "pillContent",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) Color.Transparent else palette.hairline,
        animationSpec = VideoMotion.mediumTween(),
        label = "pillBorder",
    )
    val elevation by animateDpAsState(
        targetValue = if (selected) 6.dp else 0.dp,
        animationSpec = VideoMotion.mediumTween(),
        label = "pillElevation",
    )
    Box(
        modifier = modifier
            .pressBounce(interactionSource, pressedScale = 0.92f)
            .shadow(
                elevation = elevation,
                shape = VideoShapes.Pill,
                clip = false,
                ambientColor = palette.accent.copy(alpha = 0.45f),
                spotColor = palette.accent.copy(alpha = 0.5f),
            )
            .clip(VideoShapes.Pill)
            .background(container)
            .border(1.dp, borderColor, VideoShapes.Pill)
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(
                    color = if (selected) palette.onAccent.copy(alpha = 0.18f) else palette.accent.copy(alpha = 0.2f),
                ),
                role = Role.Tab,
                onClick = {
                    if (!selected) haptics.tick()
                    onClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = content,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** 顶栏圆形图标按钮：surface 底 + 细描边，带按压回弹与水波纹；spinning 用于刷新图标旋转。 */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    background: Color? = null,
    bordered: Boolean = true,
    spinning: Boolean = false,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val spin = rememberInfiniteTransition(label = "spinning")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing)),
        label = "spinAngle",
    )
    Box(
        modifier = modifier
            .size(42.dp)
            .pressBounce(interactionSource, pressedScale = 0.86f)
            .clip(CircleShape)
            .background(background ?: palette.surface)
            .then(
                if (bordered && background == null) Modifier.border(1.dp, palette.hairline, CircleShape)
                else Modifier,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = (tint ?: palette.text).copy(alpha = 0.16f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer { rotationZ = if (spinning) angle else 0f },
            tint = tint ?: palette.text,
        )
    }
}

/** 居中的加载指示 + 文案。 */
@Composable
fun LoadingBlock(text: String, modifier: Modifier = Modifier) {
    val palette = LocalVideoPalette.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            strokeWidth = 2.5.dp,
            color = palette.accent,
        )
        Spacer(Modifier.height(12.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = palette.muted)
    }
}

/** 日期分组头：日期标题 + 当天项数。 */
@Composable
fun DayHeader(title: String, count: Int = 0, modifier: Modifier = Modifier) {
    val palette = LocalVideoPalette.current
    Row(
        modifier = modifier.padding(top = 14.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, letterSpacing = 0.sp),
            color = palette.text,
        )
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${VideoFormatter.formatCount(count)}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                modifier = Modifier.padding(bottom = 1.dp),
            )
        }
    }
}

/** 缩略图加载中的闪光占位块（斜向高光扫过）。 */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier, shape: Shape = RectangleShape) {
    val palette = LocalVideoPalette.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1300, easing = LinearEasing)),
        label = "shimmerProgress",
    )
    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                drawRect(color = palette.thumbPlaceholder)
                val span = maxOf(size.width, size.height).coerceAtLeast(1f) * 1.25f
                val startX = -span + progress * (size.width + span)
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            palette.thumbPlaceholder,
                            palette.thumbHighlight,
                            palette.thumbPlaceholder,
                        ),
                        start = Offset(startX, 0f),
                        end = Offset(startX + span, span * 0.6f),
                    ),
                )
            },
    )
}

/** 内容区底部留白（避免被导航栏或悬浮条遮挡）。 */
@Composable
fun BottomSpacer(modifier: Modifier = Modifier) {
    Spacer(modifier.height(16.dp))
}
