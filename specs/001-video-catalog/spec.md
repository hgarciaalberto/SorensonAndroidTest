# Spec 001: Video Catalog and In-App Playback

> Branch: `feature/001-video-catalog` (base: **`practice/video-catalog`**, not `develop` — see `CLAUDE.md` §9) · Project: `SorensonAndroidTest` · Status: draft
> The spec is the anti-drift mechanism: it must be self-sufficient (re-readable at the start of every phase).

---

## Context and goal

`docs/android-live-exercise.md` asks for an Android app that lists videos from the public Pexels
API and lets the user play any of them inside the app, with loading and error+retry states.

This spec covers the **core** of that brief: catalog → detail → playback, plus the state machine
around it. Search and pagination are deliberately deferred to spec 002 so that the core is
finished and defensible rather than broad and half-wired — the brief explicitly values
*"a smaller scope, well resolved and well explained"* over a complete one without reasoning.

The repository already contains disclosed pre-interview scaffolding (empty Compose app, theme,
type-safe `Route`, empty `AppNavHost`, empty `appModules`, full dependency set in
`gradle/libs.versions.toml`). **No feature code exists yet.**

---

## Scope

### In

- **Catalog screen** — list of popular Pexels videos. Each row shows **thumbnail, duration and
  author name**.
- **Catalog loading state** while the request is in flight.
- **Catalog error state** with a **working retry** action.
- **Navigation** — tapping a row opens the detail screen, carrying the **video id** only.
- **Detail screen** — metadata (author, duration, resolution) plus **in-app playback**.
- **Detail loading state** and **detail error state with working retry** (the detail screen
  fetches its own data; it does not receive a pre-loaded object).
- **Playback stream selection** — deterministic choice of one file among the several
  `video_files` the API returns.
- **Typed error model** — `VideoError` / `AppResult` sealed interfaces, and the mapping from
  transport/HTTP failures onto them.

### Out (deferred to spec 002)

- Text search over the catalog (`/v1/videos/search`).
- Pagination / infinite scroll (`page` parameter beyond page 1).
- Offline caching, favourites, downloads.
- Picture-in-Picture, fullscreen toggle, custom playback controls beyond the Media3 defaults.
- Landscape-specific layouts, tablet/adaptive layouts.
- Analytics, crash reporting, CI.

---

## Reusable knowledge

