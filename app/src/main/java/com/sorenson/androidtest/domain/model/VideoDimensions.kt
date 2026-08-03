package com.sorenson.androidtest.domain.model

/**
 * Aspect-ratio arithmetic, kept in one place because getting it wrong is visible to the user.
 *
 * Spec 001 rendered every video in a hardcoded `16f / 9f` box. Pexels videos are predominantly
 * portrait — the captured payload is 1080x1920 — so every one of them was stretched. The ratio must
 * come from the video, never from a constant.
 */
object VideoDimensions {
    /** Used only when a video reports no usable dimensions at all. */
    const val FALLBACK_ASPECT_RATIO: Float = 16f / 9f

    /**
     * [width] / [height] as a positive float, or [FALLBACK_ASPECT_RATIO] when either dimension is
     * missing or zero — which also guards the division.
     */
    fun aspectRatio(
        width: Int,
        height: Int,
    ): Float = if (width > 0 && height > 0) width.toFloat() / height.toFloat() else FALLBACK_ASPECT_RATIO

    /** `true` when the video is taller than it is wide. */
    fun isPortrait(
        width: Int,
        height: Int,
    ): Boolean = height > width && width > 0

    /** A human label such as `"9:16"`, reduced by the greatest common divisor. */
    fun ratioLabel(
        width: Int,
        height: Int,
    ): String {
        if (width <= 0 || height <= 0) return "—"
        val divisor = gcd(width, height)
        return "${width / divisor}:${height / divisor}"
    }

    private tailrec fun gcd(
        a: Int,
        b: Int,
    ): Int = if (b == 0) a else gcd(b, a % b)
}
