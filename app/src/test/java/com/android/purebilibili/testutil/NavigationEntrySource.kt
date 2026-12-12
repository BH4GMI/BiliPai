package com.android.purebilibili.testutil

import kotlin.test.assertTrue

/**
 * `BiliPaiNavEntryProvider.kt` 的 entry 扫描工具。
 *
 * 同一个导航键可以由三种 helper 注册：`entry`（无容器转场）、`sharedControlEntry`（共享转场绑定到
 * 具体页面）和 `settingsEntry`（设置容器 morph）。任何只认字面 `entry<…>` 的扫描都会把另外两种
 * 误判为「漏注册」，所以这里统一用 `\w*[Ee]ntry<BiliPaiNavKey.X>` 作为唯一锚点，避免两处测试
 * 各自维护一套正则再次同时过期。
 */
object NavigationEntrySource {

    private val ENTRY_CALL = Regex("""\w*[Ee]ntry<BiliPaiNavKey\.([A-Za-z]+)>\s*\(""")

    /** 所有已注册的导航键名（三种 helper 合并去重）。 */
    fun registeredKeys(providerSource: String): Set<String> =
        ENTRY_CALL.findAll(providerSource)
            .mapTo(linkedSetOf()) { match -> match.groupValues[1] }

    /**
     * 单个导航键的 entry 实参文本：从 entry 调用到它的 `content = content`。
     *
     * 标记缺失会显式失败，而不是退化成整文件前缀。
     */
    fun entryArguments(providerSource: String, keyName: String): String {
        val call = Regex("""\w*[Ee]ntry<BiliPaiNavKey\.${Regex.escape(keyName)}>\s*\(""")
            .find(providerSource)
        assertTrue(call != null, "No entry registered for BiliPaiNavKey.$keyName")
        val start = call!!.range.first
        val end = providerSource.indexOf("content = content", start)
        assertTrue(
            end > start,
            "Entry for BiliPaiNavKey.$keyName must be a single call ending with content = content",
        )
        return providerSource.substring(start, end)
    }
}
