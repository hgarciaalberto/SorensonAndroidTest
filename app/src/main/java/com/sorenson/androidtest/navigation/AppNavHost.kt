package com.sorenson.androidtest.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.sorenson.androidtest.ui.screens.catalog.CatalogScreen
import com.sorenson.androidtest.ui.screens.detail.VideoDetailScreen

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
            CatalogScreen(
                onVideoClick = { videoId -> navController.navigate(Route.VideoDetail(videoId)) },
            )
        }

        composable<Route.VideoDetail> { backStackEntry ->
            // The destination is the only place that touches the navigation runtime: it resolves the
            // route here and hands the ViewModel a plain Int.
            val detail = backStackEntry.toRoute<Route.VideoDetail>()
            VideoDetailScreen(
                videoId = detail.videoId,
                onBack = navController::navigateUp,
            )
        }
    }
}
