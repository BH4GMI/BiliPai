package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.RelatedVideo
import kotlin.math.ceil
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

internal const val END_SCREEN_COUNTDOWN_WINDOW_MS = 8_000L
internal const val END_SCREEN_MIN_VIDEO_DURATION_MS = 30_000L

internal fun resolveEndScreenNextVideo(
    currentBvid: String,
    relatedVideos: List<RelatedVideo>,
    queuedNext: com.android.purebilibili.feature.video.player.PlaylistItem? = null,
): RelatedVideo? {
    if (queuedNext != null && queuedNext.bvid.isNotBlank() && queuedNext.bvid != currentBvid) {
        return RelatedVideo(
            bvid = queuedNext.bvid,
            cid = queuedNext.cid,
            title = queuedNext.title,
            pic = queuedNext.cover,
            duration = queuedNext.duration.toInt(),
        )
    }
    return relatedVideos.firstOrNull { it.bvid.isNotBlank() && it.bvid != currentBvid }
}

internal fun resolveEndScreenCountdownSeconds(
    positionMs: Long,
    durationMs: Long,
    windowMs: Long = END_SCREEN_COUNTDOWN_WINDOW_MS,
): Int? {
    if (durationMs < END_SCREEN_MIN_VIDEO_DURATION_MS) return null
    val remainingMs = durationMs - positionMs
    if (remainingMs <= 0L || remainingMs > windowMs) return null
    return ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)
}

internal fun shouldShowEndScreenNextCard(
    enabled: Boolean,
    isInPipMode: Boolean,
    isScreenLocked: Boolean,
    dismissed: Boolean,
    nextVideo: RelatedVideo?,
    countdownSeconds: Int?,
    allowAutoNext: Boolean = true,
    hasNextPage: Boolean = false,
): Boolean {
    return enabled &&
        allowAutoNext &&
        !hasNextPage &&
        !isInPipMode &&
        !isScreenLocked &&
        !dismissed &&
        nextVideo != null &&
        countdownSeconds != null
}

@Composable
internal fun EndScreenUpNextCountdownCard(
    visible: Boolean,
    nextVideo: RelatedVideo?,
    countdownSeconds: Int?,
    fromQueue: Boolean = false,
    compact: Boolean = false,
    onPlayNow: (RelatedVideo) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val liquidGlassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
    AnimatedVisibility(
        visible = visible && nextVideo != null && countdownSeconds != null,
        enter = fadeIn(animationSpec = tween(180)) + slideInVertically(initialOffsetY = { it / 3 }),
        exit = fadeOut(animationSpec = tween(160)) + slideOutVertically(targetOffsetY = { it / 3 }),
        modifier = modifier,
    ) {
        if (nextVideo != null && countdownSeconds != null) {
            val surfaceColor = if (liquidGlassEnabled) {
                Color(0xFF151A24).copy(alpha = 0.78f)
            } else {
                Color(0xFF141416).copy(alpha = 0.92f)
            }
            val borderColor = if (liquidGlassEnabled) {
                Color.White.copy(alpha = 0.24f)
            } else {
                Color.White.copy(alpha = 0.12f)
            }
            val accentColor = AppContentColors.selectionAccent(liquidGlassEnabled)
            val cardWidth = if (compact) 212.dp else 276.dp
            val cardShape = RoundedCornerShape(if (compact) 10.dp else 14.dp)
            val cardPadding = if (compact) 7.dp else 10.dp
            val thumbWidth = if (compact) 60.dp else 88.dp
            val thumbShape = RoundedCornerShape(if (compact) 6.dp else 8.dp)
            val rowSpacing = if (compact) 7.dp else 10.dp
            val headerFontSize = if (compact) 10.sp else 11.sp
            val titleFontSize = if (compact) 11.sp else 12.sp
            val titleLineHeight = if (compact) 13.sp else 15.sp
            val titleMaxLines = if (compact) 1 else 2
            val buttonSpacer = if (compact) 6.dp else 8.dp
            val buttonShape = RoundedCornerShape(if (compact) 6.dp else 8.dp)
            val buttonVerticalPadding = if (compact) 4.dp else 6.dp
            val buttonFontSize = if (compact) 11.sp else 12.sp

            AppSurface(
                color = surfaceColor,
                shape = cardShape,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .width(cardWidth)
                    .border(1.dp, borderColor, cardShape)
            ) {
                Column(modifier = Modifier.padding(cardPadding)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(rowSpacing),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(thumbWidth)
                                .aspectRatio(16f / 9f)
                                .clip(thumbShape)
                                .background(Color.White.copy(alpha = 0.08f))
                        ) {
                            PageAwareAsyncImage(
                                model = FormatUtils.fixImageUrl(nextVideo.pic),
                                contentDescription = nextVideo.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (!compact) {
                                com.android.purebilibili.core.ui.components.VideoStatusBadges(
                                    labels = nextVideo.statusLabels,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = "${if (fromQueue) "队列下一集" else "即将播放"} · ${countdownSeconds}s",
                                color = accentColor,
                                fontSize = headerFontSize,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            AppText(
                                text = nextVideo.title,
                                color = Color.White,
                                fontSize = titleFontSize,
                                lineHeight = titleLineHeight,
                                fontWeight = FontWeight.Medium,
                                maxLines = titleMaxLines,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(buttonSpacer))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(buttonSpacer),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(buttonShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(onClick = onDismiss)
                                .padding(vertical = buttonVerticalPadding),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppText(
                                text = stringResource(R.string.w10v_cancel),
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = buttonFontSize,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.3f)
                                .clip(buttonShape)
                                .background(accentColor)
                                .clickable { onPlayNow(nextVideo) }
                                .padding(vertical = buttonVerticalPadding),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppText(
                                text = stringResource(R.string.w10v_play_now),
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontSize = buttonFontSize,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}
