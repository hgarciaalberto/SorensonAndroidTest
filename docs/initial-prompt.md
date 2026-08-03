# Sorenson Android Technical Test — Claude Code Initial Prompt & AI Tooling Disclosure

**Author:** Alberto H. García (`hgarciaalberto`) · **Date:** 2026-08-03 · **Repo:** `hgarciaalberto/SorensonAndroidTest`

This document has **two purposes**:

1. **The kickoff prompt** I paste into Claude Code the moment the exercise is handed over
   (section 6).
2. **A transparency disclosure for the Sorenson interviewers**: exactly which AI tooling is
   configured on my machine, what each piece does, what was prepared *before* the interview,
   and a live work log so you can follow every step of the process (sections 2, 4, 5 and 7).

Nothing here is hidden tooling. If any part of this setup should be disabled for the purposes of
the evaluation, tell me and I will turn it off before we start.

---

## 0. Language rule (non-negotiable)

I will type my prompts to Claude **in Spanish**, because it is my first language and it is faster
for me under time pressure.

**Everything else is in English**, without exception:

- Source code, identifiers, package names
- Code comments and KDoc
- File contents (specs, docs, READMEs, this file)
- Commit messages and PR titles/bodies
- Test names and Gherkin acceptance criteria
- **Claude's own replies in the terminal**

This rule **overrides**:

- My global `~/.claude/CLAUDE.md`, which states *"UI-facing strings in Spanish (target audience)"*
  → **void here**. All UI strings are English.
- The `sdd-flow` plugin subagents, whose system prompts end with *"Español, conciso"*
  → **void here**. They must answer in English.

Rationale: the interviewers must be able to follow the entire process — including the AI's
reasoning and output — without a language barrier.

---

## 1. Project baseline (audited 2026-08-03)

The repository was generated from the Android Studio template and contains **one commit**.

| Item | Value |
|---|---|
| AGP | `9.2.1` |
| Gradle wrapper | `9.6.1` |
| `compileSdk` | `release(37) { minorApiLevel = 1 }` (new AGP 9 DSL) |
| `minSdk` / `targetSdk` | `26` / `37` |
| Java source/target | `VERSION_11` |
| `namespace` / `applicationId` | `com.sorenson.androidtest` |
| Production deps | `androidx.appcompat`, `androidx.core:core-ktx`, `com.google.android.material` (Views stack) |
| Test deps | JUnit `4.13.2`, Espresso `3.7.0`, `androidx.test.ext:junit 1.3.0` |
| UI toolkit | **None yet** — no Jetpack Compose |
| Branches | `main`, `feature/claude-setup` (no `develop`) |

### Known gaps in the generated skeleton

| # | Gap | Impact |
|---|---|---|
| 1 | `AndroidManifest.xml` declares `<application>` with **no `<activity>`** → there is no `MainActivity` | The app cannot launch |
| 2 | `settings.gradle.kts` → `rootProject.name = "Sorenson Android(Test"` (stray parenthesis) | Cosmetic but sloppy |
| 3 | Java 11 | Too old for a modern Compose stack; needs 17 |
| 4 | No ktlint / detekt | No lint gate; my own standard requires ktlint |
| 5 | No project-level `CLAUDE.md` and no `.claude/` directory | Claude has no project guardrails |

---

## 2. Repository preparation done BEFORE the interview

I prepared the repo in **two clearly separated branches** so you can tell apart *tooling/setup*
from *actual exercise code*. No business logic was written in advance — I do not know the
exercise yet.

### Stage A — `feature/claude-setup`
Adds **this document only**. No production code, no dependency changes.

### Stage B — `chore/project-scaffolding` (branched on top of Stage A)
Platform-neutral scaffolding that any modern Android exercise would need, so that interview time
is spent on the actual problem instead of plumbing. **No business logic** — the demo screens exist
only to prove the navigation wiring and will be replaced by the exercise.

