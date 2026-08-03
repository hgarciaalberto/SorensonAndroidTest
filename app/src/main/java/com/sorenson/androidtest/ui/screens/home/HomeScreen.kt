package com.sorenson.androidtest.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sorenson.androidtest.R
import com.sorenson.androidtest.ui.theme.SorensonTheme

/** A placeholder item, replaced by the real domain model once the exercise is known. */
data class HomeItem(
    val id: String,
    val title: String,
    val subtitle: String,
)

private val sampleItems =
    listOf(
        HomeItem(id = "1", title = "First item", subtitle = "Tap to open the detail screen"),
        HomeItem(id = "2", title = "Second item", subtitle = "Arguments travel type-safely"),
        HomeItem(id = "3", title = "Third item", subtitle = "No string routes anywhere"),
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onItemClick: (itemId: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
    items: List<HomeItem> = sampleItems,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.home_title)) }) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { it.id }) { item ->
                HomeItemCard(
                    item = item,
                    onClick = { onItemClick(item.id, item.title) },
                )
            }
        }
    }
}

@Composable
private fun HomeItemCard(
    item: HomeItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = item.title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(name = "Home — populated", showBackground = true)
@Composable
private fun PreviewHomeScreen() {
    SorensonTheme {
        HomeScreen(onItemClick = { _, _ -> })
    }
}

@Preview(name = "Home — empty", showBackground = true)
@Composable
private fun PreviewHomeScreenEmpty() {
    SorensonTheme {
        HomeScreen(onItemClick = { _, _ -> }, items = emptyList())
    }
}
