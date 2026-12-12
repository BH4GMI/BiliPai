package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertTrue

class VideoDetailSkeletonStructureTest {

    @Test
    fun detailSkeletonMatchesCurrentDetailAndRelatedItemGeometry() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/ui/components/SkeletonComponents.kt"
        )

        assertTrue(source.contains("VideoDetailTabBarSkeleton()"))
        assertTrue(source.contains("VideoDetailUpInfoSkeleton()"))
        assertTrue(source.contains("VideoDetailActionButtonsSkeleton()"))
        assertTrue(source.contains("HorizontalVideoCardFrame("))
        // 圆角由参数化骨架方块承载（cornerRadius），不再写死 12dp。
        assertTrue(source.contains("fun SkeletonBox("))
        assertTrue(source.contains("shape = RoundedCornerShape(cornerRadius)"))
        assertTrue(source.contains("cornerRadius: Dp = 8.dp"))
        assertTrue(source.contains("coverAspectRatio = cardLayout.coverAspectRatio"))
        assertTrue(source.contains("cardLayout.outerPaddingDp.dp"))
    }

    @Test
    fun foldableAndLargeScreenPanesRenderLoadingBeforeSuccess() {
        val tablet = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/screen/TabletVideoLayout.kt"
        )
        val large = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/screen/LargeScreenVideoLayout.kt"
        )

        // 大屏/折叠两个布局都通过统一的交接组件在首帧画出占位，而不是各自写 if 分支。
        listOf(tablet to "TabletVideoLayout.kt", large to "LargeScreenVideoLayout.kt").forEach { (source, name) ->
            assertTrue(
                source.contains("VideoDetailSkeletonHandoff("),
                "$name 必须经 VideoDetailSkeletonHandoff 交接骨架",
            )
            assertTrue(source.contains("identity = bvid"), "$name 的骨架交接必须以 bvid 为身份")
            assertTrue(
                source.contains("ready = contentState != null") || source.contains("ready = success != null"),
                "$name 的骨架必须在内容就绪后结束",
            )
            // 失败/空内容时不得永久停留在骨架：loading 只在"还没有内容且正在加载"时成立。
            assertTrue(
                source.contains("loading = contentState == null && uiState is VideoPlaybackUiState.Loading") ||
                    source.contains("loading = success == null && uiState is VideoPlaybackUiState.Loading"),
                "$name 的骨架加载态必须绑定到首个内容帧",
            )
            assertTrue(source.contains("VideoDetailInfoPaneSkeleton("), "$name 缺少信息区骨架插槽")
        }
        assertTrue(tablet.split("VideoDetailSecondaryPaneSkeleton(").size >= 3)
        assertTrue(large.contains("VideoDetailSecondaryPaneSkeleton("))
        assertTrue(tablet.contains("relatedLoadState = success.relatedLoadState"))
        assertTrue(tablet.contains("tablet_intro_related_loading"))
    }
}