| # | Change | Status |
|---|---|---|
| 1 | `develop` branch created from `main` (GitFlow) | done |
| 2 | `rootProject.name` fixed → `SorensonAndroidTest` | done |
| 3 | Java 11 → 17 | done |
| 4 | ktlint (`org.jlleitschuh.gradle.ktlint` 14.2.0) + `.editorconfig` | done |
| 5 | Compose compiler + `kotlinx-serialization` plugins (Kotlin 2.4.10) | done |
| 6 | Compose BOM 2026.06.01, Material 3, `activity-compose`, lifecycle-compose, `ui-tooling(-preview)` | done |
| 7 | `MainActivity` (`ComponentActivity` + `enableEdgeToEdge()` + `setContent`) registered in the manifest | done |
| 8 | Material 3 theme: `Color.kt`, `Type.kt`, `Theme.kt` (light + dark + dynamic colour) | done |
| 9 | **Type-safe navigation**: `@Serializable` routes, `composable<Route>`, `toRoute<Route>()`, plus `Home` → `Detail(itemId, title)` demo screens proving argument passing, each with `@Preview` | done |
| 10 | Test stack: JUnit4 + `kotlinx-coroutines-test` + Turbine + `compose-ui-test-junit4`; template example tests replaced by real ones (`RouteTest`, `AppNavHostTest`) | done |
| 11 | Project `CLAUDE.md` with the **Android Guardrails** (real build/test commands, test stack, package layout, English-only rule, "KMP rules are void") | done |

**Two decisions worth flagging:**

- **AGP 9 ships built-in Kotlin**, so `org.jetbrains.kotlin.android` is deliberately *not* applied.
  Only the Compose and serialization compiler plugins are added on top. (Source: the Google
  `agp-9-upgrade` skill, `migrate-to-built-in-kotlin` guide.)
- **`org.gradle.configuration-cache` was turned off.** ktlint-gradle 14.2.0 is not
  configuration-cache compatible with Gradle 9 — its task types serialize a `Project` reference,
  so `ktlintCheck` / `ktlintFormat` fail outright when it is on. This is a single-module project,
  so the configuration phase is cheap. The alternative (dropping the lint gate) was worse.

**Dependency versions are never guessed.** This project runs ahead of the model's training data
(AGP 9.2.1, Gradle 9.6.1, `compileSdk 37.1`), so every version was resolved from Google Maven and
Maven Central metadata at the time of writing, not recalled.

**Verified on this machine:** `assembleDebug` succeeds · `testDebugUnitTest` green (3 tests) ·
`ktlintCheck` clean · `connectedDebugAndroidTest` green on a Pixel 8 Pro emulator (API 37) — the
navigation test proves `Home → Detail("1", "First item")` delivers both arguments to the
destination.

---

## 3. Setup instructions for Claude

### 3.1 This is pure native Android — every KMP rule is VOID

My global configuration and the installed `sdd-flow` / `kmp-recipes` plugins were written for
**Kotlin Multiplatform / Compose Multiplatform** projects. **None of those constraints apply
here.** This is a single-module, pure native Android app.

Apply this translation table whenever a KMP concept appears in any instruction, skill, agent or
recipe:

| KMP concept | What it means in THIS project |
|---|---|
| `commonMain` source set | `app/src/main/java/com/sorenson/androidtest/` |
| `commonTest` source set | `app/src/test/java/com/sorenson/androidtest/` (JVM unit tests) |
| `androidInstrumentedTest` | `app/src/androidTest/java/com/sorenson/androidtest/` |
| `expect` / `actual` | **N/A** — drop the concept, write plain Kotlin |
| Compose Multiplatform Resources (`Res.string.x`) | Android resources: `res/values/strings.xml` + `stringResource(R.string.x)` |
| `@Preview` from JetBrains (`org.jetbrains.compose.ui.tooling.preview`) | `@Preview` from AndroidX (`androidx.compose.ui.tooling.preview`) |
| BuildKonfig | `buildConfigField` / `BuildConfig` |
| `multiplatform-settings` | Jetpack DataStore or `SharedPreferences` |
| Ktor Client (Darwin/CIO engines) | Retrofit + OkHttp, or Ktor with the OkHttp engine — free choice |
| Room KMP + `BundledSQLiteDriver` | Standard Room for Android |
| `:shared` / `:consumerApp` module split | Single `:app` module (extract modules only if the exercise calls for it) |
| Navigation Compose Multiplatform | `androidx.navigation:navigation-compose` |
| Koin `expect val platformModule` | Plain Koin modules, or Hilt |

