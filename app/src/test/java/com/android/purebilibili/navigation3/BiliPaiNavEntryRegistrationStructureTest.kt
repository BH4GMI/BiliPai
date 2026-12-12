package com.android.purebilibili.navigation3

import com.android.purebilibili.testutil.NavigationEntrySource
import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 守护 BiliPaiNavKey 每个具体类型都必须在 BiliPaiNavEntryProvider 注册 entry。
 *
 * Miuix NavDisplay.build() 按 key 的精确运行时类查找 factory，缺注册会在重组时抛
 * "No entry { } registered for ..."。HistorySearch / WatchLaterSearch / FavoriteSearch
 * 曾漏注册导致该崩溃。
 */
class BiliPaiNavEntryRegistrationStructureTest {

    @Test
    fun everyConcreteNavKeyHasARegisteredEntry() {
        // entry 扫描统一走 NavigationEntrySource：entry / sharedControlEntry / settingsEntry
        // 三种 helper 都算注册，只认字面 `entry<…>` 会把另外两种误报成漏注册。
        val keySource = SourceTextAssertions.read(KEY_DECLARATIONS)
        val providerSource = SourceTextAssertions.read(ENTRY_PROVIDER)

        val declaredKeys = Regex("""(?:data class|data object) ([A-Za-z]+)""")
            .findAll(keySource)
            .map { it.groupValues[1] }
            .toSet()

        // 守护本身不能退化：导航键是一份不断增长的白名单，扫描不到内容就说明锚点失效了。
        assertTrue(declaredKeys.size > 50, "Nav key declaration scan must find the key set")

        val registeredKeys = NavigationEntrySource.registeredKeys(providerSource)
        assertTrue(registeredKeys.size > 50, "Entry registration scan must find the entry set")

        assertEquals(declaredKeys, registeredKeys)
    }

    private companion object {
        const val KEY_DECLARATIONS =
            "app/src/main/java/com/android/purebilibili/navigation3/BiliPaiNavKey.kt"
        const val ENTRY_PROVIDER =
            "app/src/main/java/com/android/purebilibili/navigation3/BiliPaiNavEntryProvider.kt"
    }
}
