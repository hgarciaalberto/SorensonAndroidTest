package com.sorenson.androidtest.domain.model

/**
 * A video as the feature understands it.
 *
 * [width] and [height] are the **source** resolution of the video, which is what the detail screen
 * displays. They are deliberately independent of the file playback ends up streaming: the source
 * resolution is a property of the video, the streamed file is a property of our selection policy.
 */
data class Video(
    val id: Long,
    val width: Int,
    val height: Int,
    val durationSeconds: Int,
    val thumbnailUrl: String,
    val author: Author,
    val files: List<VideoFile>,
)