**Explicitly allowed and encouraged:** any Android-native API or library — Hilt, WorkManager,
Room, DataStore, Paging 3, CameraX, ViewModel/SavedStateHandle, `androidx.compose.*`,
`enableEdgeToEdge()`, Espresso, Robolectric, MockK, Turbine. There is **no "must be
multiplatform-compatible" restriction** in this project.

### 3.2 Coding standards to follow

Follow the conventions used across my public work. Claude has an authenticated `gh` CLI and can
read any of these directly (`gh api repos/<owner>/<repo>/contents/<path>`):

- **`github.com/hgarciaalberto/`** — native Android references: `EchoJournal`, `Snoozeloo`,
  `NewsCompose`, `Municion`.
- **`github.com/apptolast/`** — organisation references: `BaseLogin` (auth + Slots pattern + the
  most complete test suite), `AllergenGuard`, `CheckoutKMP`, `GreenhouseFronts`, `SpainDecides`.

When in doubt about a pattern, **read the reference repo instead of inventing one**.

### 3.3 Architecture & conventions

- **Clean Architecture, 3 layers** + **MVVM** for presentation:
  `data/` (local, remote, repository impls) · `domain/` (models, repository *interfaces*, use
  cases) · `ui/` or `presentation/` (screens, components, theme, navigation) · `di/`
- **Repository pattern**: interface in `domain/repository/`, implementation in
  `data/repository/`. `Flow<T>` for reactive reads, `suspend` for one-shot operations.
- **State**: `MutableStateFlow` → exposed `StateFlow`, `.stateIn(viewModelScope,
  SharingStarted.WhileSubscribed(5_000), initial)`, collected with
  `collectAsStateWithLifecycle()`. UI state as a **sealed interface** (`Loading` / `Success` /
  `Error`).
- **State hoisting**: stateful `…Screen` composable collects from the ViewModel; stateless
  `…Content` composable receives state + lambdas. No `runBlocking` or `GlobalScope` in production.
- **Compose Previews are mandatory** on every stateless composable and every reusable component,
  in the same file, named `Preview<ComposableName>`, wrapped in the project theme, with
  **realistic** fake data. Multiple previews for distinct states (loading / empty / error /
  populated).
- **Material 3 only**: always `MaterialTheme.colorScheme` / `MaterialTheme.typography`, never
  hardcoded colors or text styles. Spacing in multiples of 4dp. Corner radius: 8 / 12 / 16–24dp.
- **No hardcoded user-facing strings** — everything in `res/values/strings.xml` (English), with
  `%1$s` / `%1$d` placeholders for dynamic content.
- **Do not hallucinate APIs or versions.** Verify with the `gh` CLI, Google Maven, or web search.
- **Ask before assuming an architecture decision** rather than improvising.

### 3.4 Git workflow

- **GitFlow, scoped**: `main` (stable) · `develop` (integration, default target) · work branches
  from `develop`.
- Branch naming: `{type}/{kebab-case-description}` — `feature/`, `fix/`, `refactor/`, `chore/`.
  When the SDD flow is driving, the branch is `feature/{NNN}-{slug}` (spec number).
- **Conventional commits, strict lowercase**: `feat:` `fix:` `refactor:` `build:` `style:`
  `test:` `perf:` `docs:` `chore:`.
- PRs target `develop`, **squash merge**, delete the branch afterwards.
- **No Jira on this project** — my global workflow includes a Jira integration step; it is
  **disabled here**. The spec files in `specs/` play that role.
