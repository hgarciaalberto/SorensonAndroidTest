package com.sorenson.androidtest.ui.screens.catalog

import com.sorenson.androidtest.domain.util.VideoError

/**
 * One catalog row, already formatted for display.
 *
 * The duration arrives as `m:ss` rather than as an `Int`, so formatting is decided once in the
 * ViewModel and unit tested there instead of being re-derived inside a composable.
 */
data class CatalogItemUi(
    val id: Int,
    val thumbnailUrl: String,
    val authorName: String,
    val formattedDuration: String,
)

/**
 * The three states the catalog screen can be in. Mutually exclusive by construction: a `Loading`
 * state cannot carry stale content, and an `Error` state cannot carry a half-filled list.
 */
sealed interface CatalogUiState {
    data object Loading : CatalogUiState

    data class Content(
        val items: List<CatalogItemUi>,
    ) : CatalogUiState

    data class Error(
        val error: VideoError,
    ) : CatalogUiState
}
