package com.sorenson.androidtest.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sorenson.androidtest.R
import com.sorenson.androidtest.ui.screens.catalog.CatalogItemUi
import com.sorenson.androidtest.ui.theme.SorensonTheme

/**
 * One catalog row: thumbnail, author and duration.
 *
 * The whole card is a single click target with a 48dp minimum height, and the thumbnail's
 * content description names the author rather than saying "image", so the row is meaningful to a
 * screen reader.
 */
@Composable
fun VideoRow(
    item: CatalogItemUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = stringResource(R.string.catalog_thumbnail_description, item.authorName),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                )
                DurationBadge(
                    duration = item.formattedDuration,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                )
            }
            Text(
                text = item.authorName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DurationBadge(
    duration: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = duration,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier =
            modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Preview(name = "Video row", showBackground = true)
@Composable
private fun PreviewVideoRow() {
    SorensonTheme {
        VideoRow(
            item =
                CatalogItemUi(
                    id = 6963395,
                    thumbnailUrl = "https://images.pexels.com/videos/6963395/thumbnail.jpeg",
                    authorName = "Cup of  Couple",
                    formattedDuration = "0:07",
                ),
            onClick = {},
        )
    }
}

@Preview(name = "Video row — long author name", showBackground = true)
@Composable
private fun PreviewVideoRowLongAuthor() {
    SorensonTheme {
        VideoRow(
            item =
                CatalogItemUi(
                    id = 5386411,
                    thumbnailUrl = "https://images.pexels.com/videos/5386411/thumbnail.jpeg",
                    authorName = "A studio with an unusually long author name that must not wrap",
                    formattedDuration = "12:04",
                ),
            onClick = {},
        )
    }
}
