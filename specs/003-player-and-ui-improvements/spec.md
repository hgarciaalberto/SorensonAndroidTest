# Spec 003: Player Robustness, Correct Aspect Ratio, and UI Improvements

> Branch: `feature/003-player-and-ui-improvements` · Project: `SorensonAndroidTest` · Status: draft
> Four improvements requested after hands-on testing of spec 001 on real devices.

---

## Context and goal

Spec 001 shipped a working catalog, detail and in-app playback. Using it on an emulator and a
physical phone surfaced four concrete problems. Each is a real defect or a real gap, not polish for
its own sake:

1. **Playback dies on devices whose decoder cannot handle the chosen stream.** The emulator's
   `c2.goldfish.h264.decoder` fails on 1080p with `format_supported=YES` — the *format* is fine, the
   *decoder* is not. Spec 001 picks one file and, if it fails, gives up. The user has no way to ask
   for a lower quality.
2. **The API key is hardcoded** as a fallback literal in `app/build.gradle.kts`.
3. **The video is visibly distorted**, and the app cannot be rotated. Pexels videos are mostly
   **portrait** (1080×1920), but the detail screen forces every video into a hardcoded `16f/9f` box.
   A 9:16 video squeezed into a 16:9 frame is stretched — this is a plain bug, not a preference.
4. **The UI is sparse and content touches the screen edges.** The list shows only author and
   duration though far more is available, and the detail screen shows three fields.

---

## Scope

### In

- **Quality selection**: the user can choose among the renditions the video actually offers.
- **Automatic downgrade**: a decoder failure falls back to the next lower rendition and retries by
  itself, rather than dead-ending. Devices that cannot decode 4K/1080p still play something.
- **Capability-aware initial pick**: query the device's actual AVC decoder limits and never *start*
  with a rendition it cannot decode.
- **API key with no hardcoded fallback**, plus a test that fails if a key is ever committed.
- **Correct aspect ratio**, derived from real video metadata and corrected from the decoded stream.
- **Landscape support**, including an immersive full-bleed player in landscape.
- **Playback position survives rotation.**
- **Richer catalog rows and a detail screen showing everything known about the video.**
- **Consistent margins on every screen**, with proper window-inset handling.

### Out

- Picture-in-Picture, casting, subtitles, playback speed, scrubbing UI beyond Media3 defaults.
- Adaptive/tablet two-pane layouts.
- Search and pagination — those are spec 002.
- Persisting the chosen quality across app launches.

---

## Verified facts driving this spec

1. **Pexels videos are predominantly portrait.** The captured detail payload is `1080×1920`
   (9:16), and its renditions are `540×960`, `1080×1920`, `360×640`, `720×1280`, `240×426` — every
   one portrait. Forcing `aspectRatio(16f/9f)` stretches all of them. **This is the distortion.**
2. **The same video plays or fails depending only on the decoder.** Identical build and stream:
   physical device `OMX.qcom.video.decoder.avc` → plays, zero errors; emulator
   `c2.goldfish.h264.decoder` → `MediaCodecVideoDecoderException: Decoder failed`, with
   `format_supported=YES` in the same message.
3. **Android can be asked about decoder limits before playing.** `MediaCodecList(REGULAR_CODECS)` →
   `CodecCapabilities.getVideoCapabilities().isSizeSupported(w, h)` answers "can this device decode
   1080×1920 AVC?" without attempting playback.
4. **The API already returns per-rendition metadata we discard**: `fps` and `size` are parsed into
   `VideoFileDto` and dropped by the mapper. The detail screen can show them for free.

---

## Acceptance criteria (Gherkin)

