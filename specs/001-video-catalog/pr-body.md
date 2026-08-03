# 001 Video catalog and in-app playback

> **Base branch: `practice/video-catalog`** — *not* `develop`. Per `CLAUDE.md` §9 this
> implementation is a rehearsal for a live coding exercise whose brief requires arriving with no
> pre-written code, so it must never land on `develop`.
>
> This PR was **not** opened on GitHub. This file is the PR body, produced by `/validate` for review.

## Summary

Implements the core of `docs/android-live-exercise.md`: a catalog of popular Pexels videos →
a detail screen → in-app Media3 playback, with loading / error / retry states on both screens and a
typed error model. Search and pagination are deliberately out of scope (deferred to spec 002).

Clean Architecture in three layers inside the single `:app` module:

| Layer | Contents | Imports allowed |
|---|---|---|
| `domain` | models, `AppResult`/`VideoError` sealed interfaces, repository interface, `SelectPlaybackFile`, `DurationFormatter` | Kotlin stdlib only — **verified**: zero `android.*`, `androidx.*`, `retrofit2.*`, `R` |
| `data` | Retrofit 3 + OkHttp 5, DTOs for both Pexels response shapes, `PexelsErrorMapper`, repository impl | retrofit, okhttp, kotlinx.serialization |
| `ui` | Compose + ViewModels, `VideoErrorMessage` (only `R`-aware mapping), `VideoPlayer` | compose, media3, coil, koin, `R` |

Three decisions carry the design:

1. **`Throwable` never escapes `data`.** `VideoRepositoryImpl` is the boundary; everything above it
   sees an `AppResult<T>` and has no `catch`.
2. **ExoPlayer lives in the composable, never in a ViewModel.** It is built and released in a
   `DisposableEffect`. **Verified**: neither ViewModel imports `androidx.media3`. That is what keeps
   every ViewModel a plain JVM unit-test target — no Robolectric, no instrumentation, no `Context`.
3. **The hard logic is pure.** `selectPlaybackFile` is resolution-aware, not order-dependent: the
   Pexels API returns duplicate `quality` tiers at different resolutions, so "take the first `hd`"
   silently picks 720p over 1080p. 13 tests pin the rules down.

## Quality gate

| Check | Command | Result |
|---|---|---|
| Unit tests | `./gradlew :app:testDebugUnitTest` | **63 tests, 0 failures, 0 skipped** |
| Lint | `./gradlew ktlintCheck` | **clean** (forced with `--rerun-tasks`) |
| Build | `./gradlew clean :app:assembleDebug` | **BUILD SUCCESSFUL** — `app-debug.apk`, 20.5 MB |

detekt is not configured on this project; the gate is ktlint + tests (`CLAUDE.md` §3).

## Acceptance criteria

All 13 `Scenario [AC-xx]` from `specs/001-video-catalog/spec.md`:

- **AC-01** catalog `Loading` first · **AC-02** one row per video with thumbnail / duration / author ·
  **AC-03** typed catalog error + working retry · **AC-04** tapping a row opens the detail carrying
  only the id · **AC-05** detail `Loading` first · **AC-06** detail metadata (author, `m:ss`
  duration, **source** resolution) · **AC-07** in-app playback of the selected file ·
  **AC-08** typed detail error + retry re-requesting the same id · **AC-09** resolution-aware stream
  selection · **AC-10** safe degradation on edge cases · **AC-11** transport/HTTP → `VideoError`
  table · **AC-12** both Pexels response shapes parse · **AC-13** `Authorization` header on every
  request.

## Traceability AC ↔ test

Red-before-green was verified **from git history**, not asserted: the branch was checked out at
`9d3ca22` in a detached worktree and the suite run there.

```
at 9d3ca22 (tests only):   63 tests completed, 56 failed
failure type, all 56:      kotlin.NotImplementedError   (0 compilation errors)
at 84a6036 (HEAD):         63 tests, 0 failures
```

