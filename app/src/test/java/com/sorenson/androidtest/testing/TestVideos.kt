package com.sorenson.androidtest.testing

import com.sorenson.androidtest.domain.model.Author
import com.sorenson.androidtest.domain.model.Video
import com.sorenson.androidtest.domain.model.VideoFile
import com.sorenson.androidtest.domain.model.VideoQuality

/**
 * Domain-level builders for the tests.
 *
 * Values mirror the captured fixtures so a test that reads well against the fake also describes what
 * the real API actually returns.
 */
object TestVideos {
    const val EUCALYPTUS_ID: Long = 6963395
    const val MONK_ID: Long = 5386411

    fun file(
        id: Long,
        quality: VideoQuality,
        width: Int,
        height: Int,
        fileType: String = "video/mp4",
        link: String = "https://videos.pexels.com/video-files/$id.mp4",
    ): VideoFile =
        VideoFile(
            id = id,
            quality = quality,
            fileType = fileType,
            width = width,
            height = height,
            link = link,
        )

    fun video(
        id: Long = EUCALYPTUS_ID,
        width: Int = 1080,
        height: Int = 1920,
        durationSeconds: Int = 7,
        thumbnailUrl: String = "https://images.pexels.com/videos/$id/thumbnail.jpeg",
        authorName: String = "Cup of  Couple",
        files: List<VideoFile> = capturedEucalyptusFiles(),
    ): Video =
        Video(
            id = id,
            width = width,
            height = height,
            durationSeconds = durationSeconds,
            thumbnailUrl = thumbnailUrl,
            author = Author(id = 3716105L, name = authorName, url = "https://www.pexels.com/@cup-of-couple"),
            files = files,
        )

    /**
     * The five files of video 6963395 **in the order the live API returns them**:
     * `sd 540x960`, `hd 1080x1920`, `sd 360x640`, `hd 720x1280`, `sd 240x426`.
     *
     * Two different `hd` entries at different resolutions, with the smaller one *after* the larger
     * one, is precisely why quality alone cannot drive the selection.
     */
    fun capturedEucalyptusFiles(): List<VideoFile> =
        listOf(
            file(id = 10253111, quality = VideoQuality.SD, width = 540, height = 960),
            file(id = 10253142, quality = VideoQuality.HD, width = 1080, height = 1920),
            file(id = 10253184, quality = VideoQuality.SD, width = 360, height = 640),
            file(id = 10253223, quality = VideoQuality.HD, width = 720, height = 1280),
            file(id = 10253254, quality = VideoQuality.SD, width = 240, height = 426),
        )

    /**
     * The seven files of video 5386411, whose source resolution is 2160x4096 while the best playable
     * file capped at `hd` is only 1080x2048 — the case that separates displayed metadata from the
     * selected stream.
     */
    fun capturedMonkFiles(): List<VideoFile> =
        listOf(
            file(id = 9686353, quality = VideoQuality.SD, width = 226, height = 426),
            file(id = 9686395, quality = VideoQuality.UHD, width = 1440, height = 2732),
            file(id = 9686495, quality = VideoQuality.HD, width = 720, height = 1366),
            file(id = 9686545, quality = VideoQuality.SD, width = 338, height = 640),
            file(id = 9686594, quality = VideoQuality.UHD, width = 2160, height = 4096),
            file(id = 9686663, quality = VideoQuality.SD, width = 506, height = 960),
            file(id = 9686707, quality = VideoQuality.HD, width = 1080, height = 2048),
        )
}
