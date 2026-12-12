package com.android.purebilibili.feature.video.share

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertTrue

class VideoShareSheetStructureTest {

    private val source: String by lazy {
        SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/share/VideoShareSheet.kt"
        )
    }

    @Test
    fun shareSheet_exposesLinkAndCardStylePicker() {
        assertTrue(source.contains("VideoShareStyle.LINK"), "Share sheet should offer the legacy link style")
        assertTrue(source.contains("VideoShareStyle.CARD"), "Share sheet should offer the card style")
        assertTrue(
            source.contains("AppNativeSegmentedControl"),
            "Share style should be selectable before choosing a target"
        )
        assertTrue(source.contains("prepareVideoShareCardFile"), "Card style should synthesize a share card image")
        assertTrue(source.contains("prepareVideoShareMedia"), "Share sheet should resolve media by the selected style")
    }

    @Test
    fun moreSharePath_preparesMediaBeforeOpeningSystemChooser() {
        val moreBranch = SourceTextAssertions.slice(
            source,
            "VideoShareTarget.MORE -> {",
            "VideoShareSheetItemView",
        )
        val startMoreFunction = SourceTextAssertions.slice(
            source,
            "private fun Context.startMoreVideoShare",
            "private fun Context.startActivityWithTaskFlag",
        )

        // MORE 与其它分享目标共用 resolveShareMediaForAction()，样式感知由该入口统一解析。
        assertTrue(
            moreBranch.contains("resolveShareMediaForAction()"),
            "More share should prepare style-aware media before opening the system sharesheet"
        )
        assertTrue(
            moreBranch.contains("hideSharePanel()"),
            "Share sheet must hide before programmatic dismiss so it can reopen later"
        )
        assertTrue(
            startMoreFunction.contains("shareMedia: VideoShareCoverFile?"),
            "More share should receive prepared share media"
        )
        assertTrue(
            startMoreFunction.contains("buildVideoCoverShareIntent"),
            "More share should use image intent when card media is available"
        )
        assertTrue(
            startMoreFunction.contains("buildVideoShareIntent(payload)"),
            "More share should fall back to link text intent"
        )
    }

    @Test
    fun targetedShare_resolvesFriendComponentWithoutMiniWindowLaunch() {
        val startTargetedFunction = SourceTextAssertions.slice(
            source,
            "private fun Context.startTargetedVideoShare",
            "private fun Context.startMoreVideoShare",
        )

        assertTrue(source.contains("resolveShareActivityClassName"))
        assertTrue(source.contains("resolvePreferredShareActivity"))
        assertTrue(startTargetedFunction.contains("activityClassName = activityClassName"))
        assertTrue(startTargetedFunction.contains("startActivityWithTaskFlag(intent)"))
        assertTrue(!source.contains("startActivityAsShareMiniWindow"))
        assertTrue(!source.contains("createShareMiniWindowOptions"))
        assertTrue(!source.contains("SHARE_LAUNCH_WINDOWING_MODE_FREEFORM"))
    }
}
