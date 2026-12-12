package com.android.purebilibili.core.util

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeCoverReturnPrefetchStructureTest {

    @Test
    fun appNavigationTriggersPrefetchOnCommit() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt"
        )

        // 手势中途进度回调（onNativeVideoBackProgress）已移除：返回预热改由共享元素
        // 提交回调兜底触发，普通返回（顶部按钮）同样覆盖。
        assertTrue(source.contains("maybePrefetchHomeCoversForVideoReturn()"))
        assertTrue(source.contains("onPrepareVideoCardSharedReturn = {"))
        assertFalse(source.contains("onNativeVideoBackProgress"))
        assertFalse(source.contains("shouldUseClassicBackForVideoSharedElementReturn("))
    }
}
