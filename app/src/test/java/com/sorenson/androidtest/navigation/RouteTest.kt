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
    fun `detail route survives a serialization round trip with its arguments`() {
        // Given a destination carrying arguments
        val original = Route.Detail(itemId = "42", title = "Second item")

        // When it is serialized and read back
        val restored = json.decodeFromString<Route.Detail>(json.encodeToString(original))

        // Then every argument is preserved
        assertEquals(original, restored)
        assertEquals("42", restored.itemId)
        assertEquals("Second item", restored.title)
    }

    @Test
    fun `detail route preserves arguments containing reserved url characters`() {
        // Given arguments that would break a hand-written string route
        val original = Route.Detail(itemId = "id/with?reserved&chars", title = "Title with spaces")

        // When it is serialized and read back
        val restored = json.decodeFromString<Route.Detail>(json.encodeToString(original))

        // Then the values are untouched
        assertEquals(original, restored)
    }

    @Test
    fun `home route is a singleton destination`() {
        // Given the start destination
        val restored = json.decodeFromString<Route.Home>(json.encodeToString(Route.Home))

        // Then it resolves back to the same object
        assertEquals(Route.Home, restored)
    }
}
