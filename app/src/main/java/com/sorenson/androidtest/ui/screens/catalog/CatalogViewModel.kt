package com.sorenson.androidtest.ui.screens.catalog

import androidx.lifecycle.ViewModel
import com.sorenson.androidtest.domain.repository.VideoRepository
import com.sorenson.androidtest.domain.usecase.BuildPlaybackOptions
import kotlinx.coroutines.flow.StateFlow

/**
 * State holder for the catalog screen.
 *
 * Depends only on the `domain` repository interface, so it is constructible in a plain JVM test with
 * a hand-written fake — no Koin, no Robolectric, no `Context`.
 *
 * @param debounceMillis how long typing settles before a search is issued. Injected so tests drive
 *   it with `runTest`'s virtual clock instead of sleeping.
 * @param pageSize sent explicitly on every request; the live API's own default differs per endpoint.
 */
class CatalogViewModel(
    private val repository: VideoRepository,
    private val buildPlaybackOptions: BuildPlaybackOptions = BuildPlaybackOptions(),
    private val debounceMillis: Long = DEFAULT_DEBOUNCE_MILLIS,
    private val pageSize: Int = DEFAULT_PAGE_SIZE,
) : ViewModel() {
    val uiState: StateFlow<CatalogUiState>
        get() = TODO("T4 — implemented in the /implement phase")

    /** Called on every keystroke; debounced internally. A blank term restores the popular catalog. */
    fun onQueryChange(rawQuery: String): Unit = TODO("T4 — implemented in the /implement phase")

    /** Re-runs the first page after a full-screen failure. */
    fun retry(): Unit = TODO("T4 — implemented in the /implement phase")

    /** Called when the list approaches its end. Must be safe to call repeatedly. */
    fun onLoadMore(): Unit = TODO("T4 — implemented in the /implement phase")

    /** Retries only the failed page, keeping the results already on screen. */
    fun retryPage(): Unit = TODO("T4 — implemented in the /implement phase")

    companion object {
        /** Long enough to collapse ordinary typing into one request, short enough not to feel laggy. */
        const val DEFAULT_DEBOUNCE_MILLIS = 300L
        const val DEFAULT_PAGE_SIZE = 20
    }
}
