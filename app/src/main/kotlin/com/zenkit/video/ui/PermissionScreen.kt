package com.zenkit.video.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.video.ui.components.VideoIcons
import com.zenkit.video.ui.components.pressBounce
import com.zenkit.video.ui.components.rememberHaptics
import com.zenkit.video.ui.theme.LocalVideoPalette
import com.zenkit.video.ui.theme.VideoMotion
import com.zenkit.video.ui.theme.VideoShapes

/** 无权限时的引导页：顶部暖色光晕 + 大图标 + 说明 + 主按钮 + 被拒后引导去系统设置。 */
@Composable
fun PermissionScreen(
    denied: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    val requestInteraction = remember { MutableInteractionSource() }
    val settingsInteraction = remember { MutableInteractionSource() }

    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enter.animateTo(1f, VideoMotion.enterTween())
    }

    Box(modifier = modifier.fillMaxSize().background(palette.background)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(460.dp)
                .align(Alignment.TopCenter)
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.accentSoft.copy(alpha = 0.95f),
                                palette.accentSoft.copy(alpha = 0f),
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.26f),
                            radius = size.width * 0.85f,
                        ),
                    )
                },
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp)
                .graphicsLayer {
                    alpha = enter.value
                    translationY = (1f - enter.value) * 24.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(118.dp)
                    .background(palette.accentSoft.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .shadow(
                            elevation = 18.dp,
                            shape = CircleShape,
                            clip = false,
                            ambientColor = palette.accent.copy(alpha = 0.5f),
                            spotColor = palette.accent.copy(alpha = 0.55f),
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(palette.accent, palette.accent.copy(alpha = 0.84f)),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = VideoIcons.Film,
                        contentDescription = null,
                        modifier = Modifier.size(42.dp),
                        tint = palette.onAccent,
                    )
                }
            }
            Spacer(Modifier.height(26.dp))
            Text(
                text = "需要视频权限",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 25.sp,
                    lineHeight = 32.sp,
                    letterSpacing = (-0.3).sp,
                ),
                color = palette.text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "「视频」需要读取本机视频，才能展示列表并播放。所有内容只在本机读取，不会上传，也不会联网。",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.muted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(30.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(52.dp)
                    .pressBounce(requestInteraction, pressedScale = 0.95f)
                    .shadow(
                        elevation = 12.dp,
                        shape = VideoShapes.Pill,
                        clip = false,
                        ambientColor = palette.accent.copy(alpha = 0.45f),
                        spotColor = palette.accent.copy(alpha = 0.5f),
                    )
                    .clip(VideoShapes.Pill)
                    .background(palette.accent)
                    .clickable(
                        interactionSource = requestInteraction,
                        indication = ripple(color = palette.onAccent.copy(alpha = 0.2f)),
                        role = Role.Button,
                        onClick = {
                            haptics.tick()
                            onRequest()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (denied) "重新授权" else "允许访问视频",
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onAccent,
                )
            }
            AnimatedVisibility(
                visible = denied,
                enter = fadeIn(VideoMotion.mediumTween()) + expandVertically(VideoMotion.mediumTween()),
                exit = fadeOut(VideoMotion.fastTween()) + shrinkVertically(VideoMotion.fastTween()),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .height(46.dp)
                            .pressBounce(settingsInteraction, pressedScale = 0.95f)
                            .clip(VideoShapes.Pill)
                            .background(palette.surface)
                            .border(1.dp, palette.hairline, VideoShapes.Pill)
                            .clickable(
                                interactionSource = settingsInteraction,
                                indication = ripple(color = palette.accent.copy(alpha = 0.2f)),
                                role = Role.Button,
                                onClick = {
                                    haptics.tick()
                                    onOpenSettings()
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "前往系统设置开启权限",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onAccentSoft,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "如果系统不再弹出授权窗口，请到系统设置 → 应用 → 视频 → 权限中开启。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(26.dp))
            Row(
                modifier = Modifier
                    .clip(VideoShapes.Pill)
                    .background(palette.surface.copy(alpha = 0.82f))
                    .border(1.dp, palette.hairline, VideoShapes.Pill)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(palette.accent, CircleShape),
                )
                Spacer(Modifier.size(7.dp))
                Text(
                    text = "无网络权限 · 无账号 · 不收集任何数据",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
