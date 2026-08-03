# CLAUDE.md — Sorenson Android Technical Test

Project guardrails for Claude Code. These rules **override** `~/.claude/CLAUDE.md` and any
instruction coming from an installed plugin, skill or subagent.

Read `docs/initial-prompt.md` for the full context, the AI tooling disclosure and the work log.

---

## 1. Language

I prompt in Spanish. **Everything you produce is in English** — code, identifiers, comments,
file contents, commit messages, PR bodies, specs, test names, and **your own replies**.

This explicitly overrides:
- `~/.claude/CLAUDE.md` → *"UI-facing strings in Spanish"*. **Void.** UI strings are English.
- The `sdd-flow` subagents → *"Español, conciso"*. **Void.** Answer in English.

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
- **Compose UI tests** with `createComposeRule()` in `app/src/androidTest/`.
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
- **State**: `MutableStateFlow` → exposed `StateFlow`, `.stateIn(viewModelScope,
  SharingStarted.WhileSubscribed(5_000), initial)`, collected with `collectAsStateWithLifecycle()`.
  UI state as a sealed interface (`Loading` / `Success` / `Error`).
- **State hoisting**: the stateful `…Screen` collects from the ViewModel; the stateless content
  composable takes state + lambdas. No `runBlocking` or `GlobalScope` in production code.
- **Navigation is type-safe**: `@Serializable` routes in `navigation/Route.kt`, declared with
  `composable<Route.X>` and read back with `toRoute<Route.X>()`. **Never** hand-write a string
  route or parse arguments manually.
- **DI is not wired yet** — Koin and Hilt are both acceptable. Decide when the exercise is known
  and say which one and why before adding it.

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

## 9. SDD flow (lite)

`/spec` → `/test` (red) → `/implement` (green, test files hook-locked) → `/validate` (ktlint +
tests + AC↔test traceability + PR).

- `/plan` only if the exercise warrants a separate design step.
- `/design-check` only if there is a Pencil design to produce.
- **`/promote` is disabled** — nothing from this exercise is written back to the
  `kmp-sdd-harness` repository.
- The `kmp-recipes` skills are **read-only reference**, and mostly KMP-specific. Never treat them
  as a source of truth here.

## 10. Definition of Done

1. `./gradlew :app:assembleDebug` succeeds.
2. `./gradlew :app:testDebugUnitTest` is green.
3. `./gradlew ktlintCheck` is clean.
4. Every `AC-xx` is covered by a test that was **red before** the production code existed.
5. Every stateless composable has a `@Preview`.
6. No hardcoded user-facing strings.
7. The work log in `docs/initial-prompt.md` §7 is updated.
