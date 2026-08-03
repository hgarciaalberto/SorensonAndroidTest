package com.sorenson.androidtest.ui.screens.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sorenson.androidtest.R
import com.sorenson.androidtest.domain.util.VideoError
import com.sorenson.androidtest.ui.components.EmptyState
import com.sorenson.androidtest.ui.components.ErrorState
import com.sorenson.androidtest.ui.components.LoadingState
import com.sorenson.androidtest.ui.components.VideoRow
import com.sorenson.androidtest.ui.theme.Dimens
import com.sorenson.androidtest.ui.theme.SorensonTheme
import org.koin.androidx.compose.koinViewModel

/**
 * Stateful catalog entry point: collects the ViewModel and delegates rendering to [CatalogContent].
 */
@Composable
fun CatalogScreen(
    onVideoClick: (videoId: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CatalogViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CatalogContent(
        state = state,
        onVideoClick = onVideoClick,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

/** Stateless catalog UI: everything it renders arrives as [state], everything it does leaves as a lambda. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogContent(
    state: CatalogUiState,
    onVideoClick: (videoId: Int) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.catalog_title)) }) },
    ) { innerPadding ->
        when (state) {
            CatalogUiState.Loading -> LoadingState(Modifier.padding(innerPadding))

            is CatalogUiState.Error ->
                ErrorState(
                    error = state.error,
                    onRetry = onRetry,
                    modifier = Modifier.padding(innerPadding),
                )

            is CatalogUiState.Content ->
                if (state.items.isEmpty()) {
                    EmptyState(Modifier.padding(innerPadding))
                } else {
                    LazyColumn(
                        // consumeWindowInsets + contentPadding is the pattern the Google
                        // edge-to-edge skill prescribes: the Scaffold insets are applied exactly
                        // once, so padding is never doubled, and the list still scrolls under the
                        // system bars instead of stopping short of them.
                        modifier = Modifier.fillMaxSize().consumeWindowInsets(innerPadding),
                        contentPadding =
                            PaddingValues(
                                start = Dimens.ScreenMargin,
                                end = Dimens.ScreenMargin,
                                top = innerPadding.calculateTopPadding() + Dimens.ScreenMargin,
                                bottom = innerPadding.calculateBottomPadding() + Dimens.ScreenMargin,
                            ),
                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
                    ) {
                        items(state.items, key = { it.id }) { item ->
                            VideoRow(item = item, onClick = { onVideoClick(item.id) })
                        }
                    }
                }
        }
    }
}

private val previewItems =
    listOf(
        CatalogItemUi(
            id = 6963395,
            thumbnailUrl = "https://images.pexels.com/videos/6963395/thumbnail.jpeg",
            authorName = "Cup of  Couple",
            formattedDuration = "0:07",
            resolutionLabel = "1080x1920",
            bestQualityLabel = "HD",
            aspectRatioLabel = "9:16",
            renditionCount = 5,
        ),
        CatalogItemUi(
            id = 5386411,
            thumbnailUrl = "https://images.pexels.com/videos/5386411/thumbnail.jpeg",
            authorName = "cottonbro studio",
            formattedDuration = "1:35",
            resolutionLabel = "2160x4096",
            bestQualityLabel = "UHD",
            aspectRatioLabel = "135:256",
            renditionCount = 7,
        ),
    )

@Preview(name = "Catalog — content", showBackground = true)
@Composable
private fun PreviewCatalogContent() {
    SorensonTheme {
        CatalogContent(state = CatalogUiState.Content(previewItems), onVideoClick = {}, onRetry = {})
    }
}

@Preview(name = "Catalog — loading", showBackground = true)
@Composable
private fun PreviewCatalogLoading() {
    SorensonTheme { CatalogContent(state = CatalogUiState.Loading, onVideoClick = {}, onRetry = {}) }
}

@Preview(name = "Catalog — error", showBackground = true)
@Composable
private fun PreviewCatalogError() {
    SorensonTheme {
        CatalogContent(state = CatalogUiState.Error(VideoError.NoInternet), onVideoClick = {}, onRetry = {})
    }
}

@Preview(name = "Catalog — empty", showBackground = true)
@Composable
private fun PreviewCatalogEmpty() {
    SorensonTheme {
        CatalogContent(state = CatalogUiState.Content(emptyList()), onVideoClick = {}, onRetry = {})
    }
}
