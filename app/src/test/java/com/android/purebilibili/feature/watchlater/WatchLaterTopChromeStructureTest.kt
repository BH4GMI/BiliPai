package com.android.purebilibili.feature.watchlater

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WatchLaterTopChromeStructureTest {
    @Test
    fun `watch later follows global immersive top chrome and progressive blur`() {
        val source = File(
            "src/main/java/com/android/purebilibili/feature/watchlater/WatchLaterScreen.kt"
        ).readText()

        // 顶栏折叠直接按「通用列表顶栏折叠模式」选择滚动行为，不再读取首页顶栏字段。
        assertTrue(source.contains("homeSettings.commonListHeaderCollapseMode"))
        assertTrue(source.contains("CommonListHeaderCollapseMode.ALWAYS_VISIBLE"))
        assertTrue(source.contains("CommonListHeaderCollapseMode.SHOW_ON_REVERSE_SCROLL"))
        assertTrue(source.contains("TopAppBarDefaults.enterAlwaysScrollBehavior()"))
        assertTrue(source.contains("TopAppBarDefaults.pinnedScrollBehavior()"))
        assertTrue(source.contains("BiliPaiImmersiveTopBar("))
        // 0.13 起顶栏不再包一层 layerBackdrop(...)，改为把 backdrop 交给沉浸顶栏并在
        // progressiveChromeActive 时启用渐进模糊。
        assertTrue(source.contains("val progressiveChromeActive = shouldUseBiliPaiProgressiveTopBlur("))
        assertTrue(source.contains("enabled = progressiveChromeActive"))
        assertTrue(source.contains("AppLiquidAwareSearchField("))
        assertTrue(source.contains("AppThemeAdaptiveTabRow("))
        assertTrue(source.contains("dragSelectionEnabled = !isBatchMode"))
        assertTrue(source.contains("tapPressRefractionEnabled = true"))
        assertTrue(source.contains("backdrop = watchLaterChromeBackdrop"))
        assertTrue(source.contains("miuixBackdrop = watchLaterChromeBackdrop"))
        assertTrue(source.contains("AppWindowActionMenu("))
        assertTrue(source.contains("w13_wl_listen_all"))
        // PiliPlus 批量操作：复制/移动平铺为文字按钮，对话框保留"复制到收藏夹"标题
        assertTrue(source.contains("w13_wl_copy_to_folder") && source.contains("w13_wl_move_to_folder"))
        // 批量操作悬浮入口 0.13 起统一为 AppFloatingToolbar。
        assertTrue(source.contains("AppFloatingToolbar("))
        assertFalse(source.contains("AppDropdownMenu("))
        assertFalse(source.contains("AppDropdownMenuItem("))
    }
}
