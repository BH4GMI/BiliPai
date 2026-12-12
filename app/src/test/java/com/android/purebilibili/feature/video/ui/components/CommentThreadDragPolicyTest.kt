package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CommentThreadDragPolicyTest {
    @Test
    fun `list bottom overscroll does not drag the comment thread`() {
        assertFalse(shouldStartCommentThreadDragFromList(-40f))
        assertFalse(shouldStartCommentThreadDragFromList(0f))
        assertTrue(shouldStartCommentThreadDragFromList(40f))
    }

    @Test
    fun `up and down require the same dismissal distance`() {
        assertFalse(shouldDismissCommentThreadByDrag(100f, 1000f))
        assertFalse(shouldDismissCommentThreadByDrag(-100f, 1000f))
        assertTrue(shouldDismissCommentThreadByDrag(230f, 1000f))
        assertTrue(shouldDismissCommentThreadByDrag(-230f, 1000f))
        assertFalse(shouldDismissCommentThreadByDrag(230f, 0f))
    }

    @Test
    fun `reversing a drag stops at rest and gives remaining scroll back to list`() {
        assertEquals(-20f, consumeCommentThreadReverseDrag(50f, -20f))
        assertEquals(-50f, consumeCommentThreadReverseDrag(50f, -80f))
        assertEquals(50f, consumeCommentThreadReverseDrag(-50f, 80f))
        assertEquals(0f, consumeCommentThreadReverseDrag(0f, -80f))
        assertEquals(0f, consumeCommentThreadReverseDrag(50f, 20f))
    }

    @Test
    fun `both hosts move the panel background with the thread and preserve vertical blur reveal`() {
        listOf(
            "feature/video/ui/components/VideoCommentSheetHost.kt",
            "feature/dynamic/components/DynamicCommentSheet.kt",
        ).forEach { path ->
            val source = source(path)
            val overlay = SourceTextAssertions.slice(
                source,
                ".then(threadDrag.containerModifier)",
                "SubReplyDetailContent(",
            )
            val dense = dense(source)
            assertTrue(overlay.indexOf(".graphicsLayer") >= 0)
            assertTrue(overlay.indexOf(".background(") > overlay.indexOf(".graphicsLayer"))
            assertTrue(overlay.contains("translationY = threadDrag.offsetPx.value +"))
            assertTrue(source.contains("headerDragModifier = threadDrag.headerModifier"))
            assertTrue(
                source.contains(
                    "resolveCommentThreadCoveredBlurProgress(maxOf(threadBackProgress, threadDrag.revealProgress))"
                )
            )
            // 线程内容的进出场统一走共享原生弹层动画（竖向位移 + 淡入淡出），
            // 不再在两个宿主里各写一份 slideIn/OutVertically。
            assertTrue(Regex("enter = \\w+\\.contentEnter,").containsMatchIn(source))
            assertTrue(
                dense.contains(
                    "exit=if(threadBackCompleted)androidx.compose.animation.ExitTransition.Noneelse"
                )
            )
            assertTrue(source.contains(".contentExit"))
        }
    }

    @Test
    fun `shared sheet motion keeps the vertical slide and fade transition`() {
        val motionHost = SourceTextAssertions.read(
            "design-system/src/main/java/com/android/purebilibili/core/ui/AppSheetComponents.kt"
        )
        val enter = SourceTextAssertions.slice(
            motionHost,
            "internal fun bottomSheetContentEnterTransition(",
            "internal fun bottomSheetContentExitTransition(",
        )
        val exit = SourceTextAssertions.slice(
            motionHost,
            "internal fun bottomSheetContentExitTransition(",
            "fun AppModalSheetNavigationHost(",
        )
        assertTrue(enter.contains("slideInVertically("))
        assertTrue(enter.contains("fadeIn("))
        assertTrue(exit.contains("slideOutVertically("))
        assertTrue(exit.contains("fadeOut("))
    }

    @Test
    fun `thread does not drag the underlying main panel`() {
        val source = source("feature/video/ui/components/VideoCommentSheetHost.kt")
        val dense = dense(source)
        assertTrue(
            dense.contains("Modifier.pointerInput(mainSheetVisible,hostContent,mainSheetMeasuredHeightPx,)"),
            "主面板拖动绑定应只依赖显隐/内容/高度三个 key",
        )
        val handler = dense.substringAfter(".pointerInput(mainSheetVisible,hostContent,mainSheetMeasuredHeightPx,)")
            .substringBefore("detectVerticalDragGestures")
        assertTrue(handler.contains("hostContent!=VideoCommentSheetHostContent.MAIN_LIST"))
        assertTrue(source.contains("listState = mainCommentListState"))
    }

    private fun dense(source: String): String = source.replace(Regex("\\s+"), "")

    private fun source(path: String): String = SourceTextAssertions.read(
        "app/src/main/java/com/android/purebilibili/$path"
    )
}
