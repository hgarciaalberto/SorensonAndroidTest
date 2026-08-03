package com.sorenson.androidtest.domain.model

/**
 * One downloadable rendition of a video.
 *
 * A single video ships several of these at different resolutions, and the same [quality] tier can
 * appear more than once, which is why playback selection has to look at [width] and [height] rather
 * than at [quality] alone.
 */
data class VideoFile(
    val id: Int,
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
}
