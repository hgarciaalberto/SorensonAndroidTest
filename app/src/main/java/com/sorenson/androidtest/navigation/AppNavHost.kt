package com.sorenson.androidtest.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute

/**
 * Navigation graph of the application.
 *
 * Destinations are declared with the type-safe `composable<Route>` DSL: arguments are carried by
 * the route instance itself and recovered with [toRoute], so there are no string routes and no
 * manual argument parsing anywhere in the app.
 */
@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = Route.Catalog,
        modifier = modifier,
    ) {
        composable<Route.Catalog> {
            // Placeholder — replaced by CatalogScreen during the implementation phase.
            Text("Catalog")
        }

        composable<Route.VideoDetail> { backStackEntry ->
            val detail = backStackEntry.toRoute<Route.VideoDetail>()
            // Placeholder — replaced by VideoDetailScreen during the implementation phase.
            Text("Video ${detail.videoId}")
        }
    }
}
