package com.android.purebilibili.feature.settings

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test

class AnimationSettingsScreenStructureTest {

    @Test
    fun animationSettingsScreen_controlsGlobalPredictivePreviewIndependently() {
        val source = animationSettingsSource()

        SourceTextAssertions.assertContains(
            source,
            "SettingsItemAnchor(\"animation.predictive_back_enabled\")",
        )
        SourceTextAssertions.assertContains(
            source,
            "title = settingItemTitle(\"animation.predictive_back_enabled\")",
        )
        SourceTextAssertions.assertContains(
            source,
            "SettingsManager.setPredictiveBackEnabled(context, enabled)",
        )
        SourceTextAssertions.assertContains(source, "SettingsManager.setPredictiveBackAnimationStyle(")
        SourceTextAssertions.assertContains(source, "SettingsManager.setPredictiveBackExitDirection(")
        SourceTextAssertions.assertContains(source, "val predictiveBackStyleOptions = listOf(")
        SourceTextAssertions.assertContains(source, "val predictiveBackExitDirectionOptions = listOf(")
        val predictiveItem = SourceTextAssertions.slice(
            source,
            "SettingsItemAnchor(\"animation.predictive_back_enabled\")",
            "AppPreferenceDivider()",
        )
        SourceTextAssertions.assertNotContains(predictiveItem, "enabled = state.cardTransitionEnabled")
    }

    @Test
    fun animationSettingsScreen_doesNotExposeLiveReturnPreviewToggle() {
        val source = animationSettingsSource()

        SourceTextAssertions.assertNotContains(source, "预测返回预览实时画面")
        SourceTextAssertions.assertNotContains(source, "videoTransitionLiveReturnPreviewEnabled")
        SourceTextAssertions.assertNotContains(source, "setVideoTransitionLiveReturnPreviewEnabled")
        SourceTextAssertions.assertNotContains(source, "getVideoTransitionLiveReturnPreviewEnabled")
    }

    @Test
    fun animationSettingsScreen_importsLiquidGlassSettingsAfterConfirmation() {
        val source = animationSettingsSource()

        SourceTextAssertions.assertContains(source, "ActivityResultContracts.OpenDocument()")
        SourceTextAssertions.assertContains(source, "readLiquidGlassImportSession(uri)")
        // 文案已本地化，按资源 id 断言确认对话框与说明。
        SourceTextAssertions.assertContains(source, "R.string.animation_import_title")
        SourceTextAssertions.assertContains(source, "R.string.animation_import_unchanged")
        SourceTextAssertions.assertContains(source, "applyLiquidGlassImport(importSession)")
    }

    private fun animationSettingsSource(): String = SourceTextAssertions.read(
        "app/src/main/java/com/android/purebilibili/feature/settings/screen/AnimationSettingsScreen.kt",
    )
}
