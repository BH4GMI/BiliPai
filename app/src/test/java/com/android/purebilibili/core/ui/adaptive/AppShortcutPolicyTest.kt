package com.android.purebilibili.core.ui.adaptive

import android.app.Application
import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 真实构造 android.view.KeyEvent：`unitTests.isReturnDefaultValues = true` 下 android.jar
 * 的构造器与取值器全部返回 0，事件永远读不到 metaState/keyCode，所有键位断言都会失真
 * （正例被压成 null、反例假通过）。因此与 PlayerKeyboardPolicyTest 一致，用 Robolectric
 * 提供真实实现。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, application = Application::class)
class AppShortcutPolicyTest {

    private fun createKeyEvent(
        keyCode: Int,
        action: Int = KeyEvent.ACTION_DOWN,
        metaState: Int = 0,
        repeatCount: Int = 0,
    ): KeyEvent {
        return KeyEvent(0L, 0L, action, keyCode, repeatCount, metaState)
    }

    @Test
    fun resolveAppShortcutAction_mapsCtrlCombinations() {
        assertEquals(
            AppShortcutAction.OpenSearch,
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_K, metaState = KeyEvent.META_CTRL_ON)),
        )
        assertEquals(
            AppShortcutAction.OpenSearch,
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_F, metaState = KeyEvent.META_CTRL_ON)),
        )
        assertEquals(
            AppShortcutAction.OpenSettings,
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_COMMA, metaState = KeyEvent.META_CTRL_ON)),
        )
    }

    @Test
    fun resolveAppShortcutAction_mapsCtrlDigitsToBottomNavIndex() {
        assertEquals(
            AppShortcutAction.SelectBottomNavItem(0),
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_1, metaState = KeyEvent.META_CTRL_ON)),
        )
        assertEquals(
            AppShortcutAction.SelectBottomNavItem(8),
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_9, metaState = KeyEvent.META_CTRL_ON)),
        )
        assertEquals(
            AppShortcutAction.SelectBottomNavItem(3),
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_NUMPAD_4, metaState = KeyEvent.META_CTRL_ON)),
        )
    }

    @Test
    fun resolveAppShortcutAction_ignoresKeyupAndRepeatedDowns() {
        assertNull(
            resolveAppShortcutAction(
                createKeyEvent(KeyEvent.KEYCODE_K, action = KeyEvent.ACTION_UP, metaState = KeyEvent.META_CTRL_ON),
            )
        )
        assertNull(
            resolveAppShortcutAction(
                createKeyEvent(KeyEvent.KEYCODE_K, repeatCount = 1, metaState = KeyEvent.META_CTRL_ON),
            )
        )
    }

    @Test
    fun resolveAppShortcutAction_requiresPureCtrlModifier() {
        // 正例对照：同一按键在纯 Ctrl 下必须命中，避免「全都返回 null」的假通过。
        assertEquals(
            AppShortcutAction.OpenSearch,
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_K, metaState = KeyEvent.META_CTRL_ON)),
        )
        // 无修饰键的普通按键放行，由文本输入与页面自身处理。
        assertNull(resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_K)))
        // Alt/Meta/Shift 修饰组合交给系统与其它输入路径。
        assertNull(
            resolveAppShortcutAction(
                createKeyEvent(KeyEvent.KEYCODE_K, metaState = KeyEvent.META_CTRL_ON or KeyEvent.META_ALT_ON),
            )
        )
        assertNull(
            resolveAppShortcutAction(
                createKeyEvent(KeyEvent.KEYCODE_K, metaState = KeyEvent.META_CTRL_ON or KeyEvent.META_META_ON),
            )
        )
        assertNull(
            resolveAppShortcutAction(
                createKeyEvent(KeyEvent.KEYCODE_1, metaState = KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON),
            )
        )
        // 同一数字键在纯 Ctrl 下仍要命中，证明上面的 null 来自修饰键过滤而不是解析失效。
        assertEquals(
            AppShortcutAction.SelectBottomNavItem(0),
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_1, metaState = KeyEvent.META_CTRL_ON)),
        )
    }

    @Test
    fun resolveAppShortcutAction_doesNotShadowTextEditingDefaults() {
        // 官方默认文本编辑快捷键不得被本策略占用。
        assertNull(
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_C, metaState = KeyEvent.META_CTRL_ON)),
        )
        assertNull(
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_V, metaState = KeyEvent.META_CTRL_ON)),
        )
        assertNull(
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_A, metaState = KeyEvent.META_CTRL_ON)),
        )
        assertNull(
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_Z, metaState = KeyEvent.META_CTRL_ON)),
        )
        // 对照：同批 Ctrl 组合里的非文本键仍然有效。
        assertEquals(
            AppShortcutAction.OpenSearch,
            resolveAppShortcutAction(createKeyEvent(KeyEvent.KEYCODE_K, metaState = KeyEvent.META_CTRL_ON)),
        )
    }

    @Test
    fun appShortcutDefinitions_coverEveryActionKind() {
        val actions = APP_SHORTCUT_DEFINITIONS.map { it.action }
        assertTrue(actions.any { it is AppShortcutAction.OpenSearch })
        assertTrue(actions.any { it is AppShortcutAction.OpenSettings })
        assertTrue(actions.any { it is AppShortcutAction.SelectBottomNavItem })
        // 对照表与解析结果必须一致：表中每个按键组合解析出的动作与声明的动作相同。
        assertEquals(
            listOf(AppShortcutAction.OpenSearch, AppShortcutAction.OpenSettings, AppShortcutAction.SelectBottomNavItem(0)),
            APP_SHORTCUT_DEFINITIONS.map { definition ->
                resolveAppShortcutAction(
                    createKeyEvent(
                        when (definition.helperCharacter) {
                            'K' -> KeyEvent.KEYCODE_K
                            ',' -> KeyEvent.KEYCODE_COMMA
                            else -> KeyEvent.KEYCODE_1
                        },
                        metaState = definition.helperMetaState,
                    )
                )?.let { action ->
                    if (action is AppShortcutAction.SelectBottomNavItem) {
                        AppShortcutAction.SelectBottomNavItem(0)
                    } else {
                        action
                    }
                }
            },
        )
    }

    @Test
    fun playerShortcutHelperDefinitions_haveUniqueKeyCombinationsAndCoverCorePlaybackKeys() {
        val combinations = PLAYER_SHORTCUT_HELPER_DEFINITIONS.map { it.keyCode to it.modifiers }
        assertEquals(combinations.size, combinations.toSet().size)
        assertTrue((KeyEvent.KEYCODE_SPACE to 0) in combinations)
        assertTrue((KeyEvent.KEYCODE_F to 0) in combinations)
        assertTrue((KeyEvent.KEYCODE_M to 0) in combinations)
        assertTrue((KeyEvent.KEYCODE_DPAD_RIGHT to KeyEvent.META_SHIFT_ON) in combinations)
    }
}
