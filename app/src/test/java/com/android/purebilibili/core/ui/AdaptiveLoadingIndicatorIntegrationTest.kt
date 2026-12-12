package com.android.purebilibili.core.ui

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdaptiveLoadingIndicatorIntegrationTest {

    @Test
    fun sharedEntryPointsRouteThroughAdaptiveLoading() {
        val adaptive = SourceTextAssertions.read(
            "design-system/src/main/java/com/android/purebilibili/core/ui/AdaptiveLoadingIndicator.kt"
        )
        val lottie = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/core/ui/LottieComponents.kt"
        )

        assertTrue(adaptive.contains("CircularProgressIndicator("))
        assertFalse(adaptive.contains("import androidx.compose.material3.LoadingIndicator"))
        assertTrue(adaptive.contains("MiuixInfiniteProgressIndicator("))
        assertTrue(adaptive.contains("MiuixCircularProgressIndicator("))
        assertTrue(lottie.contains("AdaptiveLoadingIndicator("))
    }

    @Test
    fun iosRendererShell_isRemovedAfterMigration() {
        val adaptive = SourceTextAssertions.read(
            "design-system/src/main/java/com/android/purebilibili/core/ui/AdaptiveLoadingIndicator.kt"
        )

        // 6A 迁移：iOS 渲染器壳已删除，adaptive 通道只保留双值视觉。
        assertFalse(
            SourceTextAssertions.exists(
                "design-system/src/main/java/com/android/purebilibili/core/ui/IosLoadingIndicator.kt"
            )
        )
        assertFalse(adaptive.contains("IosCutePersonLoadingIndicator"))
        assertFalse(adaptive.contains("IOS_CUTE_PERSON"))
    }

    @Test
    fun cutePersonEntryPointDispatchesThroughAdaptiveLoading() {
        val lottie = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/core/ui/LottieComponents.kt"
        )

        assertTrue(lottie.contains("AdaptiveLoadingIndicator("))
        assertTrue(lottie.contains("fun CutePersonLoadingIndicator("))
        assertFalse(lottie.contains("internal fun IosCutePersonLoadingIndicator("))
    }

    @Test
    fun emptyStateUsesTextOnlyContentStateViewport() {
        // 空态已不再复用 Telegram 远程 Lottie 原始动画（LottieUrls.EMPTY 常量已删除），
        // 改为文本 + 可选操作按钮的 ContentStateViewport 组合。
        val lottie = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/core/ui/LottieComponents.kt"
        )
        val emptyState = SourceTextAssertions.slice(
            source = lottie,
            startMarker = "fun EmptyState(",
            endMarker = "fun ErrorState(",
        )

        assertTrue(emptyState.contains("ContentStateViewport("))
        assertTrue(emptyState.contains("AppText("))
        assertFalse(emptyState.contains("LottieCompositionSpec.Url("), "空态不应再下载远程动画")
        assertFalse(lottie.contains("utyan_empty2.json"), "Telegram 空态动画常量应已删除")
        assertFalse(lottie.contains("lf20_wnqlfojb.json"))
    }
}