Every test file was introduced at `9d3ca22` or earlier; `3385743` (`feat:`) and `84a6036` (`fix:`)
touch **no** file under `app/src/test/`.

| AC | Test(s) | File | Red before impl? |
|----|---------|------|------------------|
| AC-01 | `AC-01 the catalog emits Loading first while the popular videos request is in flight` | `CatalogViewModelTest` | yes |
| AC-02 | `AC-02 the catalog exposes one item per video with thumbnail author and formatted duration`, `AC-02 an empty page produces empty content rather than an error` | `CatalogViewModelTest` | yes (2/2) |
| AC-02 | `AC-02 seven seconds renders as 0-07 with the seconds zero padded`, `AC-02 ninety five seconds renders as 1-35` | `DurationFormatterTest` | yes (2/2) |
| AC-03 | `AC-03 a failing catalog surfaces the typed error`, `AC-03 retry moves the catalog from Error through Loading to Content` | `CatalogViewModelTest` | yes (2/2) |
| AC-04 | `AC-04 the detail route carries the video id and nothing else` | `RouteTest` | **no — green from the start** (`Route.kt` is pre-existing scaffolding) |
| AC-05 | `AC-05 the detail emits Loading first while the request is in flight` | `DetailViewModelTest` | yes |
| AC-06 | `AC-06 the detail exposes author formatted duration and the source resolution`, `AC-06 the displayed resolution is the source one and not that of the played file` | `DetailViewModelTest` | yes (2/2) |
| AC-06 | `AC-06 the minute boundary renders as 0-59 and 1-00 either side`, `AC-06 a zero duration renders as 0-00 rather than as an empty string`, `AC-06 an hour renders as 60-00 because minutes are not capped at sixty` | `DurationFormatterTest` | yes (3/3) |
| AC-07 | `AC-07 the content exposes the playback url of the file the selector returns` | `DetailViewModelTest` | yes |
| AC-08 | `AC-08 a failing detail surfaces the typed error`, `AC-08 retry re-requests the same video id and recovers to Content` | `DetailViewModelTest` | yes (2/2) |
| AC-09 | 8 tests: largest-hd wins, first-hd is *not* returned, uhd rejected under the cap, determinism, order independence, captured 5-file payload, unknown tier ranks below sd, id tie-break | `SelectPlaybackFileTest` | yes (8/8) |
| AC-10 | 5 tests: lone sd, smallest uhd fallback, empty list → null, no mp4 → null, non-mp4 discarded | `SelectPlaybackFileTest` | yes (5/5) |
| AC-10 | `AC-10 a video with no playable file becomes an error state instead of a blank player`, `AC-10 a video whose files are all non mp4 becomes an error state` | `DetailViewModelTest` | yes (2/2) |
| AC-11 | 15 tests, one per row of the failure table (401/403/404/400/429×3/500/503/418, UnknownHost, ConnectException, SocketTimeout, truncated JSON, "no exception escapes") | `PexelsErrorMapperTest` | yes (15/15) |
| AC-11 | `every VideoError variant resolves to a non zero string resource`, `no two VideoError variants share the same string resource`, `the same variant always maps to the same resource regardless of its payload` | `VideoErrorMessageTest` | yes (3/3) |
| AC-11 | `the domain layer never references R` | `VideoErrorMessageTest` | green by design (architecture guard, source scan) |
| AC-12 | `the popular videos payload parses into the paginated wrapper`, `the detail payload parses as a bare video object with no wrapper`, `a payload with null full_res and avg_color and an empty tags list parses`, `an unknown extra JSON field does not break deserialization`, `a parsed video dto maps onto the domain model` | `PexelsApiParsingTest` | yes (5/5) |
| AC-12 | `an error body that omits message parses with a null message`, `the real 400 error body parses and keeps its code` | `PexelsApiParsingTest` | green by design (`PexelsErrorDto` is a pure `@Serializable` declaration, no `TODO()`) |
| AC-13 | `the popular request carries the Authorization header with the configured key`, `the detail request carries the header and hits the doubled videos segment` | `PexelsApiParsingTest` | yes (2/2) |
| AC-13 | `the api key is never written into a production source file` | `PexelsApiParsingTest` | green by design (source-scan guard) |

