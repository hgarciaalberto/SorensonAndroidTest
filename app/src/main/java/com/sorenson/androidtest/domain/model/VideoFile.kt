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
)
