package com.sorenson.androidtest.ui.screens.detail

import androidx.lifecycle.ViewModel
import com.sorenson.androidtest.domain.repository.VideoRepository
import com.sorenson.androidtest.domain.usecase.SelectPlaybackFile
import kotlinx.coroutines.flow.StateFlow

/**
 * State holder for the detail screen.
 *
 * [videoId] arrives as a plain `Int` rather than through a `SavedStateHandle`: the destination reads
 * it with `toRoute<Route.VideoDetail>()` and the DI definition hands it over, which keeps this class
 * free of `SavedStateHandle`, `Bundle` and the navigation runtime, and therefore unit testable on
 * the JVM without Robolectric.
 */
class DetailViewModel(
    private val videoId: Int,
    private val repository: VideoRepository,
    private val selectPlaybackFile: SelectPlaybackFile,
) : ViewModel() {
    val uiState: StateFlow<DetailUiState>
        get() = TODO("T9 — implemented in the /implement phase")

    /** Re-requests the same [videoId] the screen was opened with. */
    fun retry(): Unit = TODO("T9 — implemented in the /implement phase")
}
