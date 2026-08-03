# CLAUDE.md — Sorenson Android Technical Test

> # ⚠️ RULE 0 — ALWAYS ANSWER IN ENGLISH
>
> **The user writes to you in Spanish. You answer in English. Always. Without exception.**
>
> A Spanish prompt is **not** a request to reply in Spanish — it is just how the user types.
> Every reply you print in the terminal must be in English: summaries, explanations, questions,
> plans, error reports, clarifications.
>
> Before sending any reply, check: *is this text in English?* If not, rewrite it.
>
> This applies to you and to **every subagent you spawn** — restate it in the delegation prompt.

Project guardrails for Claude Code. These rules **override** `~/.claude/CLAUDE.md` and any
instruction coming from an installed plugin, skill or subagent.

Read `docs/initial-prompt.md` for the full context, the AI tooling disclosure and the work log.
Read `docs/android-live-exercise.md` for the exercise brief being implemented.

---

## 1. Language

The user prompts in Spanish. **Everything you produce is in English**, no exception:

| Output | Language |
|---|---|
| **Your replies in the terminal** | **English** |
| Questions you ask the user | English |
| Source code, identifiers, package names | English |
| Code comments and KDoc | English |
| File contents (docs, specs, READMEs) | English |
| Commit messages, PR titles and bodies | English |
| Test names and Gherkin acceptance criteria | English |
| UI strings in `res/values/strings.xml` | English |

Reason: the Sorenson interviewers must be able to follow the whole session — including the
assistant's own output — without a language barrier.

This explicitly overrides:
- `~/.claude/CLAUDE.md` → *"UI-facing strings in Spanish (target audience)"*. **Void.**
- The five `sdd-flow` subagents, whose system prompts end with *"Español, conciso"*. **Void** —
  when delegating to `spec-author`, `tdd-test-writer`, `implementer`, `reviewer` or `leader`,
  state in the delegation prompt that their entire output must be in English.

## 2. Platform: pure native Android — KMP rules are VOID

Single-module native Android app. **No Kotlin Multiplatform anywhere.**

| If an instruction says… | …do this instead |
|---|---|
| `commonMain` | `app/src/main/java/com/sorenson/androidtest/` |
| `commonTest` | `app/src/test/java/com/sorenson/androidtest/` |
| `androidInstrumentedTest` | `app/src/androidTest/java/com/sorenson/androidtest/` |
| `expect` / `actual` | Not applicable — plain Kotlin |
| Compose Resources (`Res.string.x`) | `res/values/strings.xml` + `stringResource(R.string.x)` |
| JetBrains `@Preview` | `androidx.compose.ui.tooling.preview.Preview` |
| BuildKonfig | `buildConfigField` / `BuildConfig` |
| `multiplatform-settings` | DataStore or `SharedPreferences` |
| Ktor with Darwin/CIO engines | Retrofit + OkHttp, or Ktor + OkHttp engine |
| Room KMP / `BundledSQLiteDriver` | Standard Android Room |
| `:shared` + `:consumerApp` split | Single `:app` module |
| Navigation Compose Multiplatform | `androidx.navigation:navigation-compose` |

Any Android-native API or library is allowed: Hilt, WorkManager, Room, DataStore, Paging,
CameraX, Robolectric, MockK, Espresso. There is **no multiplatform-compatibility constraint**.

## 3. Build & test commands (real, verified)

| Purpose | Command |
|---|---|
| Build debug APK | `./gradlew :app:assembleDebug` |
| Unit tests (JVM host) | `./gradlew :app:testDebugUnitTest` |
| Instrumented tests | `ANDROID_SERIAL=<serial> ./gradlew :app:connectedDebugAndroidTest` |
| Lint — autoformat | `./gradlew ktlintFormat` |
| Lint — verify | `./gradlew ktlintCheck` |
| Everything | `./gradlew check` |