- Claude **never** touches `main`, never merges, never tags a release. It stops at "PR opened".

### 3.5 Definition of Done

A task is done only when **all** of the following hold:

1. `./gradlew assembleDebug` succeeds.
2. `./gradlew testDebugUnitTest` is green.
3. `./gradlew ktlintCheck` is clean (run `ktlintFormat` first).
4. Every acceptance criterion (`AC-xx`) is covered by at least one test, and that test was
   **red before** the production code existed (verifiable in the branch history).
5. Every stateless composable has a `@Preview`.
6. No hardcoded user-facing strings.
7. The work log in section 7 of this file is updated.

---

## 4. Local Claude Code configuration (interviewer disclosure)

Everything below lives in `~/.claude/` on my machine and is active during this exercise.

### 4.1 Session settings

| Setting | Value |
|---|---|
| Model | Claude Opus 5, 1M context (`claude-opus-5[1m]`) |
| `effortLevel` | `xhigh` |
| `alwaysThinkingEnabled` | `true` |
| Global instructions | `~/.claude/CLAUDE.md` (KMP-oriented; **overridden** by section 3.1 of this file) |

### 4.2 Google-authored Android skills (`~/.claude/skills/`)

First-party skills published by Google, mirrored at `github.com/apptolast/Android-Skills`. They
carry official, current recipes that beat the model's training data for anything that moved
recently. Claude consults the relevant `SKILL.md` before touching these topics.

| Skill | When it applies |
|---|---|
| `agp-9-upgrade` | AGP 9 DSL — **directly relevant**, this project is already on AGP 9.2.1 |
| `navigation-3` | Jetpack Navigation 3 (deep links, multi-backstack, list-detail, Hilt integration) |
| `edge-to-edge` | Adaptive edge-to-edge, IME and system-bar insets, legibility |
| `migrate-xml-views-to-jetpack-compose` | XML Views → Compose migration, theming/layout interop |
| `r8-analyzer` | Auditing R8/ProGuard keep rules, app size |
| `play-billing-library-version-upgrade` | Google Play Billing upgrades |
| `android-cli` | Project creation, deployment, SDK management, environment diagnostics |
| `mobile-design` | Touch interaction, platform conventions, performance-aware layout decisions |

Built-in Claude Code skills also in play: `run` (launch the app and verify a change on a real
device/emulator), `simplify`, `security-review`, `/code-review`, `init`.

### 4.3 Plugins

| Plugin | Source | Role in this test |
|---|---|---|
| `sdd-flow` | `apptolast/kmp-sdd-harness` | Spec-Driven Development flow — see section 5 |
| `kmp-recipes` | `apptolast/kmp-sdd-harness` | KMP recipe book — **read-only reference, low value here** (section 5.3) |
| `firebase` | `anthropics/claude-plugins-official` | Firebase project/config/rules tooling (only if the exercise needs Firebase) |
| `swift-lsp` | `anthropics/claude-plugins-official` | Irrelevant here (iOS) |

### 4.4 Custom subagents (`~/.claude/agents/`)

| Agent | Purpose | Status here |
|---|---|---|
| `git-workflow` | Drives GitFlow + Jira (branches, PRs, merges, ticket transitions) | Used **without** the Jira half |
| `kmp-architecture` | Audits project architecture against AppToLast KMP references | **Not used** — KMP-specific |

Plus the five `sdd-flow` subagents (`leader`, `spec-author`, `tdd-test-writer`, `implementer`,
`reviewer`), each running in an isolated context.

### 4.5 MCP servers connected

| Server | Relevance to this test |
|---|---|
| `engram` | **Persistent cross-session memory** — decisions, gotchas, build/test failures. Survives context compaction. |
| `pencil` | Design tool for `.pen` files (screen design before implementation) |
| `firebase` | Firebase project management / SDK config / security rules |
| `atlassian` (×2: official + `mcp-atlassian`) | Jira / Confluence — **not used**, no Jira on this project |
| `gdrive-alberto`, `gsheets-alberto`, Google Drive, Gmail, Google Calendar, HubSpot | Not used for this exercise |

