package com.sorenson.androidtest.domain.util

/**
 * Renders a duration in seconds as `m:ss`.
 *
 * Pure and Android-free so it can be unit tested on the JVM and reused from any layer. Minutes are
 * not zero-padded and are not capped at 60, seconds always are: `7` renders as `0:07`, `95` renders
 * as `1:35`, `3600` renders as `60:00`.
 */
object DurationFormatter {
    fun format(totalSeconds: Int): String = TODO("T2 — implemented in the /implement phase")
}
