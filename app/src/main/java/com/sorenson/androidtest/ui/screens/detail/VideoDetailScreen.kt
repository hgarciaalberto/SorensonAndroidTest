package com.sorenson.androidtest.ui.screens.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sorenson.androidtest.R
import com.sorenson.androidtest.domain.util.VideoError
import com.sorenson.androidtest.ui.components.ErrorState
import com.sorenson.androidtest.ui.components.LoadingState
import com.sorenson.androidtest.ui.player.VideoPlayer
import com.sorenson.androidtest.ui.theme.SorensonTheme
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Stateful detail entry point.
 *
 * The `videoId` is handed to the ViewModel through Koin's `parametersOf`, so the ViewModel never
 * touches `SavedStateHandle` or the navigation runtime.
 */
@Composable
fun VideoDetailScreen(
    videoId: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DetailViewModel = koinViewModel { parametersOf(videoId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    VideoDetailContent(
        state = state,
        onBack = onBack,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

/** Stateless detail UI. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoDetailContent(
    state: DetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.video_detail_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        when (state) {
            DetailUiState.Loading -> LoadingState(Modifier.padding(innerPadding))

            is DetailUiState.Error ->
                ErrorState(
                    error = state.error,
                    onRetry = onRetry,
                    modifier = Modifier.padding(innerPadding),
                )

            is DetailUiState.Content ->
                Column(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    VideoPlayer(
                        url = state.playbackUrl,
                        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                    )
                    MetadataList(state = state, modifier = Modifier.padding(horizontal = 16.dp))
                }
        }
    }
}

@Composable
private fun MetadataList(
    state: DetailUiState.Content,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MetadataRow(label = stringResource(R.string.detail_author), value = state.authorName)
        HorizontalDivider()
        MetadataRow(label = stringResource(R.string.detail_duration), value = state.formattedDuration)
        HorizontalDivider()
        MetadataRow(label = stringResource(R.string.detail_resolution), value = state.resolution)
    }
}

@Composable
private fun MetadataRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.titleMedium)
    }
}

private val previewContent =
    DetailUiState.Content(
        videoId = 6963395,
        authorName = "Cup of  Couple",
        formattedDuration = "0:07",
        resolution = "1080x1920",
        playbackUrl = "https://videos.pexels.com/video-files/6963395/6963395-hd_1080_1920_25fps.mp4",
    )

@Preview(name = "Detail — content", showBackground = true)
@Composable
private fun PreviewVideoDetailContent() {
    SorensonTheme { VideoDetailContent(state = previewContent, onBack = {}, onRetry = {}) }
}

@Preview(name = "Detail — loading", showBackground = true)
@Composable
private fun PreviewVideoDetailLoading() {
    SorensonTheme { VideoDetailContent(state = DetailUiState.Loading, onBack = {}, onRetry = {}) }
}

@Preview(name = "Detail — error", showBackground = true)
@Composable
private fun PreviewVideoDetailError() {
    SorensonTheme {
        VideoDetailContent(state = DetailUiState.Error(VideoError.NotFound), onBack = {}, onRetry = {})
    }
}
