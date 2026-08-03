package com.sorenson.androidtest.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A video as the API sends it, both inside [PexelsPageDto.videos] and as the bare root of the detail
 * endpoint.
 *
 * [fullRes] and [avgColor] come back `null` on real responses and [tags] comes back `[]`, so all
 * three are optional with defaults. Everything else is present on every response observed against
 * the live API.
 */
@Serializable
data class VideoDto(
    val id: Long,
    val width: Int,
    val height: Int,
    val duration: Int,
    val url: String? = null,
    val image: String,
    @SerialName("full_res") val fullRes: String? = null,
    @SerialName("avg_color") val avgColor: String? = null,
    val tags: List<String> = emptyList(),
    val user: VideoUserDto,
    @SerialName("video_files") val videoFiles: List<VideoFileDto> = emptyList(),
    @SerialName("video_pictures") val videoPictures: List<VideoPictureDto> = emptyList(),
)
