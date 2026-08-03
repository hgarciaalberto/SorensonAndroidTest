package com.sorenson.androidtest.data.remote.dto

import kotlinx.serialization.Serializable

/** The `user` object of a video payload — the author shown on both the catalog row and the detail. */
@Serializable
data class VideoUserDto(
    val id: Long,
    val name: String,
    val url: String? = null,
)
