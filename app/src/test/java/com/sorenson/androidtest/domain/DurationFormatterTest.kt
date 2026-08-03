package com.sorenson.androidtest.domain

import com.sorenson.androidtest.domain.util.DurationFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Covers the `m:ss` duration rendering shown on both the catalog row (AC-02) and the detail
 * metadata (AC-06). Pure function, so the boundaries are cheap to pin down exhaustively.
 */
class DurationFormatterTest {
    @Test
    fun `AC-02 seven seconds renders as 0-07 with the seconds zero padded`() {
        // Given the duration of the shortest video in the captured page
        val seconds = 7

        // When it is formatted
        val formatted = DurationFormatter.format(seconds)

        // Then the seconds are padded to two digits and the minutes are present
        assertEquals("0:07", formatted)
    }

    @Test
    fun `AC-02 ninety five seconds renders as 1-35`() {
        // Given a duration above a minute
        val seconds = 95

        // When it is formatted
        val formatted = DurationFormatter.format(seconds)

        // Then it carries over into minutes instead of overflowing the seconds field
        assertEquals("1:35", formatted)
    }

    @Test
    fun `AC-06 the minute boundary renders as 0-59 and 1-00 either side`() {
        // Given the two durations either side of the carry
        // When both are formatted
        // Then neither rounds into the other
        assertEquals("0:59", DurationFormatter.format(59))
        assertEquals("1:00", DurationFormatter.format(60))
    }

    @Test
    fun `AC-06 a zero duration renders as 0-00 rather than as an empty string`() {
        // Given a video the API reports as zero seconds long
        // When it is formatted
        // Then the row still shows a well-formed duration
        assertEquals("0:00", DurationFormatter.format(0))
    }

    @Test
    fun `AC-06 an hour renders as 60-00 because minutes are not capped at sixty`() {
        // Given a one-hour duration
        val seconds = 3600

        // When it is formatted
        val formatted = DurationFormatter.format(seconds)

        // Then minutes keep counting; the format is m:ss, not h:mm:ss
        assertEquals("60:00", formatted)
    }
}
