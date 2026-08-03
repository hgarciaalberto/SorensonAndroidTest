package com.sorenson.androidtest.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.sorenson.androidtest.ui.screens.detail.DetailScreen
import com.sorenson.androidtest.ui.screens.home.HomeScreen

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
        startDestination = Route.Home,
        modifier = modifier,
    ) {
        composable<Route.Home> {
            HomeScreen(
                onItemClick = { itemId, title ->
                    navController.navigate(Route.Detail(itemId = itemId, title = title))
                },
            )
        }

        composable<Route.Detail> { backStackEntry ->
            val detail = backStackEntry.toRoute<Route.Detail>()
            DetailScreen(
                itemId = detail.itemId,
                title = detail.title,
                onBack = navController::navigateUp,
            )
        }
    }
}
