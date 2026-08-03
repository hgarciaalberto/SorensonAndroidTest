# Plan 001: Video Catalog and In-App Playback

> Spec: `specs/001-video-catalog/spec.md` (13 acceptance criteria, all gate questions resolved)
> Branch: `feature/001-video-catalog`, based on `practice/video-catalog` — **not** `develop`.

---

## 1. Technical approach

Clean Architecture in three layers inside the single `:app` module. The organising principle is
**push everything hard to test down into pure Kotlin, and keep everything Android-shaped thin**.

```
ui          Compose + ViewModels. Owns the ExoPlayer lifecycle. Only layer that imports R.
  ↓ depends on
domain      Models, sealed VideoError/AppResult, repository INTERFACE, pure functions.
  ↑ implemented by                                    ← zero Android imports, zero R
data        Retrofit/OkHttp, DTOs, mappers, repository implementation.
```

Three decisions carry most of the weight:

**a) `Throwable` never escapes `data`.** The repository returns `AppResult<T>`, so the only way the
UI can learn about a failure is a `VideoError` variant. That is what makes AC-11 testable as a
table rather than as scattered try/catch assertions, and it means the UI has no `catch` blocks.

**b) ExoPlayer lives in the composable, never in the ViewModel.** The ViewModel's entire
contribution to playback is exposing a `playbackUrl: String` (AC-07). The player is created and
released in a `DisposableEffect`. Consequence: **every ViewModel is constructible in a plain JVM
test** with a hand-written fake repository — no Robolectric, no instrumentation, no `Context`.
This is the single constraint that makes criterion #4 of the brief (unit tests) cheap to satisfy.

**c) The hard logic is pure.** `selectPlaybackFile` and the duration formatter take data classes
and return data classes. The riskiest logic in the feature (AC-09/AC-10, the duplicate-quality
trap) is therefore the cheapest thing in the codebase to test exhaustively.

### Where the Android/Kotlin boundary sits

| Layer | May import | Must not import |
|---|---|---|
| `domain` | kotlin stdlib only | `android.*`, `androidx.*`, `retrofit2.*`, `R` |
| `data` | retrofit, okhttp, kotlinx.serialization | `androidx.compose.*`, `R` |
| `ui` | compose, media3, coil, koin, `R` | `retrofit2.*`, DTO types |

`PexelsErrorMapper` is the one place that knows about HTTP status codes; `VideoErrorMessage` in
`ui` is the one place that knows about string resources.

---

## 2. Files to create, by layer

*(Android has no source sets in the KMP sense — the `commonMain`/`androidMain` split in the
harness template does not apply. Grouping is by architectural layer.)*

### `domain/` — pure Kotlin, no Android
| File | Contents | ACs |
|---|---|---|
| `model/Video.kt` | `Video(id, width, height, durationSeconds, thumbnailUrl, author, files)` | 02, 06 |
| `model/VideoFile.kt` | `VideoFile(id, quality, fileType, width, height, link)` | 07, 09 |
| `model/VideoQuality.kt` | `enum SD/HD/UHD/UNKNOWN` + tier ordering | 09 |
| `model/Author.kt` | `Author(id, name, url)` | 02, 06 |
| `util/AppResult.kt` | sealed `Success`/`Failure` | all |
| `util/VideoError.kt` | the 9-variant sealed interface | 11 |
| `util/DurationFormatter.kt` | `Int → "m:ss"` | 02, 06 |
| `usecase/SelectPlaybackFile.kt` | the 7-rule selector | 09, 10 |
| `repository/VideoRepository.kt` | interface, returns `AppResult` | all |

### `data/` — network only, no persistence in this spec
| File | Contents | ACs |
|---|---|---|
| `remote/dto/*.kt` | `PexelsPageDto`, `VideoDto`, `VideoFileDto`, `VideoUserDto`, `VideoPictureDto`, `PexelsErrorDto` (**`message` optional**) | 12 |
| `remote/PexelsApi.kt` | `popular(page, perPage)` → wrapper; `video(id)` → **bare object** | 12 |
| `remote/ApiKeyInterceptor.kt` | `Authorization` header from `BuildConfig` | 13 |
| `remote/PexelsErrorMapper.kt` | `Throwable`/`HttpException` → `VideoError`, reads `x-ratelimit-reset` | 11 |
| `remote/mapper/VideoMapper.kt` | DTO → domain, tolerates `null`/`[]` | 12 |
| `repository/VideoRepositoryImpl.kt` | wraps calls in `runCatching` → `AppResult` | all |

