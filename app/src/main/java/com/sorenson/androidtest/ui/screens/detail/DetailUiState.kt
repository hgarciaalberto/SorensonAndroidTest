package com.sorenson.androidtest.ui.screens.detail

import com.sorenson.androidtest.domain.model.VideoFile
import com.sorenson.androidtest.domain.util.VideoError

/**
 * The three states the detail screen can be in.
 *
 * [Content.renditions] and [Content.initialRenditionIndex] are the ViewModel's entire contribution
 * to playback: the composable owns the ExoPlayer lifecycle, the ViewModel only says *what may be
 * played and where to start*. That is what keeps `androidx.media3` out of the ViewModel and the
 * ViewModel inside the JVM test suite.
 *
 * [Content.resolution] is the **source** resolution (`"<width>x<height>"`), not that of the selected
 * file, so changing the playback quality cap never changes displayed metadata.
 */
sealed interface DetailUiState {
    data object Loading : DetailUiState

    data class Content(
        val videoId: Long,
        val authorName: String,
        val authorUrl: String,
        val formattedDuration: String,
        val resolution: String,
        val aspectRatioLabel: String,
        val aspectRatio: Float,
        val renditions: List<VideoFile>,
        val initialRenditionIndex: Int,
    ) : DetailUiState {
        /** The rendition playback starts on; also the one described in the metadata list. */
        val initialRendition: VideoFile? get() = renditions.getOrNull(initialRenditionIndex)

        /** Kept so spec 001's AC-07 contract ("the url of the file the selector returned") still holds. */
        val playbackUrl: String get() = initialRendition?.link.orEmpty()
    }

    data class Error(
        val error: VideoError,
    ) : DetailUiState
}