Plus the **`gh` CLI**, authenticated as `hgarciaalberto` (scopes: `repo`, `workflow`,
`read:org`, `gist`) — used to read reference repositories and to open the PR.

### 4.6 Memory layers

1. **`engram` (live layer)** — MCP-backed, full-text searchable. Auto-captures build/test
   failures via an `sdd-flow` hook, and stores decisions/discoveries across sessions.
2. **File memory** — `~/.claude/projects/<project>/memory/`, one fact per file, indexed by
   `MEMORY.md`.
3. **`kmp-recipes` (canonical layer)** — versioned, prescriptive recipes. See section 5.3 for why
   it contributes little here.

---

## 5. SDD harness (`sdd-flow` + `kmp-recipes`) — evaluation

### 5.1 What it is

`github.com/apptolast/kmp-sdd-harness` is a private Claude Code plugin marketplace I maintain. It
packages a **Spec-Driven Development** workflow: 7 slash commands, 5 isolated subagents, and two
enforcement hooks.

```
/spec → /plan → /design-check → /test → /implement → /validate → /promote
 🚦gate  🚦gate     🚦gate         red      green       🚦gate PR
```

### 5.2 Verdict: **yes, it adds real value here** — used in lite mode

It was built for KMP, but the parts that matter are **platform-agnostic**:

1. **Real TDD enforcement, not a promise.** A `PreToolUse` hook (`block-test-edits.py`)
   **denies** every `Edit`/`Write`/`MultiEdit` against a test file while the phase is
   `implement`. I verified its path patterns (`/test/` and the `*Test.kt` basename rule) against
   Android layouts: `app/src/test/java/…` and `app/src/androidTest/…` both match. **It works on
   this project unmodified.** Tests are written red, then frozen.

2. **Traceability that a reviewer can audit.** The spec template forces acceptance criteria in
   **Gherkin** (`Scenario [AC-01] … Given/When/Then`, observable outcomes) and an
   **AC ↔ test traceability table**. The `reviewer` agent **blocks the PR** if any production
   code exists without a previously-red test covering its AC — it checks the branch history, not
   just the current state. The PR body ships that table.

3. **Anti-drift specs.** Each phase re-reads `specs/<NNN-slug>/spec.md`, so the work does not
   depend on conversation memory surviving compaction.

4. **Explicit human gates.** The flow stops and waits for my approval at spec and at PR. The
   automation never merges, never touches `main`, never bumps versions.

5. **Automatic failure capture.** A `PostToolUse` hook writes build/test failures to `engram`, so
   the same mistake is not repeated later in the session.

6. **Platform-agnostic plumbing.** `sdd-state.sh` (phase state in `.claude/.sdd-state.json`) and
   the spec template contain nothing KMP-specific.

For an interview, the concrete payoff is: **a PR whose body proves, criterion by criterion, that
every line of production code was driven by a test that failed first.**

### 5.3 What does NOT transfer, and how it is neutralised

I am listing this openly rather than pretending the harness is a perfect fit.

| # | Friction | Neutralisation |
|---|---|---|
| 1 | All five subagents end their system prompt with *"Español, conciso"* | Overridden by section 0 — English only |
| 2 | `tdd-test-writer` hardcodes `consumerApp/commonTest`, `kotlin.test`, no MockK/Kotest | Remapped to `app/src/test/java/`, JUnit4 + `kotlinx-coroutines-test` + Turbine + hand-written fakes |
| 3 | `implementer` / `spec-author` assume `expect/actual`, source sets, Compose Resources | Voided by the translation table in section 3.1 |
| 4 | `/plan` asks for *"files by source set"* | Read as *"files by layer / package"* |
| 5 | `reviewer` runs `./gradlew ktlintCheck` | ktlint added in Stage B, so the gate is real |
| 6 | `/spec` branches from `develop` and `/validate` targets `develop` | `develop` created in Stage B |
| 7 | `/promote` writes into the `kmp-sdd-harness` repo (a different organisation) | **Disabled** for this exercise — no Sorenson material leaves this repo |
| 8 | 7 phases with 4 gates is too heavy for a live exercise | **Lite mode** — see 5.4 |

