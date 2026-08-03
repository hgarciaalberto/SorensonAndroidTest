package com.sorenson.androidtest.ui.screens.catalog

import androidx.lifecycle.ViewModel
import com.sorenson.androidtest.domain.repository.VideoRepository
import kotlinx.coroutines.flow.StateFlow

/**
 * State holder for the catalog screen.
 *
 * Depends only on the `domain` repository interface, so it is constructible in a plain JVM test with
 * a hand-written fake — no Koin, no Robolectric, no `Context`.
 */
class CatalogViewModel(
    private val repository: VideoRepository,
) : ViewModel() {
    val uiState: StateFlow<CatalogUiState>
        get() = TODO("T8 — implemented in the /implement phase")

    /** Re-runs the request after a failure. */
    fun retry(): Unit = TODO("T8 — implemented in the /implement phase")
}