### `ui/`
| File | Contents | ACs |
|---|---|---|
| `screens/catalog/CatalogUiState.kt` | sealed `Loading`/`Content`/`Error` | 01, 02, 03 |
| `screens/catalog/CatalogViewModel.kt` | `StateFlow`, `load()`, `retry()` | 01, 02, 03 |
| `screens/catalog/CatalogScreen.kt` | stateful, `koinViewModel()` + `collectAsStateWithLifecycle()` | 01–03 |
| `screens/catalog/CatalogContent.kt` | stateless + `@Preview` per state | 01–03 |
| `screens/detail/DetailUiState.kt` | sealed, `Content` carries `playbackUrl` | 05–08 |
| `screens/detail/DetailViewModel.kt` | takes `videoId: Int` as a constructor parameter | 05–08 |
| `screens/detail/VideoDetailScreen.kt` / `VideoDetailContent.kt` | stateless + previews | 05–08 |
| `components/VideoRow.kt` | thumbnail (Coil) + duration + author, 48dp min target | 02 |
| `components/ErrorRetry.kt` / `LoadingIndicator.kt` | shared states | 03, 08 |
| `player/VideoPlayer.kt` | Media3 `PlayerSurface` in a `DisposableEffect` | 07 |
| `VideoErrorMessage.kt` | `VideoError → @StringRes` — the only R-aware mapping | 11 |

### Modified
`navigation/AppNavHost.kt` (replace the two placeholders) · `di/Modules.kt` ·
`res/values/strings.xml` · `SorensonApp.kt` (Coil image loader on the shared OkHttp client).

---

## 3. Koin wiring

Three modules, appended to the existing `appModules` list in `di/Modules.kt`.

```kotlin
// di/NetworkModule.kt
single { HttpLoggingInterceptor().apply { level = if (BuildConfig.DEBUG) BODY else NONE } }
single { ApiKeyInterceptor(BuildConfig.PEXELS_API_KEY) }
single { OkHttpClient.Builder().addInterceptor(get<ApiKeyInterceptor>())
             .addInterceptor(get<HttpLoggingInterceptor>()).build() }          // shared with Coil
single { Json { ignoreUnknownKeys = true } }                                    // AC-12
single {
    Retrofit.Builder().baseUrl(BuildConfig.PEXELS_BASE_URL).client(get())
        .addConverterFactory(get<Json>().asConverterFactory("application/json".toMediaType()))
        .build()
}
single { get<Retrofit>().create(PexelsApi::class.java) }

// di/DataModule.kt
singleOf(::PexelsErrorMapper)
singleOf(::VideoRepositoryImpl) bind VideoRepository::class

// di/PresentationModule.kt
factoryOf(::SelectPlaybackFile)
viewModelOf(::CatalogViewModel)
viewModelOf(::DetailViewModel)
```

**Koin is deliberately absent from the unit tests.** Constructor injection means
`CatalogViewModel(FakeVideoRepository())` is enough — no `startKoin`, no test module graph. The
one Koin-aware check is a `checkModules()`-style smoke test that the graph resolves.

### Correction: `DetailViewModel` takes `videoId`, not a `SavedStateHandle`

This plan originally said the detail ViewModel would read its id from
`SavedStateHandle.toRoute<Route.VideoDetail>()`. That was **wrong** and is corrected above.

`toRoute()` on a `SavedStateHandle` pulls `Bundle` and the navigation runtime into the ViewModel,
which makes it un-constructible in a plain JVM test and forces Robolectric — directly
contradicting §1b, the constraint the whole test strategy rests on. The id is therefore an
ordinary constructor parameter, injected by Koin with `parametersOf(videoId)`.

AC-04 is unaffected: it requires the *destination* to read `toRoute<Route.VideoDetail>()`, and the
nav graph still does exactly that before handing the plain `Int` to the ViewModel. The framework
coupling stays in the navigation layer, where it belongs.

### Note: the Retrofit 3 converter, and a `javap` trap worth remembering

Use `json.asConverterFactory("application/json".toMediaType())`, imported from
`retrofit2.converter.kotlinx.serialization`. Retrofit 3 ships this first-party, so the third-party
`com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter` is not needed.

An earlier revision of this plan claimed that extension did **not** exist and that
`KotlinSerializationConverterFactory.create(...)` had to be called instead. **That was wrong**, and
the way it went wrong is instructive. Inspecting the 3.0.0 jar with `javap` shows only:

```
retrofit2.converter.kotlinx.serialization.KotlinSerializationConverterFactory
    static Converter.Factory create(StringFormat, MediaType)
```

There is no `asConverterFactory` in that output — because the source declares a Kotlin extension
`StringFormat.asConverterFactory(MediaType)` inside a file facade annotated `@JvmName("create")`.
`javap` reports the **JVM** name, never the Kotlin one. Both names are the same function: Kotlin
callers write `asConverterFactory`, Java callers write `create`.

