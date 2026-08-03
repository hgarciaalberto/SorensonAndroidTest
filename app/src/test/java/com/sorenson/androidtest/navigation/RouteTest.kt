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
}
