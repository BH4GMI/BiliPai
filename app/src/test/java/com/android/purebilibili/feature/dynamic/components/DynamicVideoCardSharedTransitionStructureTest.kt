package com.android.purebilibili.feature.dynamic.components

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DynamicVideoCardSharedTransitionStructureTest {



    @Test
    fun dynamicVideoCard_recordsCoverBoundsForReturnTarget() {
        val source = File("src/main/java/com/android/purebilibili/feature/dynamic/components/VideoCards.kt")
            .readText()

        assertTrue(source.contains("val coverBoundsRef = remember"))
        assertTrue(source.contains("val sourceCoverBounds = coverBoundsRef.value"))
        assertTrue(source.contains(".onGloballyPositioned { coordinates ->"))
    }

    @Test
    fun dynamicVideoCard_durationUsesCoverOverlayShadowNotCapsule() {
        val source = File("src/main/java/com/android/purebilibili/feature/dynamic/components/VideoCards.kt")
            .readText()

        assertTrue(source.contains("resolveVideoCardCoverOverlayTextShadow()"))
        assertTrue(source.contains("feedContentTypography().coverBadge"))
        assertFalse(source.contains("MediaContrastPalette.Scrim.copy(alpha = 0.45f)"))
        // 覆盖层播放角标改用品牌视频图标 + 主题强调色，不再是 TV 图标。
        assertTrue(source.contains("painterResource(R.drawable.ic_pili_tv_play)"))
        assertTrue(source.contains("tint = AppContentColors.accent()"))
        assertFalse(source.contains("rememberAppPlayIcon()"))
        assertFalse(source.contains("CircleShape"))
    }

    @Test
    fun dynamicVideoCard_obeysGlobalSharedTransitionSwitch() {
        val source = File("src/main/java/com/android/purebilibili/feature/dynamic/components/VideoCards.kt")
            .readText()

        assertTrue(source.contains("val sharedTransitionEnabled = LocalSharedTransitionEnabled.current"))
        assertTrue(source.contains("val sharedElementReady = sharedTransitionEnabled &&"))
        assertTrue(source.contains("transitionEnabled = sharedTransitionEnabled"))
    }

    @Test
    fun dynamicVideoCard_freezesCoverChromeForReturn() {
        val source = File("src/main/java/com/android/purebilibili/feature/dynamic/components/VideoCards.kt")
            .readText()

        assertTrue(source.contains("showGradientMask = true"))
        assertTrue(source.contains("showStatsOnCover = true"))
        assertTrue(source.contains("showSecondaryStatOnCover = true"))
        assertTrue(source.contains("showDurationOnCover = true"))
        assertTrue(source.contains("showStatsInInfo = false"))
    }
}
