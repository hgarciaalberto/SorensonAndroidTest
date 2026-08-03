package com.sorenson.androidtest.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe navigation routes.
 *
 * Every destination is a [Serializable] object or data class. Arguments travel as constructor
 * parameters, so the compiler — not a string key — guarantees they exist and have the right type.
 * Read them back inside a destination with `navBackStackEntry.toRoute<Route>()`.
 */
sealed interface Route {
    @Serializable
    data object Home : Route

    @Serializable
    data class Detail(
        val itemId: String,
        val title: String,
    ) : Route
}
