package com.sorenson.androidtest.ui.screens.detail

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sorenson.androidtest.R
import com.sorenson.androidtest.domain.model.VideoQuality
import com.sorenson.androidtest.domain.util.VideoError
import com.sorenson.androidtest.testingpreview.PreviewVideoFiles
import com.sorenson.androidtest.ui.components.ErrorState
import com.sorenson.androidtest.ui.components.LoadingState
import com.sorenson.androidtest.ui.player.VideoPlayer
import com.sorenson.androidtest.ui.theme.Dimens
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
    videoId: Long,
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

/**
 * Stateless detail UI.
 *
 * Portrait puts the player on top and every known field below it. Landscape hands the whole window
 * to the player and drops the chrome, which is what a full-screen video is for.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoDetailContent(
    state: DetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    isLandscape: Boolean = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE,
) {
    if (isLandscape && state is DetailUiState.Content) {
        // Immersive: no app bar, no metadata, the player owns the window.
        Box(modifier = modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            VideoPlayer(
                renditions = state.renditions,
                initialIndex = state.initialRenditionIndex,
                declaredAspectRatio = state.aspectRatio,
                fillAvailableSpace = true,
            )
        }
        return
    }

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
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SectionSpacing),
                ) {
                    VideoPlayer(
                        renditions = state.renditions,
                        initialIndex = state.initialRenditionIndex,
                        declaredAspectRatio = state.aspectRatio,
                        modifier = Modifier.fillMaxWidth().height(playerHeight(state.aspectRatio)),
                    )
                    MetadataList(
                        state = state,
                        modifier =
                            Modifier.padding(
                                horizontal = Dimens.ScreenMargin,
                                vertical = Dimens.InnerSpacing,
                            ),
                    )
                }
        }
    }
}

/**
 * Height the player gets in portrait: the video's natural height for this screen width, capped so
 * the metadata below it is never pushed off-screen.
 *
 * Without the cap, a 9:16 clip on a 1080-wide screen wants roughly 1920dp of height and every field
 * ends up below the fold — the failure the instrumented test surfaced. The video is letterboxed
 * inside the capped box, so it is bounded but never distorted.
 */
@Composable
private fun playerHeight(aspectRatio: Float): Dp {
    val configuration = LocalConfiguration.current
    val naturalHeight = (configuration.screenWidthDp / aspectRatio.coerceAtLeast(MIN_RATIO)).dp
    val maxHeight = (configuration.screenHeightDp * MAX_PLAYER_HEIGHT_FRACTION).dp
    return minOf(naturalHeight, maxHeight)
}

private const val MAX_PLAYER_HEIGHT_FRACTION = 0.55f
private const val MIN_RATIO = 0.1f

/** Everything the app knows about the video, per AC-15. */
@Composable
private fun MetadataList(
    state: DetailUiState.Content,
    modifier: Modifier = Modifier,
) {
    val rendition = state.initialRendition

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.InnerSpacing)) {
        SectionHeader(stringResource(R.string.detail_section_video))
        MetadataRow(stringResource(R.string.detail_author), state.authorName)
        if (state.authorUrl.isNotBlank()) {
            MetadataRow(stringResource(R.string.detail_author_url), state.authorUrl)
        }
        MetadataRow(stringResource(R.string.detail_duration), state.formattedDuration)
        MetadataRow(stringResource(R.string.detail_resolution), state.resolution)
        MetadataRow(stringResource(R.string.detail_aspect_ratio), state.aspectRatioLabel)
        MetadataRow(stringResource(R.string.detail_video_id), state.videoId.toString())

        SectionHeader(stringResource(R.string.detail_section_playback))
        MetadataRow(
            label = stringResource(R.string.detail_renditions),
            value = state.renditions.size.toString(),
        )
        if (rendition != null) {
            MetadataRow(stringResource(R.string.detail_current_quality), rendition.qualityLabel)
            MetadataRow(stringResource(R.string.detail_current_resolution), rendition.resolutionLabel)
            // fps and size are omitted rather than shown as a placeholder when the API did not send
            // them, per AC-15.
            rendition.fps?.let { MetadataRow(stringResource(R.string.detail_fps), formatFps(it)) }
            rendition.sizeBytes?.let { MetadataRow(stringResource(R.string.detail_file_size), formatSize(it)) }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = Dimens.InnerSpacing),
    )
}

@Composable
private fun MetadataRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.ScreenMargin),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.4f),
        )
    }
    HorizontalDivider()
}

private fun formatFps(fps: Double): String = if (fps % 1.0 == 0.0) "${fps.toInt()} fps" else "$fps fps"

private fun formatSize(bytes: Long): String {
    val mb = bytes / 1_048_576.0
    return if (mb >= 1) "%.1f MB".format(mb) else "%.0f KB".format(bytes / 1024.0)
}

private val previewContent =
    DetailUiState.Content(
        videoId = 6963395,
        authorName = "Cup of  Couple",
        authorUrl = "https://www.pexels.com/@cup-of-couple",
        formattedDuration = "0:07",
        resolution = "1080x1920",
        aspectRatioLabel = "9:16",
        aspectRatio = 1080f / 1920f,
        renditions = PreviewVideoFiles.eucalyptus,
        initialRenditionIndex = 0,
    )

@Preview(name = "Detail — content", showBackground = true, heightDp = 900)
@Composable
private fun PreviewVideoDetailContent() {
    SorensonTheme {
        VideoDetailContent(state = previewContent, onBack = {}, onRetry = {}, isLandscape = false)
    }
}

@Preview(name = "Detail — loading", showBackground = true)
@Composable
private fun PreviewVideoDetailLoading() {
    SorensonTheme {
        VideoDetailContent(state = DetailUiState.Loading, onBack = {}, onRetry = {}, isLandscape = false)
    }
}

@Preview(name = "Detail — error", showBackground = true)
@Composable
private fun PreviewVideoDetailError() {
    SorensonTheme {
        VideoDetailContent(
            state = DetailUiState.Error(VideoError.NotFound),
            onBack = {},
            onRetry = {},
            isLandscape = false,
        )
    }
}

@Preview(name = "Detail — landscape", showBackground = true, widthDp = 800, heightDp = 400)
@Composable
private fun PreviewVideoDetailLandscape() {
    SorensonTheme {
        VideoDetailContent(state = previewContent, onBack = {}, onRetry = {}, isLandscape = true)
    }
}

@Preview(name = "Detail — no fps or size reported", showBackground = true, heightDp = 900)
@Composable
private fun PreviewVideoDetailWithoutOptionalFields() {
    SorensonTheme {
        VideoDetailContent(
            state =
                previewContent.copy(
                    renditions =
                        listOf(
                            PreviewVideoFiles.eucalyptus.first().copy(
                                quality = VideoQuality.HD,
                                fps = null,
                                sizeBytes = null,
                            ),
                        ),
                ),
            onBack = {},
            onRetry = {},
            isLandscape = false,
        )
    }
}
