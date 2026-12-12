package com.android.purebilibili.feature.settings

import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsIconGlyphs
import com.android.purebilibili.core.ui.AppIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame

class SettingsSearchUiPolicyTest {
    @Test
    fun telegramSearchResult_reusesSettingsSectionIconResource() {
        assertEquals(R.drawable.ic_telegram_mono, resolveSettingsEntryVisual(SettingsSearchTarget.TELEGRAM).iconResId)
    }

    @Test
    fun twitterSearchResult_usesTwitterIcon() {
        assertSame(AppIcons.Twitter, resolveSettingsEntryVisual(SettingsSearchTarget.TWITTER).icon)
    }

    @Test
    fun materialSearchResults_useSharedSettingsVectors() {
        // 播放入口按语义角色解析（默认字形），不写死 drawable id。
        assertEquals(
            resolveSettingsIconResource(SettingsIconRole.PLAYBACK, SettingsIconGlyphs.ORIGINAL),
            resolveSettingsEntryVisual(SettingsSearchTarget.PLAYBACK).iconResId,
        )
        // 默认字形是 ORIGINAL，WEBDAV 入口必须解析到原始云上传矢量；换成非原始字形才切到 phosphor。
        val webdavRole = resolveSettingsSearchTargetIconRole(SettingsSearchTarget.WEBDAV_BACKUP)
        assertEquals(
            resolveSettingsIconResource(webdavRole, SettingsIconGlyphs.ORIGINAL),
            resolveSettingsEntryVisual(SettingsSearchTarget.WEBDAV_BACKUP).iconResId,
        )
        assertEquals(
            R.drawable.ms_cloud_upload_24,
            resolveSettingsEntryVisual(SettingsSearchTarget.WEBDAV_BACKUP).iconResId,
        )
        assertNotEquals(
            resolveSettingsIconResource(webdavRole, SettingsIconGlyphs.ORIGINAL),
            resolveSettingsIconResource(webdavRole, SettingsIconGlyphs.PHOSPHOR),
        )
        val homeRole = resolveSettingsSearchTargetIconRole(SettingsSearchTarget.HOME_FEED)
        assertEquals(
            resolveSettingsIconResource(homeRole, SettingsIconGlyphs.ORIGINAL),
            resolveSettingsEntryVisual(SettingsSearchTarget.HOME_FEED).iconResId,
        )
        assertNotEquals(
            resolveSettingsIconResource(homeRole, SettingsIconGlyphs.ORIGINAL),
            resolveSettingsIconResource(homeRole, SettingsIconGlyphs.PHOSPHOR),
        )
    }

    @Test
    fun longSearchResultValuesMoveIntoSubtitleToAvoidCrushingTitle() {
        val longLayout = resolveSettingsSearchResultTextLayout(
            path = "设置 / 播放设置 / 全屏与手势",
            summarySnippet = "横屏与竖屏全屏播放时显示主题色数量",
            currentValue = "点赞数、投币数、收藏数、分享数、评论数",
        )
        assertEquals(null, longLayout.trailingValue)
        assertEquals(
            "设置 / 播放设置 / 全屏与手势\n横屏与竖屏全屏播放时显示主题色数量\n当前：点赞数、投币数、收藏数、分享数、评论数",
            longLayout.subtitle,
        )

        val shortLayout = resolveSettingsSearchResultTextLayout(
            path = "设置 / 播放设置 / 全屏与手势",
            summarySnippet = "竖屏全屏键可进入刷视频",
            currentValue = "开启",
        )
        assertEquals("开启", shortLayout.trailingValue)
        assertEquals(
            "设置 / 播放设置 / 全屏与手势\n竖屏全屏键可进入刷视频",
            shortLayout.subtitle,
        )
    }
}
