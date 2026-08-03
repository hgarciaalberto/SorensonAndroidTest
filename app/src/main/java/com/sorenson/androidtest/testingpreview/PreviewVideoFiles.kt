package com.sorenson.androidtest.testingpreview

import com.sorenson.androidtest.domain.model.VideoFile
import com.sorenson.androidtest.domain.model.VideoQuality

/**
 * Realistic sample data for `@Preview` functions.
 *
 * Values are the ones the live Pexels API returns for video 6963395, so previews show what the app
 * actually renders rather than invented placeholders. This lives in `main` because previews are
 * production code; the unit tests have their own builders in `testing/`.
 */
object PreviewVideoFiles {
    val eucalyptus: List<VideoFile> =
        listOf(
            VideoFile(
                id = 10253142,
                quality = VideoQuality.HD,
                fileType = "video/mp4",
                width = 1080,
                height = 1920,
                link = "https://videos.pexels.com/video-files/6963395/6963395-hd_1080_1920_25fps.mp4",
                fps = 25.0,
                sizeBytes = 4_214_061,
            ),
            VideoFile(
                id = 10253223,
                quality = VideoQuality.HD,
                fileType = "video/mp4",
                width = 720,
                height = 1280,
                link = "https://videos.pexels.com/video-files/6963395/6963395-hd_720_1280_50fps.mp4",
                fps = 50.0,
                sizeBytes = 3_101_522,
            ),
            VideoFile(
                id = 10253111,
                quality = VideoQuality.SD,
                fileType = "video/mp4",
                width = 540,
                height = 960,
                link = "https://videos.pexels.com/video-files/6963395/6963395-sd_540_960_25fps.mp4",
                fps = 25.0,
                sizeBytes = 1_275_312,
            ),
        )
}