**engram**: searched the current project, `apptolast-kmp` and `all_projects` for Pexels, Retrofit,
Media3, sealed-interface error modelling and HTTP error mapping. **No applicable observation
found** — every hit (e.g. #20, #120 on testability ports; #79 on Koin bindings) is
KMP/`expect`-`actual`-specific and does not transfer to a single-module native Android app.

**kmp-recipes**: **deliberately not consulted.** Per `CLAUDE.md` §9 the recipes are read-only
reference and mostly KMP-specific; they would be misleading for stack decisions here.

### Reused as-is (already in the repo)

| Asset | Path | Note |
|---|---|---|
| Type-safe routes | `app/src/main/java/com/sorenson/androidtest/navigation/Route.kt` | `Route.Catalog` and `Route.VideoDetail(videoId: Int)` already exist and already match this spec. |
| Nav graph | `.../navigation/AppNavHost.kt` | Placeholders for both destinations; swap in the real screens. |
| DI entry point | `.../di/Modules.kt` → `appModules` | Currently `emptyList()`; feature modules get appended here. |
| Theme | `.../ui/theme/{Color,Type,Theme}.kt` → `SorensonTheme` | Wrap every `@Preview` in it. |
| Config | `app/build.gradle.kts` | `BuildConfig.PEXELS_API_KEY` and `BuildConfig.PEXELS_BASE_URL` (`https://api.pexels.com/v1/`) are already generated. Do not hardcode either. |
| Full dependency set | `gradle/libs.versions.toml` | Retrofit 3.0.0, OkHttp 5.4.0, Koin 4.2.2, Media3 1.10.1, Coil 3.5.0, Turbine, MockWebServer, MockK are all already declared. **Never invent a version.** |

### Adapted

- **Clean Architecture (3 layers) + MVVM** from the AppToLast global standard, translated from KMP
  to a single `:app` module: `data/` · `domain/` · `ui/` · `navigation/` · `di/`.
- **`StateFlow` + `stateIn(viewModelScope, WhileSubscribed(5_000), initial)` + sealed UI state**,
  same pattern, no `expect/actual` anywhere.
- **Testability port idea** (engram #120) generalised: keep every Android/framework dependency out
  of the ViewModels so they stay pure JVM unit-test targets. Concretely, **ExoPlayer is not a
  ViewModel field** — see Non-functional notes.

---

## Verified API facts (probed against the live API — do not re-derive)

1. **Endpoints**
   - List: `GET https://api.pexels.com/v1/videos/popular?page=1&per_page=20`
   - Detail: `GET https://api.pexels.com/v1/videos/videos/{id}` — the **doubled `videos` segment
     is real** and returns 200. It is not a typo.
   - The API key travels in the **`Authorization` header of every request**.
2. **Two different response shapes.** The list returns a paginated wrapper
   `{page, per_page, videos[], total_results, next_page, url}`. The detail returns a **bare video
   object with no wrapper**. Two DTO roots are required.
3. **Error bodies** are `{"status": Int, "code": String}`. **`message` is ABSENT** in real 404 and
   400 bodies (`{"status":404,"code":"Not Found"}`, `{"status":400,"code":"No query param given"}`),
   so `message` must be an **optional** DTO field with a default.
4. **Rate limiting is real.** Responses carry `x-ratelimit-limit: 25000`, `x-ratelimit-remaining`
   and `x-ratelimit-reset`. **HTTP 429 is a genuine case**, not a theoretical one.
5. **Nullable fields.** `full_res` and `avg_color` come back `null`; `tags` comes back `[]`.
6. **Stream selection is real domain logic.** One real video returned **5 `video_files`**, and
   `quality` values are **duplicated at different resolutions**: two entries with `quality: "sd"`
   (540×960 and 360×640) plus `hd` at 1080×1920 and `hd` at 720×1280. Therefore
   **"take the first file whose quality is hd" is WRONG** — it is order-dependent and can select
   the 720×1280 stream over the 1080×1920 one.
7. **All `video_files` are progressive `video/mp4`.** No HLS, no DASH. This is why only
   `media3-exoplayer` is on the classpath and `media3-exoplayer-hls`/`-dash` are not.
8. `next_page` comes back malformed (duplicated `/v1/v1/` segment) — irrelevant to this spec since
   pagination is out of scope, but noted so nobody "fixes" it here.

---

## Contracts fixed by this spec

These shapes are **decided** — later phases implement them, they do not re-litigate them.

### Error model (hard requirement: sealed interfaces, never enums, never leaked exceptions)

```kotlin
sealed interface VideoError {
    data object NoInternet : VideoError
    data object Timeout : VideoError
    data object Unauthorized : VideoError                 // 401
    data object NotFound : VideoError                     // 404
    data class  BadRequest(val code: String) : VideoError // 400, carries the API `code`
    data class  RateLimited(val resetEpochSeconds: Long?) : VideoError // 429 + x-ratelimit-reset
    data class  Server(val httpCode: Int) : VideoError    // 5xx
    data object Serialization : VideoError
    data class  Unknown(val description: String?) : VideoError
}

sealed interface AppResult<out D> {
    data class Success<out D>(val data: D) : AppResult<D>
    data class Failure(val error: VideoError) : AppResult<Nothing>
}
```

- No `Throwable` ever crosses the repository boundary into `ui`.
- UI state is likewise a **sealed interface**: `Loading` / `Content(...)` / `Error(VideoError)`.
- The `VideoError` → `@StringRes Int` mapping lives in the **`ui` layer**, so **`domain` never
  imports `R`**.

### Playback stream selection (pure function, no Android types)

`selectPlaybackFile(files: List<VideoFile>): VideoFile?`

1. Keep only files whose `fileType` is `video/mp4`.
2. Rank quality tiers `sd < hd < uhd`; an unrecognised `quality` string ranks **below `sd`**.
3. Prefer the **highest tier that does not exceed `hd`** — a phone should not be pushed a 4K
   stream when a 1080p one exists.
4. Within the chosen tier, pick the file with the **largest pixel area** (`width × height`).
5. Tie-break on the **lowest `id`**, so the result is deterministic for identical candidates.
6. If **every** candidate is above `hd`, fall back to the **smallest** available file rather than
   returning nothing.
7. Empty list, or no `video/mp4` at all → `null`, surfaced as a playback-unavailable error state
   (never a crash, never a blank player).

---

## Acceptance criteria (Gherkin)

```gherkin
Scenario [AC-01]: The catalog shows a loading state while the request is in flight
  Given the catalog screen is opened for the first time
  And   the popular-videos request has not completed yet
  When  the catalog view model state is collected
  Then  the first emitted state is CatalogUiState.Loading
  And   no list content and no error action are present in that state

Scenario [AC-02]: The catalog renders one row per video with thumbnail, duration and author
  Given the popular-videos endpoint returns a page of N videos
  When  the catalog finishes loading
  Then  the state is CatalogUiState.Content with exactly N items
  And   each item exposes a non-blank thumbnail URL taken from the video `image` field
  And   each item exposes the author name taken from `user.name`
  And   each item exposes the duration formatted as m:ss (7 seconds renders as "0:07",
        95 seconds renders as "1:35")
  And   the rendered row displays the thumbnail, the formatted duration and the author name

Scenario [AC-03]: The catalog surfaces a typed error and recovers through retry
  Given the popular-videos endpoint fails
  When  the catalog finishes loading
  Then  the state is CatalogUiState.Error carrying the corresponding VideoError
  And   a retry action is offered to the user
  When  the endpoint is healthy again and the retry action is invoked
  Then  the state transitions to Loading and then to Content with the returned videos
  And   the error state is no longer present

Scenario [AC-04]: Selecting a catalog item opens the detail screen carrying the video id
  Given the catalog is showing a video whose id is 6963395
  When  the user taps that row
  Then  the app navigates to Route.VideoDetail(videoId = 6963395)
  And   the destination reads the id back through toRoute<Route.VideoDetail>()
  And   no video payload other than the id is passed between destinations

Scenario [AC-05]: The detail screen shows a loading state while the request is in flight
  Given the detail screen is opened with a video id
  And   the detail request has not completed yet
  When  the detail view model state is collected
  Then  the first emitted state is DetailUiState.Loading

Scenario [AC-06]: The detail screen renders the video metadata
  Given the detail endpoint /v1/videos/videos/{id} returns the bare video object
  When  the detail finishes loading
  Then  the state is DetailUiState.Content
  And   it exposes the author name from `user.name`
  And   it exposes the duration formatted as m:ss
  And   it exposes the SOURCE resolution, taken from the video's top-level width and height,
        formatted as "<width>x<height>"
  And   that resolution is independent of which file selectPlaybackFile chooses, so changing the
        playback quality cap does not change the displayed metadata

Scenario [AC-07]: The video plays inside the app
  Given the detail finished loading for a video that has playable mp4 files
  When  the detail content state is inspected
  Then  it exposes a playbackUrl equal to the `link` of the file returned by selectPlaybackFile
  And   the detail screen renders a Media3 player surface bound to that URL
  And   playback happens in-app, with no Intent to an external player or browser

Scenario [AC-08]: The detail screen surfaces a typed error and recovers through retry
  Given the detail endpoint fails for the requested video id
  When  the detail finishes loading
  Then  the state is DetailUiState.Error carrying the corresponding VideoError
  And   a retry action is offered to the user
  When  the endpoint is healthy again and the retry action is invoked
  Then  the state transitions to Loading and then to Content
  And   the retry re-requests the same video id that the screen was opened with

Scenario [AC-09]: Stream selection is resolution-aware, not order-dependent
  Given a video whose video_files are, in this order:
        sd 540x960, hd 720x1280, sd 360x640, hd 1080x1920, uhd 2160x3840
  When  selectPlaybackFile is applied
  Then  the hd 1080x1920 file is returned
  And   the hd 720x1280 file is NOT returned, proving selection does not stop at the first
        file whose quality is "hd"
  And   the uhd 2160x3840 file is NOT returned, because the preferred tier is capped at hd
  And   applying the function again to the same list returns the same file

Scenario [AC-10]: Stream selection degrades safely on edge cases
  Given a video whose only file is sd 360x640
  When  selectPlaybackFile is applied
  Then  that single file is returned
  Given a video whose files are all uhd
  When  selectPlaybackFile is applied
  Then  the smallest uhd file is returned rather than null
  Given a video with an empty video_files list
  When  selectPlaybackFile is applied
  Then  null is returned
  And   the detail state becomes an error state that offers no broken player surface
  Given a video whose files are all of a non-mp4 file_type
  When  selectPlaybackFile is applied
  Then  null is returned

Scenario [AC-11]: Transport and HTTP failures map onto VideoError variants
  Given the Pexels API layer is exercised through MockWebServer or a stubbed call
  When  the request fails
  Then  the failure is mapped as follows and no exception reaches the ui layer:
        | failure                                  | VideoError                          |
        | UnknownHostException / ConnectException   | NoInternet                          |
        | SocketTimeoutException                    | Timeout                             |
        | HTTP 401                                  | Unauthorized                        |
        | HTTP 403                                  | Unauthorized                        |
        | HTTP 404 body {"status":404,"code":...}   | NotFound                            |
        | HTTP 400 body {"status":400,"code":"X"}   | BadRequest(code = "X")              |
        | HTTP 429 with header x-ratelimit-reset:R  | RateLimited(resetEpochSeconds = R)  |
        | HTTP 429 with no or unparseable header    | RateLimited(resetEpochSeconds = null)|
        | HTTP 500 / 503                            | Server(httpCode = 500 / 503)        |
        | malformed or truncated JSON body          | Serialization                       |
        | any other status, e.g. 418                | Unknown(description != null)        |
  And   every VideoError variant resolves to a distinct non-zero string resource in the ui layer
  And   the domain layer contains no reference to R

Scenario [AC-12]: Both Pexels response shapes parse, including absent and null fields
  Given a captured real popular-videos payload with the wrapper
        {page, per_page, videos[], total_results, next_page, url}
  When  it is deserialized
  Then  the videos list is populated and no exception is thrown
  Given a captured real detail payload, which is a bare video object with no wrapper
  When  it is deserialized
  Then  a single video is produced and no exception is thrown
  And   a payload where full_res and avg_color are null, and tags is [], parses successfully
  And   an error body that omits "message" entirely parses successfully with a null message
  And   an unknown extra JSON field does not break deserialization

Scenario [AC-13]: Every API request carries the Authorization header
  Given the configured Retrofit/OkHttp client
  When  any Pexels request is issued
  Then  the recorded request carries an Authorization header equal to BuildConfig.PEXELS_API_KEY
  And   the key is never hardcoded in a source file
```

---

## Task breakdown (light)

No dedicated gate — `/plan` owns the ordering.

- [ ] T1 — `domain/model`: `Video`, `VideoFile`, quality tier; `domain/util`: `AppResult`, `VideoError`.
- [ ] T2 — `domain`: `selectPlaybackFile` + duration formatting, both pure and Android-free.
- [ ] T3 — `data/remote`: DTOs for both response shapes + error body (`message` optional), Retrofit
      `PexelsApi` with `popular()` and `video(id)`.
- [ ] T4 — `data/remote`: auth interceptor, JSON converter config (`ignoreUnknownKeys = true`),
      `Throwable`/HTTP → `VideoError` mapper including the `x-ratelimit-reset` header read.
- [ ] T5 — `data/repository` + `domain/repository` interface, returning `AppResult<…>`.
- [ ] T6 — `di`: network / data / ui Koin modules, appended to `appModules`.
- [ ] T7 — `ui/screens/catalog`: `CatalogUiState`, `CatalogViewModel`, `CatalogScreen` (stateful) +
      `CatalogContent` (stateless) + row component + previews.
- [ ] T8 — `ui/screens/detail`: `DetailUiState`, `DetailViewModel`, `VideoDetailScreen` +
      `VideoDetailContent` + Media3 `PlayerSurface` inside a `DisposableEffect` + previews.
- [ ] T9 — `navigation`: wire both destinations into `AppNavHost`, replacing the placeholders.
- [ ] T10 — `ui`: `VideoError` → `@StringRes` mapper + all strings in `res/values/strings.xml`.

---

## Design gate

**`/design-check` is N/A for this spec.** There is no Pencil `.pen` design for this exercise and
none will be produced — the brief is a 60-minute live coding test, not a design hand-off. Visual
decisions follow the Material 3 conventions already fixed in `CLAUDE.md` §7 (`MaterialTheme`
tokens only, 4dp spacing grid, 8/12/16–24dp corner radii). This N/A is recorded here rather than
silently skipped, per `CLAUDE.md` §9.

---

## Non-functional notes

**Platform.** Android only. Single `:app` module, `com.sorenson.androidtest`. No KMP: no
`expect/actual`, no `commonMain`/`commonTest`, no Compose Multiplatform Resources. `minSdk` 26.

**i18n.** UI strings are **English** (the interviewers' language) and **all externalised** to
`app/src/main/res/values/strings.xml` with `%1$s` / `%1$d` placeholders. No hardcoded user-facing
literal in any composable. Instrumented tests assert against `activity.getString(R.string.x)`,
never a literal.

**Testability — the load-bearing constraint.**

- **ExoPlayer must NOT live in a ViewModel.** Build it and release it inside a `DisposableEffect`
  in the detail composable. Keeping `androidx.media3` out of the ViewModel is what lets every
  ViewModel stay a **pure JVM unit-test target** under `app/src/test/`, constructible directly
  with a hand-written fake repository, no Robolectric and no instrumentation.
- The ViewModel's job for playback is only to expose the **selected URL** as data (AC-07); the
  composable owns the player lifecycle.
- `selectPlaybackFile` and the duration formatter are **pure functions with no Android types**, so
  the trickiest logic in the feature is the cheapest to test.
- The repository is behind a `domain` interface, so ViewModel tests use a hand-written fake
  (`CLAUDE.md` §5: fakes by default, MockK only when a fake is impractical).
- API-layer tests use **MockWebServer 5.4.0** with **fixtures captured from the real Pexels API**,
  so parsing tests fail if the real contract drifts.
- Genuinely UI-bound criteria (row rendering, navigation, player surface) go to
  `app/src/androidTest/` with `createAndroidComposeRule<MainActivity>()` — never the bare
  `createComposeRule()`.

**Performance.** `LazyColumn` with a stable `key = { it.id }`. Coil 3 shares the app's OkHttp
stack via `coil-network-okhttp`. Thumbnails load with a placeholder and an error fallback. Player
resources are released on dispose so leaving the detail screen cannot leak a codec.

**Accessibility.** Thumbnails carry a meaningful `contentDescription` built from the author name
(not "image"). Rows are a single focusable click target with a minimum 48dp touch height. Duration
and author are real text, never baked into an image. The retry action is a labelled button.

**Networking.** Base URL and key come from `BuildConfig` (already generated). The
`HttpLoggingInterceptor` is debug-only.

**On the API key, stated plainly rather than glossed.** No key appears in any `.kt` file, and there
is a test that scans `src/main` and fails if one does (AC-13). The key *is* committed in
`app/build.gradle.kts` as the fallback used when `local.properties` has no `PEXELS_API_KEY`. That is
a deliberate trade-off for this exercise — the key is published in the brief itself, and the
fallback keeps a fresh clone buildable with no local setup. In a real product there would be no
fallback and the build would fail instead.

**Security / privacy.** No user data, no analytics, no persistence in this spec.

**Settled assumptions** (resolved at the gate, see the decisions section below): duration format is
`m:ss`; the detail screen re-fetches by id rather than reusing the list item; the displayed
resolution is the video's **source** `width`/`height`, not that of the selected playback file.

---

## Traceability

**Verified at `/validate`, from git history — not from the author's word.**

Method: the branch was checked out at `9d3ca22` (`test: add red tests for all 13 acceptance criteria`)
in a detached worktree and `./gradlew :app:testDebugUnitTest` was run there. Result:

```
63 tests completed, 56 failed          # at 9d3ca22, before any production code
all 56 failures: kotlin.NotImplementedError   # 0 compilation errors
```

At `HEAD` (`84a6036`) the same 63 tests are green. Every test file was introduced at `9d3ca22` or
earlier (`git log --diff-filter=A`), and neither `3385743` (`feat:`) nor `84a6036` (`fix:`) touches a
single file under `app/src/test/` — the implementation commits could not have bent a test to fit.

| File | Tests | ACs | Red at `9d3ca22` |
|---|---|---|---|
| `domain/DurationFormatterTest.kt` | 5 | 02, 06 | 5 / 5 |
| `domain/SelectPlaybackFileTest.kt` | 13 | 09, 10 | 13 / 13 |
| `data/remote/PexelsErrorMapperTest.kt` | 15 | 11 | 15 / 15 |
| `data/remote/PexelsApiParsingTest.kt` | 10 | 12, 13 | 7 / 10 |
| `ui/screens/catalog/CatalogViewModelTest.kt` | 5 | 01, 02, 03 | 5 / 5 |
| `ui/screens/detail/DetailViewModelTest.kt` | 8 | 05, 06, 07, 08, 10 | 8 / 8 |
| `ui/VideoErrorMessageTest.kt` | 4 | 11 | 3 / 4 |
| `navigation/RouteTest.kt` | 3 | 04 | 0 / 3 |
| **Total** | **63** | | **56 / 63** |

The 7 tests that were already green at `9d3ca22` are, by name, all and only these — none of them is
a behavioural assertion on code written afterwards:

| Test | Why it was green |
|---|---|
| `PexelsApiParsingTest` › *AC-12 an error body that omits message parses with a null message* | `PexelsErrorDto` is a pure `@Serializable` declaration with `message: String? = null`; it has no `TODO()` to fail on |
| `PexelsApiParsingTest` › *AC-12 the real 400 error body parses and keeps its code* | same |
| `PexelsApiParsingTest` › *AC-13 the api key is never written into a production source file* | source-scan guard, not a behaviour |
| `VideoErrorMessageTest` › *AC-11 the domain layer never references R* | architecture guard (source scan) |
| `RouteTest` › *AC-04 the detail route carries the video id and nothing else* | `Route.kt` is disclosed pre-interview scaffolding (`c9de125`), predating this spec |
| `RouteTest` › *video detail route survives a serialization round trip* | pre-existing (`2063fe3`) |
| `RouteTest` › *catalog route is a singleton destination* | pre-existing (`2063fe3`) |

### AC ↔ test

| AC | Test(s) covering it | Red before implementing? |
|----|---------------------|--------------------------|
| AC-01 | `CatalogViewModelTest` › *AC-01 the catalog emits Loading first while the popular videos request is in flight* | **yes** — `NotImplementedError` |
| AC-02 | `CatalogViewModelTest` › *AC-02 the catalog exposes one item per video with thumbnail author and formatted duration*, *AC-02 an empty page produces empty content rather than an error* · `DurationFormatterTest` › *AC-02 seven seconds renders as 0-07 with the seconds zero padded*, *AC-02 ninety five seconds renders as 1-35* | **yes** — 4 / 4 red |
| AC-03 | `CatalogViewModelTest` › *AC-03 a failing catalog surfaces the typed error*, *AC-03 retry moves the catalog from Error through Loading to Content* | **yes** — 2 / 2 red |
| AC-04 | `RouteTest` › *AC-04 the detail route carries the video id and nothing else* | **NO — green from the start.** `Route.kt` is pre-existing scaffolding. See the gap below: the navigation *act* is not covered by any test |
| AC-05 | `DetailViewModelTest` › *AC-05 the detail emits Loading first while the request is in flight* | **yes** |
| AC-06 | `DetailViewModelTest` › *AC-06 the detail exposes author formatted duration and the source resolution*, *AC-06 the displayed resolution is the source one and not that of the played file* · `DurationFormatterTest` › *AC-06 the minute boundary renders as 0-59 and 1-00 either side*, *AC-06 a zero duration renders as 0-00 rather than as an empty string*, *AC-06 an hour renders as 60-00 because minutes are not capped at sixty* | **yes** — 5 / 5 red |
| AC-07 | `DetailViewModelTest` › *AC-07 the content exposes the playback url of the file the selector returns* | **yes** — for the URL contract only. The Media3 surface and the "no external Intent" clause are **untested** |
| AC-08 | `DetailViewModelTest` › *AC-08 a failing detail surfaces the typed error*, *AC-08 retry re-requests the same video id and recovers to Content* | **yes** — 2 / 2 red |
| AC-09 | `SelectPlaybackFileTest` › *AC-09 the largest hd file wins over the first file tagged hd*, *the first file whose quality is hd is not returned*, *a uhd file is not returned when an hd file exists because the tier is capped at hd*, *selecting twice from the same list returns the same file*, *the result does not depend on the order of the candidates*, *the captured five file payload resolves to the hd 1080x1920 stream*, *an unrecognised quality ranks below sd*, *within the winning tier ties on pixel area are broken by the lowest id* | **yes** — 8 / 8 red |
| AC-10 | `SelectPlaybackFileTest` › *AC-10 a lone sd file is returned*, *the smallest uhd file is returned when every candidate is above hd*, *an empty file list returns null*, *a list without a single mp4 returns null*, *non mp4 renditions are discarded before ranking* · `DetailViewModelTest` › *AC-10 a video with no playable file becomes an error state instead of a blank player*, *AC-10 a video whose files are all non mp4 becomes an error state* | **yes** — 7 / 7 red |
| AC-11 | `PexelsErrorMapperTest` › 15 tests, one per row of the failure table (`an unknown host maps to NoInternet`, `a refused connection maps to NoInternet`, `a socket timeout maps to Timeout`, `HTTP 401 maps to Unauthorized`, `HTTP 403 maps to Unauthorized as well`, `HTTP 404 with the real error body maps to NotFound`, `HTTP 400 maps to BadRequest carrying the code of the error body`, `HTTP 429 maps to RateLimited carrying the x-ratelimit-reset header`, `HTTP 429 without the reset header…`, `HTTP 429 with an unparseable reset header…`, `HTTP 500 maps to Server carrying the status code`, `HTTP 503 …`, `a truncated JSON body maps to Serialization`, `an unclassified status maps to Unknown with a description`, `no exception ever escapes the mapper`) · `VideoErrorMessageTest` › *every VideoError variant resolves to a non zero string resource*, *no two VideoError variants share the same string resource*, *the same variant always maps to the same resource regardless of its payload* | **yes** — 18 / 18 red. The 4th `VideoErrorMessageTest`, *the domain layer never references R*, is a green architecture guard by design |
| AC-12 | `PexelsApiParsingTest` › *the popular videos payload parses into the paginated wrapper*, *the detail payload parses as a bare video object with no wrapper*, *a payload with null full_res and avg_color and an empty tags list parses*, *an unknown extra JSON field does not break deserialization*, *a parsed video dto maps onto the domain model* | **yes** — 5 / 5 red. The two error-body tests are green by design (`PexelsErrorDto` had no `TODO()`) |
| AC-13 | `PexelsApiParsingTest` › *the popular request carries the Authorization header with the configured key*, *the detail request carries the header and hits the doubled videos segment* | **yes** — 2 / 2 red. *the api key is never written into a production source file* is a green source-scan guard |

### Known coverage gaps — disclosed, not hidden

The `/test` phase deferred five UI-bound clauses to instrumented tests
(`androidTest/CatalogNavigationTest`, `androidTest/VideoDetailScreenTest`).
**Those tests were never written.** `app/src/androidTest/` is empty. The clauses below are therefore
verified by **manual device testing only** (catalog + navigation + playback confirmed on a physical
device; playback fails on the emulator's `c2.goldfish.h264.decoder` soft decoder, which is an
emulator limit, not an app defect):

| AC | Uncovered clause |
|---|---|
| AC-02 | *"the rendered row displays the thumbnail, the formatted duration and the author name"* |
| AC-03 | *"a retry action is offered to the user"* — asserted on state, not on a rendered button |
| AC-04 | *"the app navigates to `Route.VideoDetail(6963395)`"* and *"the destination reads the id back through `toRoute`"*. `RouteTest` only proves the route's serialized shape. **AC-04 is the one criterion with no red-before-green evidence and no behavioural test.** |
| AC-07 | *"the detail screen renders a Media3 player surface bound to that URL"*, *"no Intent to an external player or browser"* |
| AC-08 | *"a retry action is offered to the user"* — same as AC-03 |

Two further pieces of production code have **no automated test at all**:

- **`VideoRepositoryImpl`** — the `try/catch` boundary that turns a `Throwable` into an `AppResult`,
  including the deliberate `CancellationException` re-throw. `PexelsErrorMapper` and `PexelsApi` are
  each tested, but the glue that joins them is not.
- **The Koin graph.** `plan.md` §3 promised a `checkModules()`-style smoke test. It does not exist;
  `koin-test-junit4` is on the classpath and unused. A broken binding is a runtime crash that
  nothing in the suite would catch.

Support code (test-only, fully implemented): `testing/FakeVideoRepository.kt` (hand-written, records
calls, can hold a request open), `testing/MainDispatcherRule.kt`, `testing/Fixtures.kt`,
`testing/TestVideos.kt`, `testing/SourceTree.kt`.

---

## Decisions taken at the human gate

All five open questions are resolved. Recorded here so later phases do not re-litigate them.

1. **Quality cap — CONFIRMED at `hd`.** Selection takes the best tier not exceeding `hd`, falling
   back to the smallest file if everything is `uhd`. Rationale: never push a 4K stream to a phone;
   it costs bandwidth and start-up latency for no visible gain on a handset. AC-09 unchanged.

2. **HTTP 403 → `Unauthorized`.** A rejected key and a forbidden key are the same problem from the
   user's point of view — the request is not authorised — and both are actionable in the same way.
   Folding it into `Unknown` would lose that. AC-11 updated.

3. **Displayed resolution — SOURCE resolution.** AC-06 now reads the video's top-level
   `width`/`height`, not the chosen file's. The brief asks for *"the video's metadata"*, and the
   source resolution is a property of the video, whereas the played file is a property of our
   selection policy. This also decouples the metadata from the quality cap: changing rule 3 no
   longer changes displayed text or forces a test edit. AC-06 updated.

4. **Detail re-fetches by id — CONFIRMED.** The detail screen calls `/v1/videos/videos/{id}`
   rather than receiving the video object through navigation. It costs one extra round trip for
   data the catalog already held, but it buys three things the brief explicitly asks for: the
   detail screen owns genuine `Loading` / `Error` / retry states, the route stays a single `Int`
   (deep-linkable, small, serialisable), and the documented detail endpoint is actually exercised.
   Passing the object would make the detail screen's loading and error states unreachable, which
   would hollow out AC-05 and AC-08.

5. **Rate-limit UX — plain message plus retry** for this scope. `RateLimited` still *carries*
   `resetEpochSeconds`, so surfacing the wait time later is a UI change only, with no change to
   the domain or data layers. Deferred, not designed out.
