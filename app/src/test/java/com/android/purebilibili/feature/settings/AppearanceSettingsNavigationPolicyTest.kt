package com.android.purebilibili.feature.settings

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppearanceSettingsNavigationPolicyTest {

    @Test
    fun appearanceSettings_noLongerHostsNavigationManagementShortcuts() {
        val source = loadSource("app/src/main/java/com/android/purebilibili/feature/settings/screen/AppearanceSettingsScreen.kt")

        assertFalse(source.contains("openTopTabManagement("))
        assertFalse(source.contains("title = \"顶部标签页\""))
        assertFalse(source.contains("title = \"顶部栏自动收缩\""))
        assertFalse(source.contains("title = \"侧边导航栏\""))
    }

    @Test
    fun bottomBarSearchBelongsToNavigationSettings() {
        val appearanceSource = loadSource("app/src/main/java/com/android/purebilibili/feature/settings/screen/AppearanceSettingsScreen.kt")
        val navigationSource = loadSource("app/src/main/java/com/android/purebilibili/feature/settings/screen/BottomBarSettingsScreen.kt")
        val directorySource = loadSource("app/src/main/java/com/android/purebilibili/feature/settings/SettingsAdditionalDirectory.kt")

        assertFalse(appearanceSource.contains("title = \"底栏搜索按钮\""))
        assertFalse(appearanceSource.contains("setBottomBarSearchLayoutMode"))
        // 标题已本地化，按 settingId + 资源 id 断言归属，避免文案迁移再次失效。
        assertTrue(navigationSource.contains("SettingsItemAnchor(\"navigation.bottom_bar_search_enabled\")"))
        assertTrue(navigationSource.contains("settingItemTitle(\"navigation.bottom_bar_search_enabled\")"))
        assertTrue(directorySource.contains("PlaybackSettingItem(\"navigation.bottom_bar_search_enabled\""))
        assertTrue(directorySource.contains("R.string.w16a_dir_bar_search_btn"))
        assertTrue(navigationSource.contains("R.string.nav_bottom_search_summary"))
        assertFalse(navigationSource.contains("title = \"底栏搜索布局\""))
        assertFalse(navigationSource.contains("title = \"搜索框自动展开\""))
    }

    private fun loadSource(path: String): String {
        val normalizedPath = path.removePrefix("app/")
        val sourceFile = listOf(
            File(path),
            File(normalizedPath)
        ).firstOrNull { it.exists() }
        require(sourceFile != null) { "Cannot locate $path from ${File(".").absolutePath}" }
        return sourceFile.readText()
    }
}