**On `kmp-recipes`, honestly: it contributes close to nothing here.**

- The installed cache is **stale** — it contains **1 of the 15** recipes
  (`testing/kotlin-test-turbine-fakes`); the rest landed in commits made after the plugin was
  installed.
- Its skills live at `skills/<category>/<name>/SKILL.md` (nested), and consequently **do not
  appear in the session's skill list** — they are not auto-invocable. They can only be read
  manually with `Read`.
- The content targets the AppToLast KMP fleet: RevenueCat, Firebase-over-REST, BuildKonfig,
  fastlane, wasmJs, AdMob `expect/actual` bridges. Almost none of it applies to a short native
  Android exercise.
- The handful with transferable *ideas*, usable as read-only reference:
  `architecture/navigation-type-safe-routes` (the `@Serializable` route + nested graph pattern),
  `architecture/koin-multimodule-di`, `testing/kotlin-test-turbine-fakes` (Turbine + hand-written
  fakes over mocking frameworks), `ui/material3-theming`,
  `build-release/ktlint-exclude-generated-sources`.

→ It stays enabled, but is treated as **optional read-only reference**, never as a source of
truth. `sdd-flow` is the part that earns its place.

### 5.4 The flow actually executed

**Lite mode — 4 phases, 2 human gates:**

```
/spec       → spec.md with Gherkin acceptance criteria + traceability skeleton
              🚦 I review and approve before anything else happens
/test       → one test per AC-xx, executed, confirmed RED (failing for missing
              production code, not for a compile error in the test)
/implement  → production code until green. Test files are HOOK-LOCKED here.
              If a test looks wrong, the agent stops and asks — it cannot edit it.
/validate   → ktlint + full test suite + AC↔test traceability audit → PR against develop
              🚦 I review the PR
```

- `/plan` is added only if the exercise is large enough to justify a separate design step.
- `/design-check` runs only if there is a screen design to produce in Pencil first.
- `/promote` is **not run**.

If the exercise turns out to be too small for even this, I will say so and drop to plain TDD —
process should serve the problem, not the other way round.

---

## 6. Kickoff prompt (paste this when the exercise is handed over)