## Known gaps — disclosed

- **`app/src/androidTest/` is empty.** `spec.md` deferred five UI-bound clauses to
  `CatalogNavigationTest` and `VideoDetailScreenTest`; neither was written. Uncovered by automation:
  the row *rendering* (AC-02), the retry *button* being on screen (AC-03, AC-08), the navigation
  *act* (AC-04), and the Media3 surface / "no external Intent" clause (AC-07).
- **AC-04 is the only AC with no red-before-green evidence and no behavioural test.** `RouteTest`
  proves the route serializes to `{"videoId":6963395}` and nothing more.
- **`VideoRepositoryImpl` has no test.** Its `try/catch` and the deliberate `CancellationException`
  re-throw are the boundary that AC-11 depends on, and they are untested.
- **The Koin graph has no smoke test**, although `plan.md` §3 promised one and `koin-test-junit4` is
  on the classpath.
- **A video with no playable rendition maps to `VideoError.Unknown`** with a hard-coded description,
  because the sealed model has no "nothing to play" variant. The user sees the generic
  "Something went wrong." message. Documented in `DetailViewModel`; a dedicated variant is the fix.
- **`PreviewVideoDetailContent` renders `VideoDetailContent(Content)`, which builds a real
  `ExoPlayer`.** That preview is likely to fail or hang in the Android Studio renderer.
- **`app/build.gradle.kts` contains a hard-coded Pexels key** as a documented fallback when
  `local.properties` is absent. The AC-13 source-scan guard only scans `src/main/**.kt`, so it does
  not catch this by design. The key is the one published in the exercise brief itself.
- **ViewModels use `MutableStateFlow` + `asStateFlow()`**, not the
  `stateIn(viewModelScope, WhileSubscribed(5_000), initial)` pattern that `CLAUDE.md` §6 mandates.
  Defensible (there is no cold upstream flow to share), but it is a documented-vs-implemented drift.

## Platforms affected

**Android only.** Single `:app` module, `minSdk` 26 / `targetSdk` 37, AGP 9.2.1, Gradle 9.6.1,
Java 17, Compose BOM 2026.06.01. No KMP, no `expect`/`actual`, no iOS/desktop/web target.
`INTERNET` permission already present. No Firebase in this project.

**i18n**: all user-facing strings are in `app/src/main/res/values/strings.xml` (English, the
interviewers' language) and reached with `stringResource`. **Verified**: no hardcoded user-facing
literal in any composable. One distinct message per `VideoError` variant.

## Manual verification (physical device + emulator)

- Catalog loads real Pexels data with thumbnails, durations and authors — emulator and physical device.
- Navigation to detail works and carries the id.
- **Playback works on a physical device** (`OMX.qcom.video.decoder.avc`, 0 playback errors, real
  frame rendered).
- **Playback fails on the emulator**: `c2.goldfish.h264.decoder` cannot handle the 1080p stream even
  though `format_supported=YES`. That is an emulator soft-decoder limit, not an app defect — and it
  is exactly what `84a6036` addresses: the failure now surfaces as a retryable overlay instead of an
  endless spinner.

## Commits

| Commit | |
|---|---|
| `9556895` | `docs(spec): add spec 001 video catalog with 13 acceptance criteria` |
| `2e3e9f2`, `147ebd3`, `daa1d55` | `docs(plan):` technical plan and two corrections |
| `9d3ca22` | `test: add red tests for all 13 acceptance criteria of spec 001` — **56 red** |
| `3385743` | `feat: implement the video catalog, detail and in-app playback` |
| `84a6036` | `fix(player): surface playback failures instead of an endless spinner` |
