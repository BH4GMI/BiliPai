package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertTrue

class QualitySwitchFailureDialogStructureTest {

    @Test
    fun `once checkbox is placed at the trailing edge of its dialog row`() {
        val source = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/video/screen/VideoDetailOverlayHost.kt"
        )
        // 只比较标识符顺序，不依赖换行/缩进排版；标记缺失时 slice 会直接失败。
        val onceRow = SourceTextAssertions.slice(
            source,
            "fun dismissQualitySwitchFailureDialogAfterUserChoice()",
            "confirmButton =",
        )

        val labelIndex = onceRow.indexOf("text = stringResource(R.string.w10v_prompt_once_only)")
        val checkboxIndex = onceRow.indexOf("AppCheckbox(")

        assertTrue(labelIndex >= 0, "once-only label must stay inside the dialog text row")
        assertTrue(checkboxIndex > labelIndex, "checkbox must follow the once-only label")
        assertTrue(onceRow.contains("modifier = Modifier.weight(1f)"))
    }

    private fun loadSource(path: String): String = SourceTextAssertions.read(path)
}
