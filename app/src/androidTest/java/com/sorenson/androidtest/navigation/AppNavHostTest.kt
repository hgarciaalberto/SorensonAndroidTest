package com.sorenson.androidtest.navigation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sorenson.androidtest.ui.theme.SorensonTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end check of the navigation scaffolding: the arguments declared on a type-safe route
 * really do reach the destination composable.
 */
@RunWith(AndroidJUnit4::class)
class AppNavHostTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun clickingAnItemNavigatesToDetailWithItsArguments() {
        // Given the app on its start destination
        composeRule.setContent {
            SorensonTheme {
                AppNavHost()
            }
        }
        composeRule.onNodeWithText("First item").assertExists()

        // When the first item is opened
        composeRule.onNodeWithText("First item").performClick()

        // Then the detail screen shows the arguments it received
        composeRule.onNodeWithText("Detail").assertExists()
        composeRule.onNodeWithText("Item id: 1").assertExists()
    }
}
