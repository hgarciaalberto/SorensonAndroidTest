package com.sorenson.androidtest.ui.screens.detail

import com.sorenson.androidtest.domain.util.VideoError

/**
 * The three states the detail screen can be in.
 *
 * [Content.playbackUrl] is the ViewModel's entire contribution to playback: the composable owns the
 * ExoPlayer lifecycle, the ViewModel only says *what* to play. That is what keeps `androidx.media3`
 * out of the ViewModel and the ViewModel inside the JVM test suite.
 *
 * [Content.resolution] is the **source** resolution of the video (`"<width>x<height>"`), not that of
 * the selected file, so changing the playback quality cap never changes displayed metadata.
 */
sealed interface DetailUiState {
    data object Loading : DetailUiState

    data class Content(
        val videoId: Int,
        val authorName: String,
        val formattedDuration: String,
        val resolution: String,
        val playbackUrl: String,
    ) : DetailUiState

    data class Error(
        val error: VideoError,
    ) : DetailUiState
}