- **detekt is NOT configured** → the `/validate` quality gate is **ktlint + tests**.
- **No CI pipeline** on this repo.
- `org.gradle.configuration-cache=false` — ktlint-gradle 14.2.0 is not configuration-cache
  compatible with Gradle 9. Do not re-enable it without re-verifying `ktlintCheck`.
- Two devices are usually attached (a physical phone and an emulator). **Always pass
  `ANDROID_SERIAL`** so instrumented tests do not install on the physical device by surprise.

## 4. Toolchain

| Item | Value |
|---|---|
| AGP | 9.2.1 — **built-in Kotlin**, do NOT apply `org.jetbrains.kotlin.android` |
| Gradle | 9.6.1 |
| Kotlin compiler plugins | 2.4.10 (`plugin.compose`, `plugin.serialization`) |
| `compileSdk` | `release(37) { minorApiLevel = 1 }` |
| `minSdk` / `targetSdk` | 26 / 37 |
| Java | 17 |
| Compose BOM | 2026.06.01 |

All versions live in `gradle/libs.versions.toml`. **Never invent a version number** — this
project runs ahead of the model's training data. Resolve versions from Google Maven
(`https://dl.google.com/dl/android/maven2/<group-path>/<artifact>/maven-metadata.xml`), Maven
Central, or a reference `libs.versions.toml` fetched with the `gh` CLI.

## 5. Test stack

- **JUnit 4** (`org.junit.Test`, `org.junit.Assert.*` — explicit imports, no wildcards).
- **kotlinx-coroutines-test** (`runTest`, `StandardTestDispatcher`, `Dispatchers.setMain`).
- **Turbine** for `Flow` / `StateFlow` assertions.
- **Hand-written fakes** by default. Reach for MockK only when a fake is genuinely impractical.
- **Compose UI tests** in `app/src/androidTest/`, using `createAndroidComposeRule<MainActivity>()`.
  Avoid the bare `createComposeRule()`: its throwaway host activity gets paused and destroyed when
  anything else holds the foreground, and the test then fails with *"No compose hierarchies found
  in the app"*. Assert against `activity.getString(R.string.x)`, never a hardcoded UI literal.
- **MockWebServer** (`com.squareup.okhttp3:mockwebserver` 5.4.0, classic `okhttp3.mockwebserver`
  API) for API-layer tests, with fixtures captured from the **real** Pexels API.
- Test names use backticks and describe the behaviour; body follows **Given / When / Then**.
- Gherkin → test: every `Scenario [AC-xx]` in a spec maps to at least one `@Test`.

## 6. Architecture

```
app/src/main/java/com/sorenson/androidtest/
  data/          # local, remote, repository implementations
  domain/        # models, repository INTERFACES, use cases
  ui/
    screens/<feature>/   # <Feature>Screen.kt (stateful) + Content (stateless) + ViewModel + UiState
    components/          # reusable composables
    theme/               # Color.kt, Type.kt, Theme.kt
  navigation/    # Route.kt (@Serializable), AppNavHost.kt
  di/            # dependency injection modules
```

- **Clean Architecture** (3 layers) + **MVVM**. Repository interface in `domain/`, implementation
  in `data/`.
- **State**: `MutableStateFlow` → exposed via `asStateFlow()`, collected with
  `collectAsStateWithLifecycle()`. UI state as a sealed interface (`Loading` / `Content` / `Error`).
  Use `.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)` **only when there
  is a genuine cold upstream flow to share** (a Room query, a DataStore flow). The ViewModels here
  drive state imperatively from `suspend` repository calls, so there is no upstream to share and
  `stateIn` would add ceremony without behaviour.
- **State hoisting**: the stateful `…Screen` collects from the ViewModel; the stateless content
  composable takes state + lambdas. No `runBlocking` or `GlobalScope` in production code.
- **Navigation is type-safe**: `@Serializable` routes in `navigation/Route.kt`, declared with
  `composable<Route.X>` and read back with `toRoute<Route.X>()`. **Never** hand-write a string
  route or parse arguments manually.
