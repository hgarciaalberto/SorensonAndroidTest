# Spec 002: Catalog Search and Pagination

> Branch: `feature/002-search-and-pagination` (base: **`feature/001-video-catalog`**, which is itself
> based on `practice/video-catalog` — never `develop`, see `CLAUDE.md` §9) · Project:
> `SorensonAndroidTest` · Status: draft
> The spec is the anti-drift mechanism: it must be self-sufficient (re-readable at the start of every phase).

---

## Context and goal

`docs/android-live-exercise.md` lists two stretch goals under *"If you finish early"*: **text search
over the catalog**, and **loading more results as the user scrolls**. Spec 001 delivered the core —
catalog, detail, in-app playback, loading/error/retry — and deliberately deferred both.

This spec covers exactly those two, and nothing else. Keeping them separate is the point: spec 001
is a defensible, finished deliverable on its own, and this builds on it without putting it at risk.

---

## Scope

### In

- **Text search** over `/v1/videos/search`, driven by a query the user types.
- **Debounce** so a five-character word issues one request, not five.
- **Empty query falls back to the popular catalog**, so clearing the field restores the initial list
  rather than showing an empty screen.
- **Pagination** — the next page loads as the user approaches the end of the list, for both the
  popular catalog and search results.
- **End-of-list detection** using `total_results`, so the app stops asking for pages that do not
  exist.
- **A paging failure must not destroy the list already on screen.** It shows an inline, retryable
  footer instead.
- **De-duplication by video id** across pages.
- **A search with no results** is an empty state, not an error.

### Out

- Search history, suggestions, autocomplete, voice input.
- Filters (orientation, size, colour, locale) — the Pexels API supports them; the brief does not ask.
- Offline caching of pages, pull-to-refresh.
- `androidx.paging` (Paging 3) — see "Decisions taken up front".
- Anything already delivered by spec 001.

---

## Reusable knowledge

### Reused as-is from spec 001

| Asset | Why it carries over unchanged |
|---|---|
| `VideoError` / `AppResult` sealed model | Search and paging fail in exactly the same ways. **No new error variant is required**: a missing query already maps to `BadRequest(code)`, and rate limiting is more likely here because typing generates more requests. |
| `PexelsErrorMapper` | Same mapping table; `/videos/search` returns the same error bodies. |
| `VideoDto` / `PexelsPageDto` | **The search endpoint returns the identical paginated wrapper** as `popular`. No new DTO. |
| `toDomain()` mappers | Unchanged. |
| `CatalogItemUi`, `VideoRow`, `ErrorState`, `LoadingState`, `EmptyState` | The row and the shared state composables are reused as they are. |
| `DurationFormatter`, `SelectPlaybackFile` | Untouched; detail behaviour does not change. |

Confirmation that this is real reuse and not wishful thinking: `PexelsPageDto` already models
`page`, `perPage`, `totalResults` and `nextPage`, none of which spec 001 used. They were modelled
because the live payload carries them, and this spec is where they earn their place.

### Adapted

- `VideoRepository` grows a paged signature. Spec 001's `popularVideos()` took no arguments because
  it loaded exactly one page; that shape does not survive here and is replaced.
- `CatalogUiState.Content` grows the paging fields, and the ViewModel gains a query.

---

## Verified API facts (probed against the live API — do not re-derive)

1. **Search endpoint:** `GET /v1/videos/search?query=<q>&page=<n>&per_page=<m>`, same
   `Authorization` header, and it returns **the same wrapper shape** as `popular`.
2. **`per_page` is not optional in practice.** Omitting it on `search` yields **15** results per
   page, while `popular` yields 20. Always send it explicitly, or page sizes differ per endpoint and
   the offset arithmetic drifts.
3. **`next_page` is malformed** — it comes back with a duplicated `/v1/v1/` segment
   (`https://api.pexels.com/v1/v1/videos/popular?page=2&per_page=2`, observed live). **Never follow
   it.** Paginate by incrementing the `page` parameter.
4. **`total_results` is the ONLY reliable end-of-list signal** (8000 on `popular`, 3057 on the search
   probed below). Stop when `page * per_page >= total_results`, or when a page returns **zero**
   items.

5. **⚠️ A short page does NOT mean the end of the list.** Probed live with
   `query=qwertyuiopasdfghjklzxcvbnm123456&per_page=20`:

   | page | items returned | total_results |
   |---|---|---|
   | 1 | **19** | 3057 |
   | 2 | 20 | 3057 |
   | 3 | 20 | 3057 |

   Page 1 came back one short while thousands of results remained. The API evidently drops an entry
   after slicing the page. **The obvious rule — "fewer items than `per_page` means we are done" —
   silently truncates the whole feature to a single page for such a query.** `popular` did not show
   this in the same probe, which is exactly what makes it a trap: it looks correct in casual testing
   and fails on specific searches.