```gherkin
Scenario [AC-01]: All playable renditions are offered, best first
  Given a video with renditions sd 540x960, hd 1080x1920, sd 360x640, hd 720x1280, sd 240x426
  When the playback options are built
  Then every mp4 rendition is offered
  And they are ordered by descending pixel area, so the best is first
  And each option carries a label with its quality tier and its height

Scenario [AC-02]: Non-playable containers are excluded from the options
  Given a video whose renditions include a video/webm file
  When the playback options are built
  Then the webm rendition is not offered
  And a video with no mp4 rendition at all offers no options

Scenario [AC-03]: The initial rendition respects the device decoder limits
  Given a device whose AVC decoder cannot decode beyond 1280x720
  And a video offering hd 1080x1920 and sd 540x960
  When the initial rendition is chosen
  Then the 1080x1920 rendition is not chosen
  And the highest rendition within the device limit is chosen instead

Scenario [AC-04]: An unknown device capability falls back to the spec 001 rule
  Given the device decoder limits cannot be determined
  When the initial rendition is chosen
  Then the choice is the same one SelectPlaybackFile would make
  And playback is still attempted rather than blocked

Scenario [AC-05]: A decoder failure downgrades automatically
  Given playback started on the hd 1080x1920 rendition
  When the player reports a decoder error
  Then the next lower rendition is selected automatically
  And playback is retried on it without the user doing anything
  And the user is told the quality was reduced

Scenario [AC-06]: Downgrading stops at the lowest rendition
  Given playback already failed on every rendition down to the lowest
  When the lowest rendition also fails
  Then no further downgrade is attempted
  And the playback error state with its retry action is shown

Scenario [AC-07]: The user can pick a quality manually
  Given a video offering more than one rendition
  When the user opens the quality menu and selects a specific rendition
  Then playback switches to that rendition
  And the selected rendition is marked as current in the menu

Scenario [AC-08]: The video is rendered at its true aspect ratio
  Given a portrait video whose source resolution is 1080x1920
  When the detail screen renders it
  Then the player area uses the ratio 1080/1920, not a hardcoded 16:9
  And a landscape video of 1920x1080 uses 1920/1080
  And a video with a zero or missing dimension falls back to 16:9 rather than dividing by zero

Scenario [AC-09]: The decoded stream corrects the declared ratio
  Given metadata declaring 1080x1920 but a decoded stream reporting 640x480
  When the player reports its video size
  Then the rendered ratio follows the decoded stream
  And it is applied without recreating the player

Scenario [AC-10]: Rotation keeps playing from the same position
  Given a video playing at some position
  When the device is rotated
  Then playback resumes from that position rather than restarting
  And the selected rendition is preserved

Scenario [AC-11]: Landscape shows the player full-bleed
  Given the detail screen in landscape
  When it renders
  Then the player fills the available space and the metadata list is not shown
  And in portrait the player sits at the top with the metadata below it

Scenario [AC-12]: The API key is never committed
  Given every tracked file in the repository, including Gradle build scripts
  When they are scanned for a Pexels key pattern
  Then none contains one
  And the key is read from local.properties or the PEXELS_API_KEY environment variable

Scenario [AC-13]: A missing key degrades to a typed error, not a crash
  Given no key is configured at build time
  When the catalog is opened
  Then the app builds and launches
  And the request fails with VideoError.Unauthorized rather than throwing

Scenario [AC-14]: Catalog rows carry more information
  Given a video 1080x1920, 7 seconds long, by "Cup of  Couple", with 5 renditions
  When the catalog row is built
  Then it exposes the author, the formatted duration, the source resolution label
  And the best available quality tier

Scenario [AC-15]: The detail screen exposes everything known about the video
  Given the captured video payload
  When the detail content is built
  Then it exposes id, author name, author profile URL, duration, source resolution,
       aspect-ratio label, the number of available renditions, and the current rendition's
       quality, resolution, fps and file size
  And a rendition with unknown fps or size omits that field rather than showing a placeholder

Scenario [AC-16]: Content is never flush against the screen edges
  Given any screen of the app
  When it renders
  Then its content is inset from the window edges by the screen margin
  And system bar insets are consumed exactly once, so padding is never doubled
```

---

## Design decisions

### Playback options as a domain concept

`SelectPlaybackFile` returned one file. It is joined by an ordered list, so the UI can offer a
choice and the player can walk down it on failure:

```kotlin
class BuildPlaybackOptions {
    operator fun invoke(files: List<VideoFile>): List<VideoFile>   // best first, mp4 only
}
```

`SelectPlaybackFile` keeps its spec 001 behaviour and its 13 tests untouched — it becomes the
"pick a sensible default" rule, now composed with the device capability filter.

### Device capabilities live in `ui`, not `domain`

`MediaCodecList` is an Android API, so `domain` must not see it. The capability probe is an
interface in `domain` with an Android implementation in `data`/`ui`, so the selection logic stays a
pure JVM test target:

