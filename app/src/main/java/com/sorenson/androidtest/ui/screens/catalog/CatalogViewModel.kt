package com.sorenson.androidtest.ui.screens.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sorenson.androidtest.domain.model.Video
import com.sorenson.androidtest.domain.model.VideoDimensions
import com.sorenson.androidtest.domain.model.VideoFile
import com.sorenson.androidtest.domain.repository.VideoRepository
import com.sorenson.androidtest.domain.usecase.BuildPlaybackOptions
import com.sorenson.androidtest.domain.util.AppResult
import com.sorenson.androidtest.domain.util.DurationFormatter
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * State holder for the catalog screen.
 *
 * Depends only on the `domain` repository interface, so it is constructible in a plain JVM test with
 * a hand-written fake — no Koin, no Robolectric, no `Context`.
 */
class CatalogViewModel(
    private val repository: VideoRepository,
    private val buildPlaybackOptions: BuildPlaybackOptions = BuildPlaybackOptions(),
) : ViewModel() {
    private val _uiState = MutableStateFlow<CatalogUiState>(CatalogUiState.Loading)
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    /** Re-runs the request after a failure. */
    fun retry() {
        load()
    }

    private fun load() {
        // Cancelling first means a rapid double retry cannot land two responses out of order.
        loadJob?.cancel()
        loadJob =
            viewModelScope.launch {
                _uiState.value = CatalogUiState.Loading
                _uiState.value =
                    when (val result = repository.popularVideos()) {
                        is AppResult.Success ->
                            CatalogUiState.Content(
                                result.data.map { video -> video.toUiItem(buildPlaybackOptions(video.files)) },
                            )
                        is AppResult.Failure -> CatalogUiState.Error(result.error)
                    }
            }
    }
}

/**
 * Formats a domain video for the row.
 *
 * Formatting happens here rather than inside the composable so it is decided once and covered by a
 * plain JVM test, instead of being re-derived at every recomposition.
 */
private fun Video.toUiItem(playableRenditions: List<VideoFile>): CatalogItemUi =
    CatalogItemUi(
        id = id,
        thumbnailUrl = thumbnailUrl,
        authorName = author.name,
        formattedDuration = DurationFormatter.format(durationSeconds),
        resolutionLabel = "${width}x$height",
        bestQualityLabel =
            playableRenditions
                .firstOrNull()
                ?.quality
                ?.name
                .orEmpty(),
        aspectRatioLabel = VideoDimensions.ratioLabel(width, height),
        renditionCount = playableRenditions.size,
    )