6. **The search endpoint appears never to return an empty result set.** `zzzzqqqxxyy`, `%%%%`,
   `xyzzyplughquux` and a 32-character keyboard mash each returned ~20 videos with
   `total_results` in the 2900–3300 range — Pexels falls back to a fuzzy/default result set rather
   than matching nothing. The empty state is therefore **defensive**: still specified and still unit
   tested against a fake, but not reachable through the live API. Do not spend live-session time
   hunting for a query that produces it.
7. **A missing `query` parameter returns HTTP 400** `{"status":400,"code":"No query param given"}`,
   already mapped to `VideoError.BadRequest`. The UI must never issue that request in the first
   place; a blank query falls back to `popular`.
8. **`next_page` is malformed on the search endpoint too** —
   `https://api.pexels.com/v1/v1/videos/search?page=2&per_page=15&query=nature`, same duplicated
   `/v1/v1/`. Confirms the rule is endpoint-wide, not a quirk of `popular`.
9. **Rate limiting is a live concern here.** `x-ratelimit-limit: 25000` with `x-ratelimit-remaining`
   decreasing per call. Debouncing is not only a UX nicety, it protects the quota.

---

## Decisions taken up front

These are settled. Later phases implement them; they do not re-open them.

### No Paging 3

`androidx.paging` is the obvious-looking choice and is deliberately **not** used.

- Its `PagingData` flow is awkward to assert on, pushing this feature's tests toward instrumented
  UI tests. Spec 001's whole test strategy rests on ViewModels being plain JVM targets, and criterion
  #4 of the brief is unit tests.
- `RemoteMediator` and its `LoadType` machinery earn their keep with a local database as the source
  of truth. There is no database here, so the ceremony buys nothing.
- Manual paging over a `LazyColumn` is roughly thirty lines of ViewModel logic that can be tested
  exhaustively with Turbine and a fake.

This is a trade-off, not a claim of superiority: Paging 3 would give placeholders, automatic retry
and cross-process consistency for free. At this scope those are unused.

### Repository signature change

```kotlin
interface VideoRepository {
    suspend fun popularVideos(page: Int, perPage: Int): AppResult<VideoPage>
    suspend fun searchVideos(query: String, page: Int, perPage: Int): AppResult<VideoPage>
    suspend fun video(id: Int): AppResult<Video>
}

data class VideoPage(
    val videos: List<Video>,
    val page: Int,
    val totalResults: Int,
)
```

`VideoPage` is a domain type, not a DTO: the ViewModel needs `totalResults` to know when to stop,
and leaking `PexelsPageDto` upwards would put a wire format in `domain`.

### Query mode

```kotlin
sealed interface CatalogQuery {
    data object Popular : CatalogQuery
    data class Search(val term: String) : CatalogQuery
}
```

A sealed type rather than a nullable `String?`, so "no query" is a state the compiler understands
and the two endpoints cannot be confused at a call site.

### Paging state on `Content`

```kotlin
data class Content(
    val items: List<CatalogItemUi>,
    val query: String,
    val isLoadingMore: Boolean,
    val canLoadMore: Boolean,
    val pageError: VideoError?,
) : CatalogUiState
```

A page failure lives **inside `Content`** as `pageError`, not as the top-level `Error` state.
Replacing a screen of results with a full-screen error because page 4 timed out would be a
regression in behaviour, and this shape makes that impossible to write by accident.

---

## Acceptance criteria (Gherkin)

