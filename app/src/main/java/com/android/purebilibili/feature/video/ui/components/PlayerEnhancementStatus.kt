package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppSliderPreference
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.enhancement.gl.VideoEnhancementGLSurfaceView
import com.android.purebilibili.feature.enhancement.gl.EnhancementPerformance
import com.android.purebilibili.feature.enhancement.gl.ItmHdrConfig
import com.android.purebilibili.feature.enhancement.gl.ItmHdrResolutionMode
import com.android.purebilibili.feature.enhancement.gl.ItmHdrStatus
import com.android.purebilibili.feature.enhancement.gl.SpatialStatus
import com.android.purebilibili.feature.enhancement.npu.NpuEnhancementNative
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

internal val LocalEnhancementSurface = compositionLocalOf<VideoEnhancementGLSurfaceView?> { null }

@Composable
internal fun PlayerNpuEnhancementSettings(icon: ImageVector, spatialEnabled: Boolean) {
    val context = LocalContext.current
    val hasCunny = remember(context) { NpuEnhancementNative.cunnyAvailable(context) }
    val hasItm = remember(context) { NpuEnhancementNative.itmAvailable(context) }
    if (!hasCunny && !hasItm) return

    val itmEnabled by remember(context) { SettingsManager.getItmHdrEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    PlayerNpuUsage((hasCunny && spatialEnabled) || (hasItm && itmEnabled))

    val scope = rememberCoroutineScope()
    val report = LocalEnhancementSurface.current?.performance?.collectAsStateWithLifecycle()?.value
    if (hasItm) {
        val status = when (report?.itmHdr) {
            ItmHdrStatus.ACTIVE -> report.itmResolution?.let { "${stringResource(R.string.enhancement_active)}（$it）" }
                ?: stringResource(R.string.enhancement_active)
            ItmHdrStatus.WAITING -> stringResource(R.string.itm_hdr_waiting)
            ItmHdrStatus.THERMAL -> stringResource(R.string.enhancement_paused_thermal)
            ItmHdrStatus.ERROR -> stringResource(R.string.itm_hdr_error)
            else -> stringResource(R.string.enhancement_waiting)
        }
        AppSwitchPreference(
            icon = icon,
            title = stringResource(R.string.itm_hdr_title),
            subtitle = if (itmEnabled) stringResource(R.string.itm_hdr_status, status) else stringResource(R.string.itm_hdr_hint),
            checked = itmEnabled,
            onCheckedChange = { scope.launch { SettingsManager.setItmHdrEnabled(context, it) } },
        )
        if (itmEnabled) {
            ItmHdrTuningSection(icon = icon)
        }
    }
}

@Composable
internal fun ItmHdrTuningSection(icon: ImageVector) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val surface = LocalEnhancementSurface.current
    val config by remember(context) { SettingsManager.getItmHdrConfig(context) }
        .collectAsStateWithLifecycle(initialValue = ItmHdrConfig())
    // 拖动中的临时值：只走 GPU 实时预览，松手才落盘，避免拖动时频繁写 DataStore。
    var draft by remember { mutableStateOf<ItmHdrConfig?>(null) }
    val active = draft ?: config
    val preview: (ItmHdrConfig) -> Unit = { next ->
        draft = next
        surface?.updateItmHdrConfig(next)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                stringResource(R.string.itm_hdr_res_title),
                style = MaterialTheme.typography.titleSmall,
            )
            AppTextButton(onClick = {
                draft = null
                surface?.updateItmHdrConfig(ItmHdrConfig())
                scope.launch { SettingsManager.resetItmHdrTuning(context) }
            }) {
                AppText(stringResource(R.string.itm_hdr_reset))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ItmHdrResolutionMode.entries.forEach { mode ->
                AppFilterChip(
                    selected = active.resolutionMode == mode,
                    onClick = { scope.launch { SettingsManager.setItmHdrResolutionMode(context, mode) } },
                    label = { AppText(mode.label) },
                )
            }
        }
        AppSliderPreference(
            icon = icon,
            title = stringResource(R.string.itm_hdr_strength_title),
            subtitle = stringResource(R.string.itm_hdr_strength_sub),
            value = active.strength,
            onValueChange = { value -> preview(active.copy(strength = value)) },
            onValueChangeFinished = {
                val next = draft ?: active
                draft = null
                scope.launch { SettingsManager.setItmHdrStrength(context, next.strength) }
            },
            valueRange = 0f..1.5f,
            valueLabel = "${(active.strength * 100f).roundToInt()}%",
        )
        AppSliderPreference(
            icon = icon,
            title = stringResource(R.string.itm_hdr_local_title),
            subtitle = stringResource(R.string.itm_hdr_local_sub),
            value = active.localStrength,
            onValueChange = { value -> preview(active.copy(localStrength = value)) },
            onValueChangeFinished = {
                val next = draft ?: active
                draft = null
                scope.launch { SettingsManager.setItmHdrLocalStrength(context, next.localStrength) }
            },
            valueRange = 0f..2.0f,
            valueLabel = "${(active.localStrength * 100f).roundToInt()}%",
        )
        AppSliderPreference(
            icon = icon,
            title = stringResource(R.string.itm_hdr_sat_title),
            subtitle = stringResource(R.string.itm_hdr_sat_sub),
            value = active.saturation,
            onValueChange = { value -> preview(active.copy(saturation = value)) },
            onValueChangeFinished = {
                val next = draft ?: active
                draft = null
                scope.launch { SettingsManager.setItmHdrSaturation(context, next.saturation) }
            },
            valueRange = 0.7f..1.4f,
            valueLabel = "${(active.saturation * 100f).roundToInt()}%",
        )
        AppSliderPreference(
            icon = icon,
            title = stringResource(R.string.itm_hdr_highlight_title),
            subtitle = stringResource(R.string.itm_hdr_highlight_sub),
            value = active.highlightBoost,
            onValueChange = { value -> preview(active.copy(highlightBoost = value)) },
            onValueChangeFinished = {
                val next = draft ?: active
                draft = null
                scope.launch { SettingsManager.setItmHdrHighlightBoost(context, next.highlightBoost) }
            },
            valueRange = -0.15f..0.25f,
            valueLabel = "${if (active.highlightBoost >= 0f) "+" else ""}${(active.highlightBoost * 100f).roundToInt()}%",
        )
    }
}

