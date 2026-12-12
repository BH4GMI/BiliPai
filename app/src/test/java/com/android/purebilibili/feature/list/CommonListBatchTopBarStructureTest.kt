package com.android.purebilibili.feature.list

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CommonListBatchTopBarStructureTest {
    @Test
    fun batchModeHidesBrowsingActionsBeforeRenderingBatchActions() {
        val source = SourceTextAssertions.read(COMMON_LIST_SCREEN)
        val actions = SourceTextAssertions.slice(
            source,
            "actions = {",
            "colors = TopAppBarDefaults.topAppBarColors(",
        )

        // 批量模式判定提前到 actions 之前，覆盖全部 5 个批量来源。
        SourceTextAssertions.assertContains(
            source,
            "val isBatchActionMode = isFavoriteBatchMode || isHistoryBatchMode || " +
                "isFavoriteDetailBatchMode || isFavoriteFolderSelectionMode || isLikedBatchMode || " +
                "isFavoriteCategorySelectionMode",
        )
        assertTrue(actions.contains("if (!isBatchActionMode)"))
    }

    @Test
    fun personalListsUsePinchZoomColumnsInsteadOfLayoutToggle() {
        val source = SourceTextAssertions.read(COMMON_LIST_SCREEN)

        assertFalse(source.contains("VideoListLayoutToggle("))
        assertTrue(source.contains("homeFeedPinchZoom("))
        assertTrue(source.contains("resolveHomeFeedPinchColumnBounds("))
        assertTrue(source.contains("GridPinchColumnHudPill("))
    }

    private companion object {
        const val COMMON_LIST_SCREEN =
            "app/src/main/java/com/android/purebilibili/feature/list/CommonListScreen.kt"
    }
}
