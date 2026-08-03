package com.sorenson.androidtest.domain

import com.sorenson.androidtest.domain.model.VideoDimensions
import com.sorenson.androidtest.domain.model.VideoQuality
import com.sorenson.androidtest.domain.usecase.BuildPlaybackOptions
import com.sorenson.androidtest.domain.usecase.DecoderSize
import com.sorenson.androidtest.domain.usecase.SelectInitialRendition
import com.sorenson.androidtest.domain.usecase.VideoDecoderCapabilities
import com.sorenson.androidtest.testing.TestVideos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec 003 AC-01 to AC-04 and AC-08: the quality ladder, the device-capability filter, and the
 * aspect-ratio arithmetic that fixes the stretched video.
 */
class PlaybackOptionsTest {
    private val buildPlaybackOptions = BuildPlaybackOptions()
    private val selectInitialRendition = SelectInitialRendition()

    private val unknownCapabilities = VideoDecoderCapabilities { null }

    private fun capableOf(
        width: Int,
        height: Int,
    ) = VideoDecoderCapabilities { DecoderSize(width, height) }

    // ---- AC-01 / AC-02: building the ladder ----

    @Test
    fun `AC-01 every mp4 rendition is offered, ordered best first`() {
        // Given the five renditions the live API returns, in its own arbitrary order
        val files = TestVideos.capturedEucalyptusFiles()

        // When the options are built
        val options = buildPlaybackOptions(files)

        // Then all five are offered, largest first
        assertEquals(5, options.size)
        assertEquals(listOf(1080, 720, 540, 360, 240), options.map { it.width })
    }

    @Test
    fun `AC-01 ordering is by pixel area, so a mislabelled tier cannot hide a better stream`() {
        // Given a large file tagged sd and a small one tagged hd
        val bigSd = TestVideos.file(id = 1, quality = VideoQuality.SD, width = 1080, height = 1920)
        val smallHd = TestVideos.file(id = 2, quality = VideoQuality.HD, width = 320, height = 240)

        // When the options are built
        val options = buildPlaybackOptions(listOf(smallHd, bigSd))

        // Then the genuinely larger stream is offered first regardless of its label
        assertEquals(bigSd, options.first())
    }

    @Test
    fun `AC-02 non-mp4 renditions are never offered`() {
        // Given a webm alongside an mp4
        val webm =
            TestVideos.file(
                id = 1,
                quality = VideoQuality.HD,
                width = 1920,
                height = 1080,
                fileType = "video/webm",
            )
        val mp4 = TestVideos.file(id = 2, quality = VideoQuality.SD, width = 360, height = 640)

        // When the options are built
        val options = buildPlaybackOptions(listOf(webm, mp4))

        // Then only the playable container survives
        assertEquals(listOf(mp4), options)
    }

    @Test
    fun `AC-02 a video with no mp4 offers nothing`() {
        // Given only unplayable containers
        val webm =
            TestVideos.file(
                id = 1,
                quality = VideoQuality.HD,
                width = 1920,
                height = 1080,
                fileType = "video/webm",
            )

        // When the options are built
        // Then the list is empty, and the caller shows an error rather than a blank player
        assertTrue(buildPlaybackOptions(listOf(webm)).isEmpty())
    }

    // ---- AC-03 / AC-04: device capability ----

    @Test
    fun `AC-03 a rendition beyond the device decoder is never chosen to start with`() {
        // Given a device that tops out at 1280x720, and a video offering 1080x1920
        val files = TestVideos.capturedEucalyptusFiles()

        // When the initial rendition is chosen
        val chosen = selectInitialRendition(files, capableOf(1280, 720))

        // Then the 1080x1920 stream is rejected, because this device would fail to decode it
        assertNotNull(chosen)
        assertFalse("chose a stream the device cannot decode", chosen!!.width == 1080)
        // And the best stream it CAN decode is used instead
        assertEquals(720, chosen.width)
        assertEquals(1280, chosen.height)
    }

    @Test
    fun `AC-03 orientation does not matter to the decoder limit`() {
        // Given a decoder advertising 1920x1080 and a portrait 1080x1920 stream
        val portrait = TestVideos.file(id = 1, quality = VideoQuality.HD, width = 1080, height = 1920)

        // When the initial rendition is chosen
        val chosen = selectInitialRendition(listOf(portrait), capableOf(1920, 1080))

        // Then the portrait stream is accepted: a decoder that does 1920x1080 also does 1080x1920
        assertEquals(portrait, chosen)
    }