**Lesson:** `javap` is authoritative for the JVM surface but silently misleading for Kotlin
extensions, `@JvmName`, default arguments and inline functions. To check a Kotlin API, compile
against it — which is exactly what caught this: `PexelsErrorMapperTest` uses `asConverterFactory`
and compiles.

---

## 4. Platform impact and i18n

- **Android only.** No iOS/web/desktop targets exist; no `expect/actual` anywhere.
- **`minSdk` 26** — Media3 1.10.1 and Compose both support it; nothing here needs a higher floor.
- **`INTERNET` permission** already added in Phase 0.
- **i18n:** every user-facing string goes to `res/values/strings.xml` in English, including one
  distinct message per `VideoError` variant (AC-11). No literal in any composable. Instrumented
  tests assert via `activity.getString(R.string.x)`.
- **Configuration change:** the player is recreated on rotation via the `DisposableEffect` key;
  playback position restoration is explicitly out of scope for spec 001.

---

## 5. Ordered task breakdown

Ordered so each step is independently verifiable and the pure logic lands first.

| # | Task | ACs | Depends on |
|---|---|---|---|
| T1 | `domain` models + `AppResult` + `VideoError` | all | — |
| T2 | `DurationFormatter` + `SelectPlaybackFile` (pure) | 02, 06, 09, 10 | T1 |
| T3 | DTOs for both shapes + optional `message`; `PexelsApi` | 12 | — |
| T4 | `ApiKeyInterceptor` + `PexelsErrorMapper` (incl. `x-ratelimit-reset`) | 11, 13 | T1, T3 |
| T5 | `VideoMapper` + `VideoRepository` interface + impl | 12, all | T1–T4 |
| T6 | Koin network/data/presentation modules → `appModules` | — | T5 |
| T7 | `VideoErrorMessage` + all strings | 11 | T1 |
| T8 | Catalog: UiState, ViewModel, Screen, Content, `VideoRow` | 01, 02, 03 | T5, T6, T7 |
| T9 | Detail: UiState, ViewModel, Screen, Content | 05, 06, 08 | T5, T6, T7 |
| T10 | `VideoPlayer` — Media3 `PlayerSurface` + `DisposableEffect` | 07 | T9 |
| T11 | Wire both destinations into `AppNavHost`, drop placeholders | 04 | T8, T9 |

**T1–T5 and T7 carry every JVM-testable AC.** If the 60-minute clock ran out at T7, the exercise
would still demonstrate the whole architecture, the sealed error model and the full unit-test
suite — only the UI would be missing. That is the intended prioritisation order for the live run.

---

## 6. Test strategy for `/test` (red first)

| Test file | ACs | Technique |
|---|---|---|
| `domain/SelectPlaybackFileTest` | 09, 10 | pure, incl. the duplicate-quality ordering trap |
| `domain/DurationFormatterTest` | 02, 06 | pure, boundaries `0`, `7`, `59`, `60`, `95`, `3600` |
| `data/remote/PexelsErrorMapperTest` | 11 | MockWebServer: 401/403/404/400/429/500/503/418 + IO/timeout/bad JSON |
| `data/remote/PexelsApiParsingTest` | 12, 13 | MockWebServer + **fixtures captured from the real API** |
| `ui/catalog/CatalogViewModelTest` | 01, 02, 03 | Turbine + fake repo |
| `ui/detail/DetailViewModelTest` | 05, 06, 07, 08, 10 | Turbine + fake repo |
| `ui/VideoErrorMessageTest` | 11 | every variant → distinct non-zero resource id |
| `navigation/RouteTest` | 04 | already present, extended |
| `androidTest/CatalogNavigationTest` | 02, 04, 07 | `createAndroidComposeRule<MainActivity>()` |

Fixtures were already captured from the live API during research and will be committed under
`app/src/test/resources/fixtures/` so parsing tests fail if the real contract drifts.

**Definition of red:** every test must fail because production code is missing, never because the
test itself does not compile.

---

## 7. Risks

| Risk | Mitigation |
|---|---|
| Media3 `PlayerSurface` is `@UnstableApi` | Expected for Media3; `@OptIn(UnstableApi::class)`. Build already verified to compile against Compose BOM 2026.06.01. |
| Emulator video playback can be flaky/soft-decoded | Verify on the emulator *and* screenshot a real playing frame; do not assert playback in an instrumented test |
| Retrofit 3 converter API differs from Retrofit 2 | Verify the `asConverterFactory` signature at first compile rather than assuming |
| Pexels rate limit (25 000/mo) | Tests use MockWebServer, never the live API; only manual verification hits the network |
