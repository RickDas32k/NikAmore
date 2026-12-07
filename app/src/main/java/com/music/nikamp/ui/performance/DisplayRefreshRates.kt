package com.music.nikamp.ui.performance

import android.os.Build
import android.view.Display
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MIN_PERFORMANCE_REFRESH_RATE = 50
private const val MAX_REASONABLE_REFRESH_RATE = 240

data class RefreshModeCandidate(
    val modeId: Int,
    val physicalWidth: Int,
    val physicalHeight: Int,
    val refreshRate: Float,
)

/** Refresh rates the current display can actually select, normalized for UI labels. */
fun Display?.supportedPerformanceRefreshRates(): List<Int> {
    val fallback = this?.refreshRate?.roundToInt()?.coerceAtLeast(MIN_PERFORMANCE_REFRESH_RATE) ?: 120
    return this?.supportedModes
        ?.asSequence()
        ?.map { it.refreshRate.roundToInt() }
        ?.filter { it in MIN_PERFORMANCE_REFRESH_RATE..MAX_REASONABLE_REFRESH_RATE }
        ?.distinct()
        ?.sorted()
        ?.toList()
        ?.ifEmpty { listOf(fallback) }
        ?: listOf(fallback)
}

/** Maps a saved preference to a real mode, including preferences restored on another device. */
fun Display?.resolvePerformanceRefreshRate(preferred: Int): Int {
    if (this == null) return preferred.coerceIn(MIN_PERFORMANCE_REFRESH_RATE, MAX_REASONABLE_REFRESH_RATE)
    return supportedPerformanceRefreshRates().minBy { abs(it - preferred) }
}

/**
 * Selects a [Display.Mode.getModeId] matching the current physical resolution whose
 * refresh rate is closest to [targetHz], avoiding unwanted resolution changes.
 */
fun resolvePreferredDisplayModeId(
    modes: List<RefreshModeCandidate>,
    activeWidth: Int,
    activeHeight: Int,
    targetHz: Int,
): Int? {
    val sameResolution = modes.filter {
        it.physicalWidth == activeWidth && it.physicalHeight == activeHeight
    }
    val pool = sameResolution.ifEmpty { modes }
    return pool
        .filter { it.refreshRate.roundToInt() in MIN_PERFORMANCE_REFRESH_RATE..MAX_REASONABLE_REFRESH_RATE }
        .minWithOrNull(
            compareBy<RefreshModeCandidate> { abs(it.refreshRate - targetHz) }
                .thenByDescending { it.refreshRate },
        )
        ?.modeId
}

/**
 * Finds the best display mode ID on [this] [Display] matching the active resolution
 * and requested [preferred] refresh rate (e.g. 120Hz), or 0 when unavailable.
 */
fun Display?.preferredPerformanceDisplayModeId(preferred: Int): Int {
    if (this == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return 0
    val active = mode ?: return 0
    val candidates = supportedModes.orEmpty().map {
        RefreshModeCandidate(
            modeId = it.modeId,
            physicalWidth = it.physicalWidth,
            physicalHeight = it.physicalHeight,
            refreshRate = it.refreshRate,
        )
    }
    return resolvePreferredDisplayModeId(
        modes = candidates,
        activeWidth = active.physicalWidth,
        activeHeight = active.physicalHeight,
        targetHz = preferred,
    ) ?: 0
}
