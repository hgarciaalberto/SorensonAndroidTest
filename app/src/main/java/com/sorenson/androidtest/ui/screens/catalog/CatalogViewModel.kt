package com.sorenson.androidtest.ui.screens.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sorenson.androidtest.domain.model.CatalogQuery
import com.sorenson.androidtest.domain.model.Video
import com.sorenson.androidtest.domain.model.VideoDimensions
import com.sorenson.androidtest.domain.model.VideoFile
import com.sorenson.androidtest.domain.model.VideoPage
import com.sorenson.androidtest.domain.repository.VideoRepository
import com.sorenson.androidtest.domain.usecase.BuildPlaybackOptions
import com.sorenson.androidtest.domain.util.AppResult
import com.sorenson.androidtest.domain.util.DurationFormatter
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * State holder for the catalog screen.
 *
 * Depends only on the `domain` repository interface, so it is constructible in a plain JVM test with
 * a hand-written fake — no Koin, no Robolectric, no `Context`.
 *
 * Paging is hand-rolled rather than delegated to Paging 3. `PagingData` is a flow of opaque
 * differ-driven updates that is awkward to assert on, which would push this feature's coverage into
 * instrumented tests and break the property the whole test strategy rests on; and `RemoteMediator`
 * earns its keep when a local database is the source of truth, which there is none of here. The
 * trade-off is real — Paging 3 would give placeholders and automatic retry for free — but at this
 * scope those go unused.
 *
 * @param debounceMillis how long typing settles before a search is issued. Injected so tests drive
 *   it with `runTest`'s virtual clock instead of sleeping.
 * @param pageSize sent explicitly on every request; the live API's own default differs per endpoint.
 */
@OptIn(FlowPreview::class)
class CatalogViewModel(
    private val repository: VideoRepository,
    private val buildPlaybackOptions: BuildPlaybackOptions = BuildPlaybackOptions(),
    private val debounceMillis: Long = DEFAULT_DEBOUNCE_MILLIS,
    private val pageSize: Int = DEFAULT_PAGE_SIZE,
) : ViewModel() {
    private val _uiState = MutableStateFlow<CatalogUiState>(CatalogUiState.Loading)
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    private val rawQuery = MutableStateFlow("")

    /**
     * What the user has typed, updated synchronously on every keystroke.
     *
     * Deliberately separate from [CatalogUiState.Content.query], which describes *the query the
     * results on screen belong to* and therefore only changes once a request completes. Binding the
     * text field to that one made the field overwrite itself mid-typing: each keystroke re-rendered
     * with the previous, still-loading query, so typing "ocean" issued a search for "o" and then
     * reverted to the popular catalog.
     */
    val queryText: StateFlow<String> = rawQuery.asStateFlow()

    /** Accumulated results for the current query, in arrival order. */
    private val loaded = mutableListOf<Video>()
    private val loadedIds = mutableSetOf<Long>()

    private var query: CatalogQuery = CatalogQuery.Popular
    private var lastLoadedPage = 0
    private var totalResults = 0
    private var canLoadMore = false

    /** The single in-flight request. Non-null means a load is running (AC-09). */
    private var loadJob: Job? = null

    init {
        rawQuery
            .debounce(debounceMillis)
            .distinctUntilChanged()
            .onEach { term -> applyQuery(CatalogQuery.from(term)) }
            .launchIn(viewModelScope)
    }

    /** Called on every keystroke; debounced internally. A blank term restores the popular catalog. */
    fun onQueryChange(rawQuery: String) {
        this.rawQuery.value = rawQuery
    }

    /** Re-runs the first page after a full-screen failure. */
    fun retry() {
        loadFirstPage()
    }

    /**
     * Called when the list approaches its end. Safe to call repeatedly: while a request is in flight
     * or there is nothing left to fetch, it does nothing (AC-07, AC-09).
     */
    fun onLoadMore() {
        if (!canLoadMore || loadJob?.isActive == true) return
        loadPage(lastLoadedPage + 1, append = true)
    }

    /** Retries only the failed page, keeping the results already on screen. */
    fun retryPage() {
        if (loadJob?.isActive == true) return
        updateContent(pageError = null)
        loadPage(lastLoadedPage + 1, append = true)
    }

    private fun applyQuery(newQuery: CatalogQuery) {
        query = newQuery
        loadFirstPage()
    }

    /** Resets pagination: a new query discards everything accumulated for the old one (AC-14). */
    private fun loadFirstPage() {
        loaded.clear()
        loadedIds.clear()
        lastLoadedPage = 0
        totalResults = 0
        canLoadMore = false
        loadPage(1, append = false)
    }

    private fun loadPage(
        page: Int,
        append: Boolean,
    ) {
        loadJob?.cancel()
        loadJob =
            viewModelScope.launch {
                if (append) {
                    updateContent(isLoadingMore = true, pageError = null)
                } else {
                    _uiState.value = CatalogUiState.Loading
                }

                when (val result = fetch(page)) {
                    is AppResult.Success -> onPageLoaded(result.data, append)
                    is AppResult.Failure ->
                        if (append) {
                            // A failing page must never blow away results already on screen: the
                            // failure is reported inline so the user keeps what they had (AC-10).
                            updateContent(isLoadingMore = false, pageError = result.error)
                        } else {
                            _uiState.value = CatalogUiState.Error(result.error)
                        }
                }
            }
    }

    private suspend fun fetch(page: Int): AppResult<VideoPage> =
        when (val current = query) {
            is CatalogQuery.Popular -> repository.popularVideos(page = page, perPage = pageSize)
            is CatalogQuery.Search -> repository.searchVideos(query = current.term, page = page, perPage = pageSize)
        }

    private fun onPageLoaded(
        page: VideoPage,
        append: Boolean,
    ) {
        if (!append) {
            loaded.clear()
            loadedIds.clear()
        }
        // Deduplicate by id: the API can repeat a video across pages, and a LazyColumn with a
        // duplicate key crashes at runtime (AC-13). First occurrence wins, so positions are stable.
        page.videos.forEach { video -> if (loadedIds.add(video.id)) loaded += video }

        lastLoadedPage = page.page
        totalResults = page.totalResults
        canLoadMore = page.hasMoreAfter(loaded.size)

        updateContent(isLoadingMore = false, pageError = null)
    }

    private fun updateContent(
        isLoadingMore: Boolean? = null,
        pageError: com.sorenson.androidtest.domain.util.VideoError? = null,
    ) {
        val previous = _uiState.value as? CatalogUiState.Content
        _uiState.value =
            CatalogUiState.Content(
                items = loaded.map { video -> video.toUiItem(buildPlaybackOptions(video.files)) },
                query = (query as? CatalogQuery.Search)?.term.orEmpty(),
                isLoadingMore = isLoadingMore ?: previous?.isLoadingMore ?: false,
                canLoadMore = canLoadMore,
                pageError = pageError,
            )
    }

    companion object {
        /** Long enough to collapse ordinary typing into one request, short enough not to feel laggy. */
        const val DEFAULT_DEBOUNCE_MILLIS = 300L
        const val DEFAULT_PAGE_SIZE = 20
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
        bestQualityLabel = playableRenditions.firstOrNull()?.qualityLabel.orEmpty(),
        aspectRatioLabel = VideoDimensions.ratioLabel(width, height),
        renditionCount = playableRenditions.size,
    )
