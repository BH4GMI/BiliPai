package com.android.purebilibili.core.ui.animation

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DampedDragAnimationIntegrationTest {

    @Test
    fun `FloatingBottomBar wires drag modifiers on the moving indicator`() {
        val floating = source("feature/home/components/FloatingBottomBar.kt")
        val dragPort = source("feature/home/components/miuix/DampedDragAnimation.kt")

        // 底座 rail 与浮动指示层各有一个状态机，但只有浮动指示层声明 canDrag 并挂拖拽 modifier。
        assertEquals(1, Regex("""canDrag\s*=""").findAll(floating).count())
        SourceTextAssertions.assertContains(floating, "canDrag = { offset ->")
        SourceTextAssertions.assertContains(floating, "pressedScale = pressedScale")

        // 拖拽 modifier 只挂一处，并且位于「移动指示层」的 translationX 计算之后；
        // 基座行只做点击，不能同时接管拖拽。
        assertEquals(
            1,
            Regex("""dampedDragAnimation\.modifier""").findAll(floating).count(),
            "drag modifier must be attached exactly once (indicator layer only)",
        )
        assertTrue(
            floating.indexOf("visualIndicatorPositionProvider() * tabWidthPx") <
                floating.indexOf("dampedDragAnimation.modifier"),
        )
        SourceTextAssertions.assertContains(
            floating,
            "(dragSelectionEnabled || longPressDragSelectionEnabled) && safeTabsCount > 1 -> dampedDragAnimation.modifier",
        )

        // 液体玻璃内容层单独使用 interactiveHighlight 的手势 modifier，不与拖拽栈重复接管。
        SourceTextAssertions.assertContains(
            floating,
            ".then(if (isLiquidGlassMode) interactiveHighlight?.gestureModifier ?: Modifier else Modifier)",
        )

        // 不得改用设计系统的通用横向拖拽栈，也不得另造输入层。
        assertFalse(floating.contains("horizontalDragGesture"))
        assertFalse(floating.contains("rememberDampedDragAnimationState"))
        assertFalse(floating.contains("BiliPaiBottomBarInputLayer"))

        // 拖拽端口：pointerInput + inspectDragGestures，横向与纵向共用同一实现。
        SourceTextAssertions.assertContains(
            dragPort,
            "private fun createDragModifier(verticalAxisOnly: Boolean): Modifier = Modifier.pointerInput(Unit) {",
        )
        SourceTextAssertions.assertContains(dragPort, "inspectDragGestures(")
        SourceTextAssertions.assertContains(
            dragPort,
            "val modifier: Modifier = createDragModifier(verticalAxisOnly = false)",
        )
        SourceTextAssertions.assertContains(
            dragPort,
            "val verticalModifier: Modifier = createDragModifier(verticalAxisOnly = true)",
        )
    }

    private fun source(path: String): String =
        SourceTextAssertions.read("app/src/main/java/com/android/purebilibili/$path")
}
