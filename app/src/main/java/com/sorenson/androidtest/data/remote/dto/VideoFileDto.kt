package com.sorenson.androidtest.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One rendition of a video. Every file observed on the live API is a progressive `video/mp4`; there
 * is no HLS or DASH, which is why only `media3-exoplayer` is on the classpath.
 *
 * [quality] is a free-form string (`"sd"`, `"hd"`, `"uhd"`, …) and repeats across different
 * resolutions, so it is kept raw here and classified into a tier when mapping to the domain.
 */
@Serializable
data class VideoFileDto(
    val id: Long,
    val quality: String? = null,
    @SerialName("file_type") val fileType: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val fps: Double? = null,
    val link: String,
    val size: Long? = null,
)