@Composable
private fun PlayerNpuUsage(enabled: Boolean) {
    val surface = LocalEnhancementSurface.current
    // 移除表面时直接退出采集，避免空流保留上个播放器的最后一次读数。
    val usage = if (!enabled || surface == null) 0 else key(surface) {
        remember(surface) {
            flow {
                while (true) {
                    emit(surface.npuPercent())
                    delay(1000L)
                }
            }
        }.collectAsStateWithLifecycle(initialValue = surface.npuPercent()).value
    }
    AppText(
        stringResource(R.string.npu_player_usage, usage),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
internal fun PlayerSpatialStatus() {
    val report = LocalEnhancementSurface.current?.performance?.collectAsStateWithLifecycle()?.value
    val status = when (report?.spatial) {
        SpatialStatus.CUNNY, SpatialStatus.CUNNY_NPU -> stringResource(R.string.cunny_label)
        SpatialStatus.RAVU -> stringResource(R.string.ravu_label)
        SpatialStatus.DETAIL -> stringResource(R.string.spatial_detail)
        SpatialStatus.FAST -> stringResource(R.string.spatial_paused_speed)
        SpatialStatus.THERMAL -> stringResource(R.string.enhancement_paused_thermal)
        else -> stringResource(R.string.enhancement_waiting)
    }
    val label = if (report?.spatial == SpatialStatus.CUNNY_NPU) R.string.spatial_npu_status else R.string.spatial_status
    AppText(stringResource(label, status), modifier = Modifier.padding(horizontal = 16.dp))
}
