package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.theme.AppUiStyle
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsLanguageStateTest {

    @Test
    fun settingsUiState_defaultsToMaterial3Style() {
        // 默认值由 ThemeSelectionStore 的迁移表决定：全量缺失时回落 Material 3。
        assertEquals(AppUiStyle.MATERIAL3, SettingsUiState().themeSelection)
    }

    @Test
    fun settingsUiState_preservesExplicitUiStyle() {
        assertEquals(
            AppUiStyle.MIUIX,
            SettingsUiState(themeSelection = AppUiStyle.MIUIX).themeSelection,
        )
    }

    @Test
    fun settingsUiState_defaultsToFollowSystemLanguage() {
        assertEquals(
            AppLanguage.FOLLOW_SYSTEM,
            SettingsUiState().appLanguage
        )
    }

    @Test
    fun settingsUiState_preservesExplicitLanguageSelection() {
        val state = SettingsUiState(appLanguage = AppLanguage.ENGLISH)

        assertEquals(AppLanguage.ENGLISH, state.appLanguage)
    }
}
