package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdaptiveListVisualCapabilitiesTest {

    @Test
    fun `material3 capabilities preserve explicit chevron and roomier metrics`() {
        val capabilities = resolveAdaptiveListVisualCapabilities(AppUiStyle.MATERIAL3)

        assertTrue(capabilities.showExplicitActionChevron)
        assertEquals(40, capabilities.componentSpec.iconContainerSizeDp)
        assertEquals(16, capabilities.rowSpec.insideHorizontalPaddingDp)
        assertEquals(16, capabilities.rowSpec.trailingIconSizeDp)
        assertEquals(AppChromeSizeTokens.CompactRowMinHeightDp, capabilities.rowSpec.minTouchTargetHeightDp)
        assertTrue(capabilities.rowSpec.minTouchTargetHeightDp >= 44)
    }

    @Test
    fun `miuix capabilities use native action affordance and dense metrics`() {
        val capabilities = resolveAdaptiveListVisualCapabilities(AppUiStyle.MIUIX)

        assertFalse(capabilities.showExplicitActionChevron)
        assertEquals(38, capabilities.componentSpec.iconContainerSizeDp)
        assertEquals(16, capabilities.rowSpec.insideHorizontalPaddingDp)
        assertEquals(14, capabilities.rowSpec.trailingIconSizeDp)
        assertEquals(
            AppChromeSizeTokens.MiuixPreferenceRowMinHeightDp,
            capabilities.rowSpec.minTouchTargetHeightDp,
        )
        assertTrue(capabilities.rowSpec.minTouchTargetHeightDp >= 44)
    }

    @Test
    fun `both styles keep the shared horizontal inset and a usable minimum height`() {
        val material = resolveAdaptiveListVisualCapabilities(AppUiStyle.MATERIAL3)
        val miuix = resolveAdaptiveListVisualCapabilities(AppUiStyle.MIUIX)

        // 两侧内距共用 16dp，长标题只在垂直方向增长，不靠压缩内距换行。
        assertEquals(material.rowSpec.insideHorizontalPaddingDp, miuix.rowSpec.insideHorizontalPaddingDp)
        assertEquals(16, material.rowSpec.insideHorizontalPaddingDp)
        assertTrue(material.rowSpec.insideVerticalPaddingDp > 0)
        assertTrue(miuix.rowSpec.insideVerticalPaddingDp > 0)
        assertTrue(miuix.rowSpec.minTouchTargetHeightDp >= AppChromeSizeTokens.CompactRowMinHeightDp)
    }
}
