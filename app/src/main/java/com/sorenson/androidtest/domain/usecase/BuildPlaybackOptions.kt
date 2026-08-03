package com.sorenson.androidtest.domain.usecase

import com.sorenson.androidtest.domain.model.VideoFile

/**
 * Every rendition the user may choose from, best first.
 *
 * [SelectPlaybackFile] answers "which one should we start with"; this answers "what else is there".
 * Together they give the player a ladder it can walk down when a decoder refuses a stream, and give
 * the UI a menu.
 *
 * Ordering is by descending pixel area rather than by quality tier, because the API repeats tiers at
 * different resolutions — an `sd 540x960` really is a better stream than an `sd 240x426`, and a
 * mislabelled tier should not hide that.
 */
class BuildPlaybackOptions {
    operator fun invoke(files: List<VideoFile>): List<VideoFile> =
        files
            .filter { it.fileType.equals(MP4, ignoreCase = true) }
            .sortedWith(compareByDescending<VideoFile> { it.width.toLong() * it.height.toLong() }.thenBy { it.id })

    private companion object {
        const val MP4 = "video/mp4"
    }
}
