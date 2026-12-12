package com.android.purebilibili.core.ui

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertTrue

class AdaptiveTooltipIntegrationTest {

    @Test
    fun appearanceDescriptionCardAndAdaptiveTooltipWireOfficialPath() {
        val tooltipSource = SourceTextAssertions.read(
            "design-system/src/main/java/com/android/purebilibili/core/ui/AdaptiveTooltip.kt"
        )
        val settingsScaffold = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/settings/ui/SettingsPageScaffold.kt"
        )
        val appearanceSource = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/settings/screen/AppearanceSettingsScreen.kt"
        )

        assertTrue(tooltipSource.contains("MiuixTooltipBox("))
        assertTrue(tooltipSource.contains("rememberPresetPrimitiveRenderer()"))
        // 提示气泡已上移到设置页骨架（AppearanceSettingsScreen 只保留 SettingsPageScaffold 调用），
        // 因此断言落在真正渲染 ticket 的骨架文件上。
        assertTrue(settingsScaffold.contains("AdaptivePlainTooltipBox("))
        assertTrue(appearanceSource.contains("SettingsPageScaffold("))
    }
}
