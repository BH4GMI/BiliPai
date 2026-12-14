package com.android.purebilibili.feature.enhancement.gl

internal enum class SpatialStatus { OFF, CUNNY, CUNNY_NPU, RAVU, DETAIL, FAST, THERMAL }

internal enum class ItmHdrStatus { OFF, WAITING, ACTIVE, THERMAL, ERROR }

internal data class EnhancementPerformance(
    val spatial: SpatialStatus = SpatialStatus.OFF,
    val itmHdr: ItmHdrStatus = ItmHdrStatus.OFF,
    val itmResolution: String? = null,
)
