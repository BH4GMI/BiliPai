package com.android.purebilibili.data.model

import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.VideoItem

/** 次统计实际表示的口径，供卡片选择对应图标。 */
enum class VideoCardSecondaryStatKind {
    COMMENT,
    DANMAKU,
}

/**
 * 视频卡片信息区统计文案（时长 / 主统计 / 次统计）。
 *
 * 组合规则唯一维护于此：手机首页等卡片（feature/home VideoCard）与 TV 卡片
 * （app-tv TvVideoCard）消费同一实现，禁止端侧另写一份组合逻辑。
 */
data class VideoCardStatsTexts(
    val durationText: String,
    val primaryStatText: String,
    val secondaryStatText: String?,
    val secondaryStatKind: VideoCardSecondaryStatKind? = null,
)

fun resolveVideoCardStatsTexts(video: VideoItem): VideoCardStatsTexts {
    val durationText = FormatUtils.formatDuration(video.duration)
    // 看过的视频主统计让位给观看进度，与移动端卡片行为一致。
    val primaryStatText = if (video.stat.view > 0) {
        FormatUtils.formatStat(video.stat.view.toLong())
    } else {
        FormatUtils.formatProgress(video.progress, video.duration)
    }
    // 次统计优先评论数，其次弹幕数；两者皆无时省略该条目。
    // 口径同时回传，卡片据此选择图标，避免评论数配弹幕图标。
    val secondaryStatKind = when {
        video.stat.reply > 0 -> VideoCardSecondaryStatKind.COMMENT
        video.stat.danmaku > 0 -> VideoCardSecondaryStatKind.DANMAKU
        else -> null
    }
    val secondaryStatText = when (secondaryStatKind) {
        VideoCardSecondaryStatKind.COMMENT -> FormatUtils.formatStat(video.stat.reply.toLong())
        VideoCardSecondaryStatKind.DANMAKU -> FormatUtils.formatStat(video.stat.danmaku.toLong())
        null -> null
    }
    return VideoCardStatsTexts(
        durationText = durationText,
        primaryStatText = primaryStatText,
        secondaryStatText = secondaryStatText,
        secondaryStatKind = secondaryStatKind,
    )
}
