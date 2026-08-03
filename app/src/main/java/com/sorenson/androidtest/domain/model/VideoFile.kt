package com.sorenson.androidtest.domain.model

/**
 * One downloadable rendition of a video.
 *
 * A single video ships several of these at different resolutions, and the same [quality] tier can
 * appear more than once, which is why playback selection has to look at [width] and [height] rather
 * than at [quality] alone.
 */
data class VideoFile(
    val id: Long,
    val quality: VideoQuality,
    val fileType: String,
    val width: Int,
    val height: Int,
    val link: String,
    /** Frames per second, or `null` when the API omitted it. Shown on the detail screen. */
    val fps: Double? = null,
    /** File size in bytes, or `null` when the API omitted it. */
    val sizeBytes: Long? = null,
) {
    /** `"1080x1920"`, the label used wherever a rendition is described. */
    val resolutionLabel: String get() = "${width}x$height"

    /**
     * Short label for the badge and the quality menu.
     *
     * The API returns `quality: null` on plenty of real files — the `ocean` search is full of them —
     * and rendering the enum name directly put a literal "UNKNOWN" chip on those rows. Falling back
     * to the resolution is both more accurate and more useful than the tier ever was.
     */
    val qualityLabel: String
        get() =
            when {
                quality != VideoQuality.UNKNOWN -> quality.name
                else ->
                    when (val shortEdge = minOf(width, height)) {
                        in 2160..Int.MAX_VALUE -> "4K"
                        in 1080..2159 -> "1080p"
                        in 720..1079 -> "720p"
                        in 1..719 -> "${shortEdge}p"
                        else -> "SD"
                    }
            }
}
