package com.sorenson.androidtest.domain.model

/**
 * Creator of a video, taken from the `user` object of the Pexels payload.
 */
data class Author(
    val id: Long,
    val name: String,
    val url: String,
)