```text
You are working on the Sorenson Android technical test in this repository.

READ FIRST: docs/initial-prompt.md — it is the contract for this session.

LANGUAGE — non-negotiable:
I will prompt you in Spanish. You reply in ENGLISH, and everything you produce is in
ENGLISH: code, identifiers, comments, file contents, commit messages, PR bodies, specs,
test names. This overrides my global CLAUDE.md (which asks for Spanish UI strings) and
overrides the "Español, conciso" instruction inside the sdd-flow subagents.

PLATFORM — this is a PURE NATIVE ANDROID project, single :app module.
Every Kotlin Multiplatform rule in my global config, in the sdd-flow agents and in the
kmp-recipes skills is VOID. No expect/actual, no commonMain/commonTest, no Compose
Multiplatform Resources, no BuildKonfig. Use section 3.1 of docs/initial-prompt.md as the
translation table. You may freely use any Android-native API or library (Hilt, WorkManager,
Room, DataStore, Paging, CameraX, Robolectric, MockK, ...). There is no
"must be multiplatform-compatible" constraint.

STANDARDS — follow the conventions in github.com/hgarciaalberto/ and github.com/apptolast/.
You have an authenticated gh CLI: read the reference repos (EchoJournal, Snoozeloo,
BaseLogin, AllergenGuard, CheckoutKMP) instead of inventing patterns. Clean Architecture
in 3 layers + MVVM, StateFlow + sealed UiState, state hoisting, Material 3 with no
hardcoded values, mandatory @Preview on stateless composables, all strings in
res/values/strings.xml.

TOOLING — before touching AGP, Compose migration, navigation, insets or R8, consult the
matching Google Android skill in ~/.claude/skills. Never guess a dependency version: this
project runs AGP 9.2.1 / Gradle 9.6.1 / compileSdk 37, ahead of your training data. Resolve
versions from Google Maven or from a reference libs.versions.toml via gh.

PROCESS — SDD lite with strict test-first TDD:
  /spec      → Gherkin acceptance criteria (AC-01, AC-02, ...) + traceability table. STOP for
               my approval.
  /test      → one test per AC in app/src/test/java, run them, confirm they are RED for the
               right reason (missing production code, not a compile error).
  /implement → production code until green. Test files are locked by a hook. If a test looks
               wrong, STOP and tell me — do not edit it.
  /validate  → ktlint + full test suite + AC↔test traceability audit, then open a PR against
               develop with the traceability table in the body. STOP.
Do not run /promote. Never touch main, never merge, never tag a release.

GIT — GitFlow: branch from develop, conventional commits in lowercase, PR targets develop,
squash merge. No Jira on this project.

DEFINITION OF DONE — assembleDebug succeeds, testDebugUnitTest green, ktlintCheck clean,
every AC covered by a test that was red first, previews present, no hardcoded strings, and
section 7 of docs/initial-prompt.md updated.

Ask before assuming an architecture decision. Do not hallucinate APIs, libraries or versions.

Start by reading docs/initial-prompt.md and the exercise statement I am about to paste, then
summarise your understanding and propose the acceptance criteria. Do not write code yet.
```

---

## 7. Work log

Updated after every phase so the interviewers can follow the process at any point.

