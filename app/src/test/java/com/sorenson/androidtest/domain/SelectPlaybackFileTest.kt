package com.sorenson.androidtest.domain

import com.sorenson.androidtest.domain.model.VideoFile
import com.sorenson.androidtest.domain.model.VideoQuality
import com.sorenson.androidtest.domain.usecase.SelectPlaybackFile
import com.sorenson.androidtest.testing.TestVideos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The riskiest logic in the feature, and the cheapest to test: the API returns several renditions of
 * the same video, repeats the `quality` tier at different resolutions, and does not order them, so
 * "take the first `hd` file" silently streams 720p when a 1080p file is sitting right there.
 */
class SelectPlaybackFileTest {
    private val selectPlaybackFile = SelectPlaybackFile()

    /** The list AC-09 specifies, deliberately ordered so the naive rule picks the wrong file. */
    private val acNineFiles: List<VideoFile> =
        listOf(
            TestVideos.file(id = 1, quality = VideoQuality.SD, width = 540, height = 960),
            TestVideos.file(id = 2, quality = VideoQuality.HD, width = 720, height = 1280),
            TestVideos.file(id = 3, quality = VideoQuality.SD, width = 360, height = 640),
            TestVideos.file(id = 4, quality = VideoQuality.HD, width = 1080, height = 1920),
            TestVideos.file(id = 5, quality = VideoQuality.UHD, width = 2160, height = 3840),
        )

    @Test
    fun `AC-09 the largest hd file wins over the first file tagged hd`() {
        // Given files where an hd 720x1280 entry precedes an hd 1080x1920 entry
        val files = acNineFiles

        // When the playback file is selected
        val selected = selectPlaybackFile(files)

        // Then the higher-resolution hd file is chosen, not the one that appears first
        assertEquals(files[3], selected)
        assertEquals(1080, selected?.width)
    }

    @Test
    fun `AC-09 the first file whose quality is hd is not returned`() {
        // Given the same list, whose first hd entry is 720x1280
        val firstHdFile = acNineFiles[1]

        // When the playback file is selected
        val selected = selectPlaybackFile(acNineFiles)

        // Then selection did not stop at it
        assertEquals(720, firstHdFile.width)
        assertNotEquals(firstHdFile, selected)
    }

    @Test
    fun `AC-09 a uhd file is not returned when an hd file exists because the tier is capped at hd`() {
        // Given a list containing a uhd 2160x3840 file
        val uhdFile = acNineFiles[4]

        // When the playback file is selected
        val selected = selectPlaybackFile(acNineFiles)

        // Then the 4K stream is rejected: a handset gains nothing from it
        assertEquals(VideoQuality.UHD, uhdFile.quality)
        assertNotEquals(uhdFile, selected)
    }

    @Test
    fun `AC-09 selecting twice from the same list returns the same file`() {
        // Given one list of candidates
        // When the selector runs twice
        val first = selectPlaybackFile(acNineFiles)
        val second = selectPlaybackFile(acNineFiles)

        // Then the choice is deterministic
        assertEquals(first, second)
    }

    @Test
    fun `AC-09 the result does not depend on the order of the candidates`() {
        // Given the same candidates in a different order
        val reordered = acNineFiles.reversed()

        // When both orderings are selected from
        val fromOriginal = selectPlaybackFile(acNineFiles)
        val fromReordered = selectPlaybackFile(reordered)

        // Then the same file is chosen
        assertEquals(fromOriginal, fromReordered)
    }

    @Test
    fun `AC-09 the captured five file payload resolves to the hd 1080x1920 stream`() {
        // Given the five files the live API returns for video 6963395, in its own order
        val files = TestVideos.capturedEucalyptusFiles()

        // When the playback file is selected
        val selected = selectPlaybackFile(files)

        // Then the 1080x1920 rendition wins over the 720x1280 one that follows it
        assertEquals(10253142L, selected?.id)
        assertEquals(1080, selected?.width)
        assertEquals(1920, selected?.height)
    }

    @Test
    fun `AC-09 an unrecognised quality ranks below sd`() {
        // Given a huge file whose quality string could not be classified, next to a small sd one
        val unclassified = TestVideos.file(id = 1, quality = VideoQuality.UNKNOWN, width = 4000, height = 4000)
        val sd = TestVideos.file(id = 2, quality = VideoQuality.SD, width = 360, height = 640)

        // When the playback file is selected
        val selected = selectPlaybackFile(listOf(unclassified, sd))

        // Then the tier we understand wins, however small it is
        assertEquals(sd, selected)
    }

    @Test
    fun `AC-09 within the winning tier ties on pixel area are broken by the lowest id`() {
        // Given two hd files with identical pixel area
        val higherId = TestVideos.file(id = 99, quality = VideoQuality.HD, width = 1080, height = 1920)
        val lowerId = TestVideos.file(id = 12, quality = VideoQuality.HD, width = 1080, height = 1920)

        // When the playback file is selected
        val selected = selectPlaybackFile(listOf(higherId, lowerId))

        // Then the lower id wins, so the choice cannot flip between runs
        assertEquals(lowerId, selected)
    }

    @Test
    fun `AC-10 a lone sd file is returned`() {
        // Given a video with a single rendition
        val onlyFile = TestVideos.file(id = 1, quality = VideoQuality.SD, width = 360, height = 640)

        // When the playback file is selected
        val selected = selectPlaybackFile(listOf(onlyFile))

        // Then it is returned rather than rejected for being below the preferred tier
        assertEquals(onlyFile, selected)
    }

    @Test
    fun `AC-10 the smallest uhd file is returned when every candidate is above hd`() {
        // Given a video that only ships 4K renditions
        val smallest = TestVideos.file(id = 1, quality = VideoQuality.UHD, width = 2160, height = 3840)
        val largest = TestVideos.file(id = 2, quality = VideoQuality.UHD, width = 4096, height = 2160)

        // When the playback file is selected
        val selected = selectPlaybackFile(listOf(largest, smallest))

        // Then playback degrades to the cheapest stream instead of failing
        assertEquals(smallest, selected)
    }

    @Test
    fun `AC-10 an empty file list returns null`() {
        // Given a video the API returned with no renditions
        // When the playback file is selected
        val selected = selectPlaybackFile(emptyList())

        // Then there is nothing to play, and the caller is told so explicitly
        assertNull(selected)
    }

    @Test
    fun `AC-10 a list without a single mp4 returns null`() {
        // Given renditions in a container the player is not set up for
        val files =
            listOf(
                TestVideos.file(
                    id = 1,
                    quality = VideoQuality.HD,
                    width = 1920,
                    height = 1080,
                    fileType = "video/webm",
                ),
                TestVideos.file(id = 2, quality = VideoQuality.SD, width = 640, height = 360, fileType = "video/webm"),
            )

        // When the playback file is selected
        val selected = selectPlaybackFile(files)

        // Then nothing is offered, rather than a URL the player cannot open
        assertNull(selected)
    }

    @Test
    fun `AC-10 non mp4 renditions are discarded before ranking`() {
        // Given a high-resolution non-mp4 file competing with a small mp4 one
        val webm =
            TestVideos.file(
                id = 1,
                quality = VideoQuality.HD,
                width = 1920,
                height = 1080,
                fileType = "video/webm",
            )
        val mp4 = TestVideos.file(id = 2, quality = VideoQuality.SD, width = 360, height = 640)

        // When the playback file is selected
        val selected = selectPlaybackFile(listOf(webm, mp4))

        // Then the container filter is applied first and the mp4 wins
        assertEquals(mp4, selected)
    }
}