```gherkin
Scenario [AC-01]: Typing a query is debounced into a single request
  Given the catalog is showing popular videos
  When the user types "nature" one character at a time within the debounce window
  Then only one search request is issued
  And that request carries the final query "nature"

Scenario [AC-02]: A search replaces the catalog with its results
  Given the search endpoint returns 3 videos for "nature"
  When the debounced query "nature" is applied
  Then the state is Content with exactly those 3 items
  And the state reports the current query as "nature"
  And the request went to the search endpoint, not to popular

Scenario [AC-03]: Clearing the query restores the popular catalog
  Given the catalog is showing search results for "nature"
  When the query is cleared to an empty string
  Then a popular-videos request is issued
  And no search request is issued with a blank query
  And the state is Content with the popular items

Scenario [AC-04]: A blank or whitespace-only query never reaches the search endpoint
  Given the catalog is showing popular videos
  When the query is set to "   "
  Then no search request is issued
  And the popular catalog remains on screen
  # Guards against the live API's 400 "No query param given"

Scenario [AC-05]: Reaching the end of the list loads the next page and appends it
  Given the catalog shows page 1 with 20 items out of 8000 total results
  When the user scrolls to the end of the list and more results are requested
  Then a request for page 2 is issued with the same per_page value
  And the resulting state contains 40 items, with the page 1 items still first
  And the page 2 items are appended, not prepended and not replacing

Scenario [AC-06]: The next page is requested with the page parameter, never with next_page
  Given a page response whose next_page field is the malformed
        "https://api.pexels.com/v1/v1/videos/popular?page=2&per_page=20"
  When the next page is requested
  Then the request is built from the page parameter incremented to 2
  And the malformed next_page URL is never used to build a request

Scenario [AC-07]: Paging stops when total_results has been reached
  Given the accumulated items already number total_results
  When the end of the list is reached again
  Then canLoadMore is false
  And no further request is issued

Scenario [AC-08]: A short page does NOT end pagination
  Given page 1 returns only 19 items for a per_page of 20
  And  total_results is 3057, so thousands of results remain
  When that page is applied
  Then canLoadMore is still true
  And reaching the end of the list issues a request for page 2
  # Observed on the live API: search page 1 returned 19 while pages 2 and 3 returned 20.
  # Treating a short page as the end would truncate the feature to a single page.

Scenario [AC-08b]: A page that returns zero items ends pagination
  Given a page request that returns an empty videos list
  When that page is applied
  Then canLoadMore is false
  And no further request is issued
  And the items already on screen are kept

Scenario [AC-09]: Only one page request is in flight at a time
  Given a page-2 request that has not answered yet
  When the end of the list is reached twice more before it answers
  Then exactly one page-2 request has been issued
  And isLoadingMore is true while it is in flight

Scenario [AC-10]: A failing page keeps the existing results on screen
  Given the catalog is showing 20 loaded items
  When the page-2 request fails with a timeout
  Then the state is still Content and still contains the 20 items
  And pageError carries VideoError.Timeout
  And the state is NOT the full-screen CatalogUiState.Error

Scenario [AC-11]: Retrying a failed page clears the inline error and appends the page
  Given a Content state whose pageError is set after a failed page 2
  When the page retry action is invoked and the endpoint is healthy
  Then pageError becomes null
  And the page 2 items are appended to the existing ones
  And the total item count grows

Scenario [AC-12]: An empty result set is an empty state, not an error
  Given the repository returns 200 with an empty videos list and total_results 0
  When that result is applied
  Then the state is Content with no items
  And it is not CatalogUiState.Error
  And canLoadMore is false
  # Defensive: the live Pexels search never actually returns an empty set, it falls back to a
  # fuzzy result set. Tested against the fake, not reachable through the real API.

Scenario [AC-13]: Videos repeated across pages appear only once
  Given page 1 and page 2 both contain a video whose id is 6963395
  When both pages have been loaded
  Then that video appears exactly once in the state
  And the LazyColumn key stays unique, so the list cannot crash on duplicate keys

Scenario [AC-14]: Changing the query resets pagination to page 1
  Given the catalog has loaded 3 pages of popular videos
  When a new search query is applied
  Then the first search request is for page 1
  And the previously accumulated items are discarded rather than appended to
```

---

## Task breakdown (light)

`/plan` owns the ordering.

- [ ] T1 — `domain`: `VideoPage`, `CatalogQuery`; widen `VideoRepository` to paged signatures.
- [ ] T2 — `data`: `PexelsApi.search(query, page, perPage)`; repository implementations returning
      `VideoPage`.
- [ ] T3 — `ui`: extend `CatalogUiState.Content` with `query` / `isLoadingMore` / `canLoadMore` /
      `pageError`.
- [ ] T4 — `CatalogViewModel`: debounced query flow, page accumulation, de-duplication, in-flight
      guard, end-of-list detection.
- [ ] T5 — `ui`: search field in the catalog top bar; footer item for loading-more and for the
      inline retryable page error.
- [ ] T6 — previews for the new states (searching, loading more, page error, no results).

---

## Design gate

**`/design-check` is N/A**, same as spec 001: no Pencil `.pen` design exists for this exercise and
none will be produced. Visual decisions follow the Material 3 conventions in `CLAUDE.md` §7. Recorded
rather than silently skipped, per `CLAUDE.md` §9.

---

## Non-functional notes

