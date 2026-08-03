package com.sorenson.androidtest.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Spacing tokens, on the 4dp grid required by the project conventions.
 *
 * A single [ScreenMargin] rather than 16.dp scattered across files: spec 003 asks that content never
 * sit flush against the screen edges, and one token is what makes that checkable instead of a habit.
 */
object Dimens {
    /** Horizontal inset applied to the content of every screen. */
    val ScreenMargin = 16.dp

    /** Gap between list items. */
    val ItemSpacing = 12.dp

    /** Gap between elements inside a card or a metadata block. */
    val InnerSpacing = 8.dp

    /** Gap between logical sections. */
    val SectionSpacing = 24.dp
}
