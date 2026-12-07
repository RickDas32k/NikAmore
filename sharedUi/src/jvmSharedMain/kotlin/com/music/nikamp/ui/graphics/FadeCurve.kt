package com.music.nikamp.ui.graphics

/**
 * Smootherstep, `6t^5 - 15t^4 + 10t^3`, for a fade across `t` in 0..1.
 */
fun smootherStep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * x * (x * (x * 6f - 15f) + 10f)
}

/** How many stops a gradient following [smootherStep] is cut into. */
const val FADE_CURVE_STOPS = 16
