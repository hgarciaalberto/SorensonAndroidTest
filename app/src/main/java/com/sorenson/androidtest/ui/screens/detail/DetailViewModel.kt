package com.sorenson.androidtest.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sorenson.androidtest.domain.model.Video
import com.sorenson.androidtest.domain.model.VideoDimensions
import com.sorenson.androidtest.domain.repository.VideoRepository
import com.sorenson.androidtest.domain.usecase.BuildPlaybackOptions
import com.sorenson.androidtest.domain.usecase.SelectInitialRendition
import com.sorenson.androidtest.domain.usecase.SelectPlaybackFile
import com.sorenson.androidtest.domain.usecase.VideoDecoderCapabilities
import com.sorenson.androidtest.domain.util.AppResult
import com.sorenson.androidtest.domain.util.DurationFormatter
import com.sorenson.androidtest.domain.util.VideoError
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * State holder for the detail screen.
 *
 * [videoId] arrives as a plain `Int` rather than through a `SavedStateHandle`: the destination reads
 * it with `toRoute<Route.VideoDetail>()` and the DI definition hands it over, which keeps this class
 * free of `SavedStateHandle`, `Bundle` and the navigation runtime, and therefore unit testable on
 * the JVM without Robolectric.
 */
class DetailViewModel(
    private val videoId: Long,
    private val repository: VideoRepository,
    private val selectPlaybackFile: SelectPlaybackFile,
    private val buildPlaybackOptions: BuildPlaybackOptions,
    private val selectInitialRendition: SelectInitialRendition,
    private val decoderCapabilities: VideoDecoderCapabilities,
) : ViewModel() {
    private val _uiState = MutableStateFlow<DetailUiState>(DetailUiState.Loading)
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    /** Re-requests the same [videoId] the screen was opened with. */
    fun retry() {
        load()
    }

    private fun load() {
        loadJob?.cancel()
        loadJob =
            viewModelScope.launch {
                _uiState.value = DetailUiState.Loading
                _uiState.value =
                    when (val result = repository.video(videoId)) {
                        is AppResult.Success -> result.data.toContentOrError()
                        is AppResult.Failure -> DetailUiState.Error(result.error)
                    }
            }
    }

    /**
     * A video with no playable rendition is an error, not a `Content` state with an empty URL:
     * binding a player to nothing would show a permanently black surface with no explanation.
     */
    private fun Video.toContentOrError(): DetailUiState {
        val renditions = buildPlaybackOptions(files)
        if (renditions.isEmpty()) return DetailUiState.Error(NoPlayableRendition)

        // Which rendition to *start* on: the spec 001 rule, narrowed by what this device's decoder
        // can actually handle. selectPlaybackFile is still the fallback inside that use case.
        val initial = selectInitialRendition(files, decoderCapabilities) ?: selectPlaybackFile(files)
        val initialIndex = renditions.indexOfFirst { it.id == initial?.id }.coerceAtLeast(0)

        return DetailUiState.Content(
            videoId = id,
            authorName = author.name,
            authorUrl = author.url,
            formattedDuration = DurationFormatter.format(durationSeconds),
            // Source resolution, deliberately independent of which file playback selected.
            resolution = "${width}x$height",
            aspectRatioLabel = VideoDimensions.ratioLabel(width, height),
            aspectRatio = VideoDimensions.aspectRatio(width, height),
            renditions = renditions,
            initialRenditionIndex = initialIndex,
        )
    }

    private companion object {
        /**
         * The sealed error model has no "nothing to play" member, so this reuses [VideoError.Unknown]
         * with an explicit description. Worth revisiting: a dedicated variant would let the UI say
         * "this video has no playable format" instead of a generic message.
         */
        val NoPlayableRendition = VideoError.Unknown("No playable mp4 rendition for this video")
    }
}
