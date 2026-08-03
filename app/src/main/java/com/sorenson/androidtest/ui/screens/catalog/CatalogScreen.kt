package com.sorenson.androidtest.ui.screens.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sorenson.androidtest.R
import com.sorenson.androidtest.domain.util.VideoError
import com.sorenson.androidtest.ui.components.EmptyState
import com.sorenson.androidtest.ui.components.ErrorState
import com.sorenson.androidtest.ui.components.LoadingState
import com.sorenson.androidtest.ui.components.SearchField
import com.sorenson.androidtest.ui.components.VideoRow
import com.sorenson.androidtest.ui.theme.Dimens
import com.sorenson.androidtest.ui.theme.SorensonTheme
import com.sorenson.androidtest.ui.videoErrorMessage
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.koin.androidx.compose.koinViewModel

/**
 * Stateful catalog entry point: collects the ViewModel and delegates rendering to [CatalogContent].
 */
@Composable
fun CatalogScreen(
    onVideoClick: (videoId: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CatalogViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val queryText by viewModel.queryText.collectAsStateWithLifecycle()
    CatalogContent(
        state = state,
        queryText = queryText,
        onVideoClick = onVideoClick,
        onRetry = viewModel::retry,
        onQueryChange = viewModel::onQueryChange,
        onLoadMore = viewModel::onLoadMore,
        onRetryPage = viewModel::retryPage,
        modifier = modifier,
    )
}

/** Stateless catalog UI: everything it renders arrives as [state], everything it does leaves as a lambda. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogContent(
    state: CatalogUiState,
    queryText: String,
    onVideoClick: (videoId: Long) -> Unit,
    onRetry: () -> Unit,
    onQueryChange: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRetryPage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.catalog_title)) }) },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
        ) {
            SearchField(
                query = queryText,
                onQueryChange = onQueryChange,
                modifier =
                    Modifier.padding(
                        horizontal = Dimens.ScreenMargin,
                        vertical = Dimens.InnerSpacing,
                    ),
            )

            when (state) {
                CatalogUiState.Loading -> LoadingState()

                is CatalogUiState.Error -> ErrorState(error = state.error, onRetry = onRetry)

                is CatalogUiState.Content ->
                    if (state.items.isEmpty()) {
                        EmptyState()
                    } else {
                        CatalogList(
                            state = state,
                            onVideoClick = onVideoClick,
                            onLoadMore = onLoadMore,
                            onRetryPage = onRetryPage,
                        )
                    }
            }
        }
    }
}

@Composable
private fun CatalogList(
    state: CatalogUiState.Content,
    onVideoClick: (videoId: Long) -> Unit,
    onLoadMore: () -> Unit,
    onRetryPage: () -> Unit,
) {
    val listState = rememberLazyListState()

    // Fire before the true end so the next page is usually in flight by the time the user gets
    // there. onLoadMore is idempotent while a request is running, so over-firing is harmless.
    LaunchedEffect(listState, state.canLoadMore) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: 0
        }.distinctUntilChanged()
            .filter { lastVisible -> state.canLoadMore && lastVisible >= state.items.size - LOAD_MORE_THRESHOLD }
            .collect { onLoadMore() }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = Dimens.ScreenMargin,
                end = Dimens.ScreenMargin,
                bottom = Dimens.ScreenMargin,
            ),
        verticalArrangement = Arrangement.spacedBy(Dimens.ItemSpacing),
    ) {
        items(state.items, key = { it.id }) { item ->
            VideoRow(item = item, onClick = { onVideoClick(item.id) })
        }

        if (state.isLoadingMore) {
            item(key = "loading-more") { LoadingMoreFooter() }
        }

        state.pageError?.let { error ->
            item(key = "page-error") { PageErrorFooter(error = error, onRetry = onRetryPage) }
        }
    }
}

@Composable
private fun LoadingMoreFooter() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(Dimens.ScreenMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
    }
}

/**
 * Inline failure for one page. Deliberately a footer rather than a full-screen error: losing a
 * screen of results because page 4 timed out would be a regression.
 */
@Composable
private fun PageErrorFooter(
    error: VideoError,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(Dimens.ScreenMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.InnerSpacing),
    ) {
        Text(
            text = stringResource(videoErrorMessage(error)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

private const val LOAD_MORE_THRESHOLD = 4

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

@Composable
private fun PreviewCatalog(state: CatalogUiState) {
    SorensonTheme {
        CatalogContent(
            state = state,
            queryText = (state as? CatalogUiState.Content)?.query.orEmpty(),
            onVideoClick = {},
            onRetry = {},
            onQueryChange = {},
            onLoadMore = {},
            onRetryPage = {},
        )
    }
}

@Preview(name = "Catalog — content", showBackground = true)
@Composable
private fun PreviewCatalogContent() {
    PreviewCatalog(CatalogUiState.Content(previewItems))
}

@Preview(name = "Catalog — searching", showBackground = true)
@Composable
private fun PreviewCatalogSearching() {
    PreviewCatalog(CatalogUiState.Content(previewItems, query = "nature"))
}

@Preview(name = "Catalog — loading more", showBackground = true)
@Composable
private fun PreviewCatalogLoadingMore() {
    PreviewCatalog(CatalogUiState.Content(previewItems, isLoadingMore = true, canLoadMore = true))
}

@Preview(name = "Catalog — page error", showBackground = true)
@Composable
private fun PreviewCatalogPageError() {
    PreviewCatalog(CatalogUiState.Content(previewItems, pageError = VideoError.Timeout, canLoadMore = true))
}

@Preview(name = "Catalog — loading", showBackground = true)
@Composable
private fun PreviewCatalogLoading() {
    PreviewCatalog(CatalogUiState.Loading)
}

@Preview(name = "Catalog — error", showBackground = true)
@Composable
private fun PreviewCatalogError() {
    PreviewCatalog(CatalogUiState.Error(VideoError.NoInternet))
}

@Preview(name = "Catalog — no results", showBackground = true)
@Composable
private fun PreviewCatalogEmpty() {
    PreviewCatalog(CatalogUiState.Content(emptyList(), query = "zzzzzzzz"))
}