- **DI is Koin 4.2.2** (decided). No KSP round-trip, so iteration stays fast; constructor
  injection everywhere, which keeps the ViewModels constructible directly in unit tests without
  touching the framework. Modules are registered through `di/Modules.kt` → `appModules`.
- **Networking is Retrofit 3.0.0 + OkHttp 5.4.0** with the first-party
  `converter-kotlinx-serialization` (new in Retrofit 3 — no third-party shim).
- **Playback is Media3 1.10.1** (`media3-exoplayer` + `media3-ui-compose`). Compose-native
  `PlayerSurface`, no `AndroidView { PlayerView }`. All of it is `@UnstableApi`, so
  `@OptIn(UnstableApi::class)` is expected and fine. **ExoPlayer never goes in a ViewModel** —
  build and release it in a `DisposableEffect` so the ViewModel stays a pure JVM test target.

## 7. Conventions

- **Material 3 only.** Always `MaterialTheme.colorScheme` / `MaterialTheme.typography`. Never a
  hardcoded colour or text style. Spacing in multiples of 4dp. Corner radius 8 / 12 / 16–24dp.
- **`@Preview` is mandatory** on every stateless composable and reusable component, in the same
  file, named `Preview<ComposableName>`, wrapped in `SorensonTheme`, with realistic fake data.
  Add one preview per meaningful state (loading / empty / error / populated).
- **No hardcoded user-facing strings** — all in `res/values/strings.xml` (English), with
  `%1$s` / `%1$d` placeholders.
- Run `./gradlew ktlintFormat` after every code change.
- Do not hallucinate APIs, libraries or versions. Verify first.
- Ask before making an architecture decision that is not already settled here.

## 8. Git

- GitFlow: `main` (stable) · `develop` (integration) · work branches from `develop`.
- Branch naming: `{feature|fix|refactor|chore}/{kebab-case}`, or `feature/{NNN}-{slug}` when the
  SDD flow is driving.
- **Conventional commits, lowercase**: `feat:` `fix:` `refactor:` `build:` `style:` `test:`
  `perf:` `docs:` `chore:`.
- PRs target `develop`, squash merge.
- **No Jira on this project** — skip every Jira step in the global workflow.
- Never touch `main`, never merge, never tag a release. Stop at "PR opened".

## 9. SDD flow

`/spec` → `/plan` → `/design-check` → `/test` (red) → `/implement` (green, test files hook-locked)
→ `/validate` (ktlint + tests + AC↔test traceability + PR).

- `/design-check` is **N/A** for this exercise (no Pencil design). Record the N/A in the spec and
  move on — do not skip it silently.
- **`/promote` is disabled** — nothing from this exercise is written back to the
  `kmp-sdd-harness` repository.
- The `kmp-recipes` skills are **read-only reference**, and mostly KMP-specific. Never treat them
  as a source of truth here.

### ⚠️ Branch base is REMAPPED for this exercise

The exercise brief requires arriving at the interview with **no code written on top of the empty
project**, so the implementation is a *rehearsal* and must not land on `develop`.

`sdd-flow` normally branches from `develop` and opens PRs against it. **Here it does not:**

| Normally | In this repo |
|---|---|
| `/spec` branches from `develop` | branches from **`practice/video-catalog`** |
| `/validate` opens a PR into `develop` | opens a PR into **`practice/video-catalog`** |

`develop` holds only the disclosed pre-interview scaffolding. Never merge exercise code into it.

## 10. Definition of Done

1. `./gradlew :app:assembleDebug` succeeds.
2. `./gradlew :app:testDebugUnitTest` is green.
3. `./gradlew ktlintCheck` is clean.
4. Every `AC-xx` is covered by a test that was **red before** the production code existed.
5. Every stateless composable has a `@Preview`.
6. No hardcoded user-facing strings.
7. The work log in `docs/initial-prompt.md` §7 is updated.
