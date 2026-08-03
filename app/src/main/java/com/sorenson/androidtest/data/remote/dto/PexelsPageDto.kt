package com.sorenson.androidtest.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Root of the *list* endpoints, which wrap the videos in paging metadata.
 *
 * The detail endpoint returns a bare [VideoDto] with no wrapper, hence two DTO roots.
 *
 * [nextPage] is nullable because it disappears on the last page — and, on the live API, it comes
 * back with a duplicated `/v1/v1/` segment. That is a server-side quirk, not something to repair
 * here: pagination belongs to spec 002.
 */
@Serializable
data class PexelsPageDto(
    val page: Int,
    @SerialName("per_page") val perPage: Int,
    val videos: List<VideoDto> = emptyList(),
    @SerialName("total_results") val totalResults: Int = 0,
    @SerialName("next_page") val nextPage: String? = null,
    val url: String? = null,
)
