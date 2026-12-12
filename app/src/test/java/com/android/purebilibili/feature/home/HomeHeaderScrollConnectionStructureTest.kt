package com.android.purebilibili.feature.home

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 搜索行收放与列表滚动同源：手指拖动和松手后的惯性都走同一条位移通道。
 * 一旦按 [androidx.compose.ui.input.nestedscroll.NestedScrollSource] 分流，
 * 甩动时只有卡片在动、搜索行会停在半截，失去与卡片一致的惯性。
 */
class HomeHeaderScrollConnectionStructureTest {

    private val source = File("src/main/java/com/android/purebilibili/feature/home/HomeHeaderScrollConnection.kt")
        .takeIf { it.exists() }
        ?: File("app/src/main/java/com/android/purebilibili/feature/home/HomeHeaderScrollConnection.kt")

    @Test
    fun searchCollapseFollowsEveryScrollSource() {
        val preScrollBody = source.readText()
            .substringAfter("override fun onPreScroll")
            .substringBefore("override fun onPostScroll")

        assertTrue(preScrollBody.contains("currentOnSearchScrollDelta.value(available.y)"))
        assertFalse(
            preScrollBody.contains("source == NestedScrollSource.UserInput && configuration.searchCollapseEnabled"),
            "搜索行不能只在手指拖动时收放，惯性位移必须走同一条路径",
        )
        assertFalse(
            preScrollBody.contains("source != NestedScrollSource.UserInput"),
            "搜索行不能反向排除惯性位移",
        )
    }
}
