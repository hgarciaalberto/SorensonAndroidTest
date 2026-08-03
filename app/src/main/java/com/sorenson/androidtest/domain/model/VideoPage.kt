package com.sorenson.androidtest.domain.model

/**
 * One page of catalog results.
 *
 * A domain type rather than a DTO: the ViewModel needs [totalResults] to know when to stop paging,
 * and leaking `PexelsPageDto` upwards would put a wire format in `domain`.
 *
 * `next_page` is deliberately absent. The live API returns it malformed — with a duplicated
 * `/v1/v1/` segment on both `popular` and `search` — so paging is driven by incrementing [page].
 */
data class VideoPage(
    val videos: List<Video>,
    val page: Int,
    val totalResults: Int,
) {
    /**
     * Whether another page is worth requesting, given how many items have been accumulated so far.
     *
     * **A short page does NOT mean the end of the list.** Probed against the live API, a search
     * returned 19 items for `per_page=20` on page 1 while `total_results` was 3057, and pages 2 and 3
     * returned a full 20. Using "fewer items than requested means done" would silently truncate the
     * whole feature to a single page for such a query — so only an empty page, or reaching
     * [totalResults], ends pagination.
     */
    fun hasMoreAfter(accumulatedCount: Int): Boolean = videos.isNotEmpty() && accumulatedCount < totalResults
}
