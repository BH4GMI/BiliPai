package com.android.purebilibili.core.ui

import kotlin.math.abs

/** Both player and header offsets run from the collapsed limit to zero. */
internal fun resolveCollapseScrollOffset(
    currentOffsetPx: Float,
    deltaPx: Float,
    minOffsetPx: Float,
    minUpdateDeltaPx: Float = 0f,
): Float {
    val current = currentOffsetPx.coerceIn(minOffsetPx, 0f)
    if (abs(deltaPx) < minUpdateDeltaPx) return current
    val next = (current + deltaPx).coerceIn(minOffsetPx, 0f)
    return if (abs(next - current) < minUpdateDeltaPx) current else next
}
