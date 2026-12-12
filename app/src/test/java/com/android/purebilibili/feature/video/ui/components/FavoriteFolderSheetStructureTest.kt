package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.testutil.SourceTextAssertions
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteFolderSheetStructureTest {

    private val source: String by lazy {
        SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/ui/components/FavoriteFolderSheet.kt"
        )
    }

    @Test
    fun `favorite folder sheet constrains sheet height and keeps footer outside the list`() {
        assertTrue(
            "sheet content should cap its height so the footer stays visible",
            source.contains(".heightIn(max = maxSheetHeight)")
        )
        assertTrue(
            "folder list should occupy the remaining height and scroll internally",
            source.contains("modifier = Modifier.weight(1f)")
        )
        assertTrue(
            "footer should reserve navigation bar space instead of being pushed out of view",
            source.contains(".navigationBarsPadding()")
        )
    }

    @Test
    fun `create folder action does not overlay the multi-select subtitle`() {
        // 标题区改为 Row：标题列 weight(1f) 独占剩余宽度，新建按钮自然排在行尾，
        // 不再需要 56dp 的固定占位。
        val titleRow = SourceTextAssertions.slice(
            source,
            ".padding(top = if (sidePanel) 12.dp else 2.dp, bottom = 10.dp),",
            "if (isLoading) {",
        )
        assertTrue(
            "title column must take the remaining width so 新建 cannot cover it",
            titleRow.contains("Column(modifier = Modifier.weight(1f))")
        )
        assertTrue(
            "create action should stay on the title row end",
            titleRow.contains("AppText(stringResource(R.string.w10v_new_folder))")
        )
        assertTrue(
            "subtitle should use its own line below the title",
            titleRow.contains("R.string.w10v_select_multiple_folders") &&
                titleRow.contains("MaterialTheme.typography.bodySmall")
        )
        assertFalse(
            "title row must not use the old 56dp horizontal inset",
            titleRow.contains(".padding(horizontal = 56.dp)")
        )
        assertFalse(
            "do not center a title+subtitle Column under the create action overlay",
            titleRow.contains("horizontalAlignment = Alignment.CenterHorizontally")
        )
    }
}
