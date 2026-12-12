package com.android.purebilibili.core.ui

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalNavigationBackHandlerStructureTest {

    @Test
    fun fullscreenPlayersUseNavigationEventBackHandling() {
        val paths = listOf(
            "app/src/main/java/com/android/purebilibili/feature/bangumi/BangumiPlayerScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/live/LivePlayerScreen.kt",
            "app/src/main/java/com/android/purebilibili/feature/download/OfflineVideoPlayerScreen.kt",
        )

        paths.forEach { path ->
            val source = SourceTextAssertions.read(path)
            assertTrue(source.contains("LocalNavigationBackHandler("), path)
            assertFalse(source.contains("import androidx.activity.compose.BackHandler"), path)
        }
    }

    @Test
    fun localNavigationBackHandlerDelegatesToNavigationEventBackHandler() {
        // 已从手写 BackHandler + 预测返回进度迁移到 androidx.navigationevent：
        // 本包装只负责把 enabled/onBackCompleted 转给 NavigationBackHandler，
        // 预测返回偏好由 Theme.kt 提供的 CompositionLocal 供库内部消费。
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/core/ui/LocalNavigationBackHandler.kt"
        )

        assertTrue(source.contains("fun LocalNavigationBackHandler("))
        assertTrue(source.contains("rememberNavigationEventState("))
        assertTrue(source.contains("NavigationBackHandler("))
        assertTrue(source.contains("isBackEnabled = enabled"))
        assertTrue(source.contains("onBackCompleted = onBackCompleted"))
        assertFalse(source.contains("reportPredictiveProgress"))
        assertFalse(source.contains("LocalPredictiveBackGestureEnabled.current"))
        // 不能再退回到手写平台 BackHandler。
        assertFalse(source.contains("androidx.activity.compose.BackHandler("))
    }

    @Test
    fun predictiveBackPreferenceIsProvidedFromTheme() {
        val theme = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/core/theme/Theme.kt"
        )

        assertTrue(
            theme.contains("LocalPredictiveBackGestureEnabled provides predictiveBackEnabled"),
            "预测返回偏好必须由 Theme 统一发布，供导航库与弹层共同消费",
        )
    }
}
