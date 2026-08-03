package com.sorenson.androidtest.domain.usecase

import com.sorenson.androidtest.domain.model.VideoFile
import com.sorenson.androidtest.domain.model.VideoQuality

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
    operator fun invoke(files: List<VideoFile>): VideoFile? {
        // Rule 1: a container the player is not configured for is not a candidate at all.
        val playable = files.filter { it.fileType.equals(MP4, ignoreCase = true) }
        if (playable.isEmpty()) return null

        // Rules 2-3: everything at or below the HD cap.
        val withinCap = playable.filter { it.quality.tier <= VideoQuality.HD.tier }

        // Rule 6: every rendition is above the cap, so degrade to the cheapest rather than fail.
        if (withinCap.isEmpty()) return playable.minWith(smallestFirst)

        // Rules 4-5: best tier available, then largest area, then lowest id.
        val bestTier = withinCap.maxOf { it.quality.tier }
        return withinCap.filter { it.quality.tier == bestTier }.minWith(largestFirst)
    }

    private val VideoFile.pixelArea: Long
        get() = width.toLong() * height.toLong()

    /** Largest pixel area first; ties broken by the lowest id so the choice cannot flip. */
    private val largestFirst = compareByDescending<VideoFile> { it.pixelArea }.thenBy { it.id }

    /** Smallest pixel area first; same deterministic tie-break. */
    private val smallestFirst = compareBy<VideoFile> { it.pixelArea }.thenBy { it.id }

    private companion object {
        const val MP4 = "video/mp4"
    }
}
