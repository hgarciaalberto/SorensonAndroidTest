package com.sorenson.androidtest.domain.usecase

import com.sorenson.androidtest.domain.model.VideoFile

/**
 * Picks the single file to stream out of the several renditions the API returns.
 *
 * The rules, in order:
 * 1. Keep only files whose `fileType` is `video/mp4`.
 * 2. Rank tiers `UNKNOWN < SD < HD < UHD`.
 * 3. Prefer the highest tier that does not exceed `HD` — a handset should not be pushed a 4K stream
 *    when a 1080p one exists.
 * 4. Within that tier, take the largest pixel area (`width * height`).
 * 5. Break ties on the lowest `id`, so the result is deterministic.
 * 6. If every candidate is above `HD`, fall back to the *smallest* available file instead of
 *    returning nothing.
 * 7. An empty list, or no `video/mp4` at all, yields `null` — surfaced as an error state, never as a
 *    crash and never as a blank player.
 *
 * Taking "the first file whose quality is hd" is wrong: the API returns duplicate tiers at different
 * resolutions and in arbitrary order, so that rule silently picks 720p over 1080p.
 */
class SelectPlaybackFile {
    operator fun invoke(files: List<VideoFile>): VideoFile? = TODO("T2 — implemented in the /implement phase")
}
