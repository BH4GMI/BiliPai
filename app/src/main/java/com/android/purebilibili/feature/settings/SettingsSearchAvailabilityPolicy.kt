package com.android.purebilibili.feature.settings

import android.content.Context
import com.android.purebilibili.feature.enhancement.npu.NpuEnhancementNative

internal const val ITM_HDR_ENABLED_SETTING_ID = "playback.itm_hdr_enabled"

/**
 * 设置搜索的索引是进程级静态目录，但设置页按设备能力隐藏部分行。
 * 返回当前设备实际不渲染的条目，让搜索结果与页面保持一致。
 */
internal fun unavailableSettingsSearchSettingIds(context: Context): Set<String> = buildSet {
    if (!NpuEnhancementNative.itmAvailable(context)) add(ITM_HDR_ENABLED_SETTING_ID)
}