**Debounce.** 300 ms. Long enough to collapse ordinary typing into one request, short enough not to
feel laggy. It is a constructor parameter with a default, so tests can drive it deterministically
with `runTest`'s virtual clock rather than sleeping.

**Testability.** Unchanged from spec 001 and still load-bearing: no Android types in the ViewModel,
so every criterion above except the pure UI ones is a plain JVM test with a fake repository and
Turbine. The fake gains per-page scripting and a call log so AC-01, AC-06 and AC-09 can assert on
*which requests were issued*, not merely on the resulting state.

**Performance.** `LazyColumn` keeps `key = { it.id }`, which is why AC-13's de-duplication matters:
duplicate keys crash a `LazyColumn` at runtime. The end-of-list trigger reads the last visible index
via `snapshotFlow` and fires before the true end, so the next page is usually in flight before the
user reaches the bottom.

**Rate limit.** Debouncing plus the single-in-flight guard of AC-09 are what keep a fast typist from
burning the quota.

**i18n.** New strings (search hint, no-results message, load-more retry) go to
`res/values/strings.xml` in English like the rest.

**Accessibility.** The search field carries a label; the footer retry is a real labelled button, not
a tappable row.

---

## Traceability

| AC | Test(s) | Red before implementing? |
|----|---------|--------------------------|
| AC-01 | `CatalogSearchTest › typing a word within the debounce window issues exactly one search` | yes |
| AC-02 | `CatalogSearchTest › a search replaces the catalog…`, `› every request carries the explicit page size` | yes |
| AC-03 | `CatalogSearchTest › clearing the query restores the popular catalog` | yes |
| AC-04 | `CatalogSearchTest › a whitespace only query never reaches the search endpoint` | yes |
| AC-05 | `CatalogPaginationTest › reaching the end requests the next page and appends it` | yes |
| AC-06 | `CatalogPaginationTest › the next page is built from the page parameter, never from next_page` | yes |
| AC-07 | `CatalogPaginationTest › paging stops once total_results has been reached` | yes |
| AC-08 | `CatalogPaginationTest › a short page does NOT end pagination` | yes |
| AC-08b | `CatalogPaginationTest › a page with zero items ends pagination and keeps what is on screen` | yes |
| AC-09 | `CatalogPaginationTest › only one page request is in flight at a time` | yes |
| AC-10 | `CatalogPaginationTest › a failing page keeps the existing results…`, `› a failing FIRST page is still a full-screen error` | yes |
| AC-11 | `CatalogPaginationTest › retrying a failed page clears the inline error and appends` | yes |
| AC-12 | `CatalogSearchTest › an empty result set is an empty content state, not an error` | yes |
| AC-13 | `CatalogPaginationTest › a video repeated across pages appears only once` | yes |
| AC-14 | `CatalogSearchTest › changing the query resets paging back to page one` | yes |

Red-before-green: all 25 new tests were committed failing with
`kotlin.NotImplementedError` in `aa633b7`, before the implementation in `3e09c96`.

---

## Found only by running it — three bugs the tests could not have caught

Recorded because they are the most useful part of this spec.

1. **`Int` overflow on Pexels ids.** The search request returned **HTTP 200** and the app still
   showed *"the server sent something this app could not read"*. The payload contains a
   `user.id` of **2 148 225 362**, larger than `Int.MAX_VALUE` (2 147 483 647). Every id is now
   `Long` end to end. Note the trap: probing the API with `curl` and Python **cannot** find this,
   because Python integers are arbitrary-precision — only decoding into the actual Kotlin DTO
   reveals it. The offending payload is committed as a fixture and asserted on.

2. **The search field wiped itself while typing.** It rendered `Content.query`, which only changes
   once a request completes, so each keystroke was overwritten by the previous still-loading value:
   typing "ocean" issued a search for "o" and then fell back to popular. The raw text is now its own
   `StateFlow`, separate from *"the query these results belong to"*.

3. **`quality: null` rendered a literal "UNKNOWN" badge.** Common in real search results. The label
   now falls back to the resolution — 4K / 1080p / 720p.

---

## Decisions taken

1. **Debounce 300 ms** — collapses ordinary typing into one request without feeling laggy, and
   protects the 25 000/month quota. Injected, so tests drive it on a virtual clock.
2. **Search replaces the catalog** rather than living on its own screen: one list, one ViewModel,
   one paging implementation shared by both endpoints.
3. **`per_page = 20` on both endpoints**, overriding the search default of 15, so the paging
   arithmetic is uniform. Asserted by a test.
4. **De-duplication keeps the first occurrence**, so positions stay stable as pages arrive.
