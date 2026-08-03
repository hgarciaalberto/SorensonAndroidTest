package com.sorenson.androidtest.ui.screens.catalog

import com.sorenson.androidtest.domain.util.VideoError

/**
 * One catalog row, already formatted for display.
 *
 * Everything arrives pre-formatted rather than as raw numbers, so formatting is decided once in the
 * ViewModel and unit tested there instead of being re-derived on every recomposition.
 */
data class CatalogItemUi(
    val id: Long,
    val thumbnailUrl: String,
    val authorName: String,
    val formattedDuration: String,
    /** Source resolution, e.g. `"1080x1920"`. */
    val resolutionLabel: String,
    /** Best rendition tier available, e.g. `"HD"`. */
    val bestQualityLabel: String,
    /** Reduced aspect ratio, e.g. `"9:16"`. */
    val aspectRatioLabel: String,
    /** How many playable renditions the video offers. */
    val renditionCount: Int,
)

/**
 * The three states the catalog screen can be in. Mutually exclusive by construction: a `Loading`
 * state cannot carry stale content, and an `Error` state cannot carry a half-filled list.
 */
sealed interface CatalogUiState {
    data object Loading : CatalogUiState

    /**
     * Results on screen, plus everything paging needs.
     *
     * [pageError] deliberately lives **inside** `Content` rather than being the top-level [Error]
     * state. Replacing a screen full of results with a full-screen error because page 4 timed out
     * would be a regression; keeping it here makes that impossible to write by accident.
     */
    data class Content(
        val items: List<CatalogItemUi>,
        val query: String = "",
        val isLoadingMore: Boolean = false,
        val canLoadMore: Boolean = false,
        val pageError: VideoError? = null,
    ) : CatalogUiState

    data class Error(
        val error: VideoError,
    ) : CatalogUiState
}