    @Test
    fun `AC-04 unknown capabilities fall back to the spec 001 rule`() {
        // Given a device that cannot be interrogated
        val files = TestVideos.capturedEucalyptusFiles()

        // When the initial rendition is chosen
        val chosen = selectInitialRendition(files, unknownCapabilities)

        // Then the spec 001 choice is used unchanged, so playback is still attempted
        assertEquals(10253142L, chosen?.id)
        assertEquals(1080, chosen?.width)
    }

    @Test
    fun `AC-04 a device below every rendition still gets the smallest stream rather than nothing`() {
        // Given a device more limited than the smallest rendition on offer
        val files = TestVideos.capturedEucalyptusFiles()

        // When the initial rendition is chosen
        val chosen = selectInitialRendition(files, capableOf(176, 144))

        // Then the smallest stream is attempted: the reported limit is a hint, not a guarantee,
        // and failing to try at all would be worse than trying and falling back
        assertEquals(240, chosen?.width)
    }

    @Test
    fun `AC-04 no renditions means no choice, whatever the device can do`() {
        // Given a video with nothing playable
        // When the initial rendition is chosen
        // Then there is nothing to return
        assertNull(selectInitialRendition(emptyList(), capableOf(1920, 1080)))
    }

    // ---- AC-08: aspect ratio ----

    @Test
    fun `AC-08 a portrait video reports its true ratio and not 16 by 9`() {
        // Given the captured portrait video
        val ratio = VideoDimensions.aspectRatio(width = 1080, height = 1920)

        // Then the ratio is 9:16, the bug that stretched every Pexels video
        assertEquals(1080f / 1920f, ratio, 0.0001f)
        assertTrue("a portrait video must not report a landscape ratio", ratio < 1f)
        assertTrue(VideoDimensions.isPortrait(1080, 1920))
    }

    @Test
    fun `AC-08 a landscape video reports a landscape ratio`() {
        // Given a 1920x1080 video
        val ratio = VideoDimensions.aspectRatio(width = 1920, height = 1080)

        // Then it is wider than tall
        assertEquals(1920f / 1080f, ratio, 0.0001f)
        assertFalse(VideoDimensions.isPortrait(1920, 1080))
    }

    @Test
    fun `AC-08 missing dimensions fall back instead of dividing by zero`() {
        // Given videos the API reported without usable dimensions
        // When the ratio is computed
        // Then the fallback is used and nothing throws
        assertEquals(VideoDimensions.FALLBACK_ASPECT_RATIO, VideoDimensions.aspectRatio(0, 0), 0.0001f)
        assertEquals(VideoDimensions.FALLBACK_ASPECT_RATIO, VideoDimensions.aspectRatio(1080, 0), 0.0001f)
        assertEquals(VideoDimensions.FALLBACK_ASPECT_RATIO, VideoDimensions.aspectRatio(-4, 3), 0.0001f)
    }

    @Test
    fun `AC-08 the ratio label is reduced for display`() {
        // Given common resolutions
        // When their labels are built
        // Then they read as ratios rather than as raw pixels
        assertEquals("9:16", VideoDimensions.ratioLabel(1080, 1920))
        assertEquals("16:9", VideoDimensions.ratioLabel(1920, 1080))
        assertEquals("—", VideoDimensions.ratioLabel(0, 0))
    }

    @Test
    fun `AC-14 an unlabelled rendition falls back to a resolution-derived quality label`() {
        // Given files the API returned with quality: null — common in the live search results
        val uhd = TestVideos.file(id = 1, quality = VideoQuality.UNKNOWN, width = 2160, height = 3840)
        val fullHd = TestVideos.file(id = 2, quality = VideoQuality.UNKNOWN, width = 1080, height = 1920)
        val hd = TestVideos.file(id = 3, quality = VideoQuality.UNKNOWN, width = 720, height = 1280)
        val labelled = TestVideos.file(id = 4, quality = VideoQuality.HD, width = 720, height = 1280)

        // Then the badge reads something meaningful instead of the literal "UNKNOWN"
        assertEquals("4K", uhd.qualityLabel)
        assertEquals("1080p", fullHd.qualityLabel)
        assertEquals("720p", hd.qualityLabel)
        // And a labelled file still reports its own tier
        assertEquals("HD", labelled.qualityLabel)
    }
}
