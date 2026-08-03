package com.sorenson.androidtest.domain.util

/**
 * Renders a duration in seconds as `m:ss`.
 *
 * Pure and Android-free so it can be unit tested on the JVM and reused from any layer. Minutes are
 * not zero-padded and are not capped at 60, seconds always are: `7` renders as `0:07`, `95` renders
 * as `1:35`, `3600` renders as `60:00`.
 */
object DurationFormatter {
    private const val SECONDS_PER_MINUTE = 60

    fun format(totalSeconds: Int): String {
        val safeSeconds = totalSeconds.coerceAtLeast(0)
        val minutes = safeSeconds / SECONDS_PER_MINUTE
        val seconds = safeSeconds % SECONDS_PER_MINUTE
        return "$minutes:${seconds.toString().padStart(2, '0')}"
    }
}
