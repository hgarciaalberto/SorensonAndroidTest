package com.sorenson.androidtest.navigation

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Type-safe routes are serialized by Navigation Compose, so a broken `@Serializable` contract
 * only shows up at runtime. These tests keep the contract honest on the JVM.
 */
class RouteTest {
    private val json = Json

    @Test
    fun `video detail route survives a serialization round trip with its argument`() {
        // Given a destination carrying an argument
        val original = Route.VideoDetail(videoId = 6963395)

        // When it is serialized and read back
        val restored = json.decodeFromString<Route.VideoDetail>(json.encodeToString(original))

        // Then the argument is preserved
        assertEquals(original, restored)
        assertEquals(6963395, restored.videoId)
    }

    @Test
    fun `catalog route is a singleton destination`() {
        // Given the start destination
        val restored = json.decodeFromString<Route.Catalog>(json.encodeToString(Route.Catalog))

        // Then it resolves back to the same object
        assertEquals(Route.Catalog, restored)
    }

    @Test
    fun `AC-04 the detail route carries the video id and nothing else`() {
        // Given the destination opened when a catalog row is tapped
        val route = Route.VideoDetail(videoId = 6963395)

        // When the route is serialized the way Navigation Compose serializes it
        val encoded = json.encodeToString(route)

        // Then the id is the only payload travelling between destinations: no video object, no
        // thumbnail URL, no author. The detail screen re-fetches by id, which is what gives it its
        // own loading and error states.
        assertEquals("""{"videoId":6963395}""", encoded)
    }
}