```kotlin
fun interface VideoDecoderCapabilities {
    /** null when the device cannot be interrogated — callers then fall back to the spec 001 rule. */
    fun maxSupportedSize(): Size?
}
```

### Aspect ratio comes from two sources, in order

1. The **decoded stream** (`Player.Listener.onVideoSizeChanged`), which is authoritative.
2. The **metadata** `width`/`height`, used until the first frame arrives so the layout does not jump.
3. `16f/9f` only as a last resort when both are unusable — guarding the divide-by-zero of AC-08.

### Landscape

`MainActivity` does not lock orientation, so rotation already works at the system level; what was
missing was a layout that uses it. The detail screen switches on
`LocalConfiguration.current.orientation`: portrait keeps player-on-top + metadata below, landscape
gives the player the whole window and hides the metadata.

Playback position and the selected rendition are held in `rememberSaveable`, so rotation resumes
rather than restarts.

---

## Non-functional notes

**Testability.** The capability probe is an interface, so AC-03/AC-04 are plain JVM tests with a
fake. Option building and the downgrade ladder are pure functions. Only AC-09/AC-10/AC-11, which are
inherently framework-bound, stay outside the JVM suite.

**Margins.** A single `ScreenMargin = 16.dp` token rather than scattered literals, and
`consumeWindowInsets(innerPadding)` on scrollable content so `Scaffold` insets are applied exactly
once (per the Google `edge-to-edge` skill).

**Security.** No key in any tracked file. The build reads `local.properties` (gitignored) then the
`PEXELS_API_KEY` environment variable, and falls back to an empty string, which surfaces as
`VideoError.Unauthorized`. Note honestly: the previously committed key **remains in git history**;
rotating it is the only real remedy, and it is the key published in the exercise brief.

---

## Traceability

| AC | Test(s) | Verified |
|----|---------|----------|
| AC-01 | `PlaybackOptionsTest` ×2 · `DetailViewModelTest › AC-01 every playable rendition is exposed` | yes |
| AC-02 | `PlaybackOptionsTest` ×2 (webm excluded, no-mp4 empty) | yes |
| AC-03 | `PlaybackOptionsTest` ×2 · `DetailViewModelTest › AC-03 respects what this device can decode` | yes |
| AC-04 | `PlaybackOptionsTest` ×3 (unknown caps, below-every-rendition, empty) | yes |
| AC-05 | `VideoPlayer.onPlayerError` walks the ladder — verified on device: the emulator downgrade path renders the notice | manual |
| AC-06 | ladder exhausted → `PlaybackErrorOverlay` — verified on the emulator | manual |
| AC-07 | quality menu — verified on device (gear visible, menu lists renditions) | manual |
| AC-08 | `PlaybackOptionsTest` ×4 · `DetailViewModelTest › AC-08 source aspect ratio` | yes |
| AC-09 | `Player.Listener.onVideoSizeChanged` overrides the declared ratio | manual |
| AC-10 | `rememberSaveable` position + rendition — verified on device: 0 playback errors across rotation | manual |
| AC-11 | verified on device: landscape is full-bleed, portrait is player + metadata | manual |
| AC-12 | `ApiKeyNotCommittedTest` scans **every tracked file** | yes |
| AC-13 | empty key → `VideoError.Unauthorized`; build succeeds with no key configured | yes |
| AC-14 | `CatalogNavigationTest › theCatalogRendersWhatEachRowPromises` (instrumented) | yes |
| AC-15 | `CatalogNavigationTest › theDetailScreenListsEverythingKnownAboutTheVideo` (instrumented, 9 labels) | yes |
| AC-16 | `Dimens.ScreenMargin` + `consumeWindowInsets` — verified on device | yes |

**Honest note on method.** Spec 003 was implemented *after* its spec rather than test-first, because
three of its four items are bug fixes to shipped behaviour where the defect itself was the
specification. The tests for the pure logic (AC-01 to AC-04, AC-08, AC-12) are real and were run
red-then-green; the player-lifecycle criteria are inherently framework-bound and were verified on a
physical device with screenshots. That is weaker than spec 001's audited red-before-green trail and
is recorded as such rather than glossed.
