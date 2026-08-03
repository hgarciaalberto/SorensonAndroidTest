package com.sorenson.androidtest.ui

import com.sorenson.androidtest.domain.util.VideoError
import com.sorenson.androidtest.testing.SourceTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The `ui` half of AC-11: every failure the domain can produce has its own message, and the mapping
 * that knows about `R` lives here and only here.
 */
class VideoErrorMessageTest {
    /** One instance of every variant of the sealed error model. */
    private val everyVariant: List<VideoError> =
        listOf(
            VideoError.NoInternet,
            VideoError.Timeout,
            VideoError.Unauthorized,
            VideoError.NotFound,
            VideoError.BadRequest(code = "No query param given"),
            VideoError.RateLimited(resetEpochSeconds = 1_750_000_000L),
            VideoError.Server(httpCode = 503),
            VideoError.Serialization,
            VideoError.Unknown(description = "HTTP 418"),
        )

    @Test
    fun `AC-11 every VideoError variant resolves to a non zero string resource`() {
        // Given every variant of the error model
        // When each is mapped to a message
        val resourceIds = everyVariant.map { videoErrorMessage(it) }

        // Then none of them falls through to a missing resource
        assertEquals(everyVariant.size, resourceIds.size)
        assertTrue("Some variants mapped to 0: $resourceIds", resourceIds.none { it == 0 })
    }

    @Test
    fun `AC-11 no two VideoError variants share the same string resource`() {
        // Given every variant of the error model
        // When each is mapped to a message
        val resourceIds = everyVariant.map { videoErrorMessage(it) }

        // Then each failure reads differently to the user: a timeout is not "no internet"
        assertEquals(
            "Duplicate messages across variants: $resourceIds",
            everyVariant.size,
            resourceIds.toSet().size,
        )
    }

    @Test
    fun `AC-11 the same variant always maps to the same resource regardless of its payload`() {
        // Given two Server failures with different status codes
        val first = videoErrorMessage(VideoError.Server(httpCode = 500))
        val second = videoErrorMessage(VideoError.Server(httpCode = 503))

        // When they are compared
        // Then the payload is carried for logging, not for choosing a different message
        assertEquals(first, second)
    }

    @Test
    fun `AC-11 the domain layer never references R`() {
        // Given every Kotlin file of the domain layer
        val domainSources = SourceTree.mainSources("domain")

        // When they are scanned for a reference to the generated resource class
        val offenders =
            domainSources.filter { file ->
                val text = file.readText()
                text.contains("com.sorenson.androidtest.R") ||
                    Regex("\\bR\\.(string|drawable|plurals)\\b").containsMatchIn(text)
            }

        // Then there are none: string resources are a ui concern, so domain stays pure Kotlin
        assertTrue("domain must not depend on R, but these do: ${offenders.map { it.name }}", offenders.isEmpty())
    }
}
