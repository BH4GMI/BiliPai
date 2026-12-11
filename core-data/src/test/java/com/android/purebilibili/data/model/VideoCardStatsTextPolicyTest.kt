package com.android.purebilibili.data.model

import com.android.purebilibili.data.model.response.FavoriteData
import com.android.purebilibili.data.model.response.Stat
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.model.response.WatchLaterItem
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class VideoCardStatsTextPolicyTest {
    @Test
    fun `favorite keeps zero danmaku and omits missing play count`() {
        val item = Json.decodeFromString<FavoriteData>(
            """{"cnt_info":{"danmaku":0}}""",
        ).toVideoItem()

        val texts = resolveVideoCardStatsTexts(item)
        assertEquals("", texts.primaryStatText)
        assertEquals("0", texts.secondaryStatText)
        assertEquals(VideoCardSecondaryStatKind.DANMAKU, texts.secondaryStatKind)
    }

    @Test
    fun `watch later keeps zero plays and prefers reply count for the secondary stat`() {
        val item = Json.decodeFromString<WatchLaterItem>(
            """{"stat":{"view":0,"reply":5}}""",
        ).toVideoItem()

        val texts = resolveVideoCardStatsTexts(item)
        assertEquals("0", texts.primaryStatText)
        assertEquals("5", texts.secondaryStatText)
        assertEquals(VideoCardSecondaryStatKind.COMMENT, texts.secondaryStatKind)
    }

    @Test
    fun `missing statistics omit both counts and legacy positive values stay readable`() {
        val missing = resolveVideoCardStatsTexts(WatchLaterItem().toVideoItem())
        assertEquals("", missing.primaryStatText)
        assertNull(missing.secondaryStatText)
        assertNull(missing.secondaryStatKind)

        val legacy = VideoItem(stat = Stat(view = 30, danmaku = 2))
        assertEquals("30", resolveVideoCardStatsTexts(legacy).primaryStatText)
        assertEquals("2", resolveVideoCardStatsTexts(legacy).secondaryStatText)
        assertEquals(VideoCardSecondaryStatKind.DANMAKU, resolveVideoCardStatsTexts(legacy).secondaryStatKind)
    }

    @Test
    fun `reply count takes precedence over danmaku and falls back when absent`() {
        val item = VideoItem(stat = Stat(view = 125, danmaku = 14, reply = 25))
        assertEquals("25", resolveVideoCardStatsTexts(item).secondaryStatText)
        assertEquals(VideoCardSecondaryStatKind.COMMENT, resolveVideoCardStatsTexts(item).secondaryStatKind)

        val danmakuOnly = item.copy(stat = item.stat.copy(reply = 0))
        assertEquals("14", resolveVideoCardStatsTexts(danmakuOnly).secondaryStatText)

        val noReplyNoDanmaku = item.copy(stat = item.stat.copy(reply = 0, danmaku = 0))
        assertNull(resolveVideoCardStatsTexts(noReplyNoDanmaku).secondaryStatText)
    }
}