| # | Date | Phase | What was done | Artifact / commit |
|---|---|---|---|---|
| 1 | 2026-08-03 | Prep — Stage A | Audited the generated skeleton, my local Claude configuration and the `kmp-sdd-harness` plugins; wrote this document | `feature/claude-setup` → `docs/initial-prompt.md` |
| 2 | 2026-08-03 | Prep — Stage B | Project scaffolding: ktlint, Java 17, Compose BOM, `MainActivity`, Material 3 theme, type-safe navigation with arguments, test stack, project `CLAUDE.md`. Build + unit tests + ktlint + instrumented navigation test all green. | `chore/project-scaffolding` |
| 3 | 2026-08-03 | Kickoff | Exercise brief received (`docs/android-live-exercise.md`). Probed the **live** Pexels API rather than trusting the brief, and captured four real payloads as test fixtures. Stack decided: Retrofit 3.0.0 + OkHttp 5.4.0, Koin 4.2.2, **Media3 1.10.1 with the Compose-native `PlayerSurface`**, Coil 3.5.0. Added the missing `INTERNET` permission. | `4a926ec` |
| 4 | 2026-08-03 | `/spec` + `/plan` | 13 Gherkin acceptance criteria; sealed `VideoError`/`AppResult` fixed as a contract. Five gate questions resolved. Plan ordered so T1–T5/T7 carry every JVM-testable AC, i.e. the useful stopping point if a 60-minute clock ran out. | `9556895`, `2e3e9f2` · `specs/001-video-catalog/` |
| 5 | 2026-08-03 | `/design-check` | **N/A, recorded not skipped** — no Pencil design for this exercise. | `spec.md` § Design gate |
| 6 | 2026-08-03 | `/test` (red) | 63 tests written first. Verified genuinely red: **56 failures, all `kotlin.NotImplementedError`, zero compilation errors.** Committed before any production code so the audit trail is real. | `9d3ca22` |
| 7 | 2026-08-03 | `/implement` (green) | All 63 green without touching a test file — enforced by a hook that denies test edits during this phase. | `3385743` |
| 8 | 2026-08-03 | Device verification | Catalog, navigation and metadata verified on emulator + physical device. **Found a bug by running the app, not by testing it:** nothing handled `Player.Listener.onPlayerError`, so a playback failure left an infinite spinner. Fixed with a message + retry. Playback confirmed working on real hardware (`OMX.qcom.video.decoder.avc`); the emulator's soft decoder cannot handle 1080p. | `84a6036` |
| 9 | 2026-08-03 | `/validate` | Gate **passed**: 63/63 tests, ktlint clean, build clean. Red-before-green audited from git history in a detached worktree, not taken on trust. Gaps found and disclosed. **No PR opened on GitHub** — this is a rehearsal branch; body written to `specs/001-video-catalog/pr-body.md`. | `specs/001-video-catalog/pr-body.md` |
| 10 | 2026-08-03 | Post-validation fixes | Acted on the audit: fixed an ExoPlayer-in-`@Preview` crash, added the missing Koin graph test and `VideoRepositoryImpl` boundary test (**63 → 72 tests**), corrected `stateIn` doc drift, stated the API-key trade-off plainly. | `1ee1600` |
| 11 | 2026-08-03 | Spec 002 | Search + pagination specified (15 ACs). Probing the live API killed **two** of my own assumptions: a short page is *not* end-of-list, and Pexels search never returns an empty set. Not implemented — specified only. | `bfc6f76` · `specs/002-search-and-pagination/` |
| 12 | 2026-08-03 | Spec 003 | Four improvements requested after hands-on testing: quality selection with automatic decoder downgrade, no hardcoded API key, correct aspect ratio + landscape, richer UI with margins. | `504ac7e` · `specs/003-player-and-ui-improvements/` |
| 13 | 2026-08-03 | Instrumented coverage | Closed the biggest audit gap (`androidTest` was empty). Writing it paid off twice: it proved navigation worked while `adb input` taps were silently failing, then **caught a real layout bug** — at true portrait ratio the player was ~2000dp tall and pushed every metadata field off screen. | `504ac7e` |
| 14 | 2026-08-03 | Device verification | On a physical device: portrait video at true 9:16 (no longer stretched), landscape full-bleed immersive, **0 playback errors across rotation**, metadata visible. **90 unit + 3 instrumented tests green.** | screenshots |
| 15 | 2026-08-03 | Merge to `develop` | All branches merged with `--no-ff` (**no squash**, at your request) so every commit stays visible, then deleted. `develop` now holds the complete history. | `6ac2e16`, `3307def` |

| 16 | 2026-08-03 | Spec 002 implemented | Debounced search + page-parameter infinite scroll. 25 tests red first (`aa633b7`), then green (`3e09c96`). **111 unit + 3 instrumented, all green.** | `3e09c96`, `71e3747` |
| 17 | 2026-08-03 | Three bugs found by *running* the app | (a) **`Int` overflow** — a Pexels `user.id` of 2 148 225 362 exceeds `Int.MAX_VALUE`, so a healthy HTTP 200 surfaced as "unreadable response". `curl`/Python could not detect it (arbitrary-precision ints); only decoding into the real Kotlin DTO does. All ids → `Long`, payload committed as a regression fixture. (b) the search field wiped itself mid-typing. (c) `quality: null` rendered a literal "UNKNOWN" badge. | `3e09c96` |
| 18 | 2026-08-03 | Merge to `develop` | Spec 002 merged `--no-ff`, branch deleted. Only `develop` and `main` remain. | `develop` |

> **Branch note — decision changed mid-way, recorded rather than quietly rewritten.**
> The exercise work was originally kept off `develop` on a `practice/…` line, because the brief asks
> candidates to arrive with no pre-written code. That was later reversed deliberately: everything was
> merged into `develop` with `--no-ff` so the full audit trail — spec, plan, red tests, implementation,
> validation, fixes — stays visible in one history instead of being flattened or discarded.
>
> What this means for the interview, stated plainly: **rows 3–15 were produced before the session, not
> during it.** They are a rehearsal and a reference implementation, and every commit is timestamped so
> you can verify that for yourselves. Rows 1–2 are the platform-neutral scaffolding the brief permits.
