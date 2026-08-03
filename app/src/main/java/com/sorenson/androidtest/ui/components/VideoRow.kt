package com.sorenson.androidtest.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import com.sorenson.androidtest.ui.theme.Dimens
import com.sorenson.androidtest.ui.theme.SorensonTheme

/**
 * One catalog row.
 *
 * Shows the thumbnail, the author, the duration, and — added in spec 003 — the source resolution,
 * the best quality tier available and the aspect ratio, so the list is informative rather than three
 * mostly-empty fields.
 *
 * The whole card is a single click target with a 48dp minimum height, and the thumbnail's content
 * description names the author instead of saying "image", so the row means something to a screen
 * reader.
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
            modifier = Modifier.padding(Dimens.ItemSpacing),
            verticalArrangement = Arrangement.spacedBy(Dimens.InnerSpacing),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                // The thumbnail is a still image, not the video, so a 16:9 crop is a layout choice
                // here rather than the aspect-ratio bug that spec 003 fixes in the player.
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = stringResource(R.string.catalog_thumbnail_description, item.authorName),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                )
                Badge(
                    text = item.formattedDuration,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(Dimens.InnerSpacing),
                )
                if (item.bestQualityLabel.isNotBlank()) {
                    Badge(
                        text = item.bestQualityLabel,
                        modifier = Modifier.align(Alignment.TopStart).padding(Dimens.InnerSpacing),
                    )
                }
            }

            Text(
                text = item.authorName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.InnerSpacing)) {
                MetaChip(text = item.resolutionLabel)
                MetaChip(text = item.aspectRatioLabel)
                MetaChip(
                    text = stringResource(R.string.catalog_rendition_count, item.renditionCount),
                )
            }
        }
    }
}

@Composable
private fun Badge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier =
            modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = Dimens.InnerSpacing, vertical = 4.dp),
    )
}

@Composable
private fun MetaChip(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = Dimens.InnerSpacing, vertical = 4.dp),
    )
}

private val previewItem =
    CatalogItemUi(
        id = 6963395,
        thumbnailUrl = "https://images.pexels.com/videos/6963395/thumbnail.jpeg",
        authorName = "Cup of  Couple",
        formattedDuration = "0:07",
        resolutionLabel = "1080x1920",
        bestQualityLabel = "HD",
        aspectRatioLabel = "9:16",
        renditionCount = 5,
    )

@Preview(name = "Video row", showBackground = true)
@Composable
private fun PreviewVideoRow() {
    SorensonTheme { VideoRow(item = previewItem, onClick = {}) }
}

@Preview(name = "Video row — long author name", showBackground = true)
@Composable
private fun PreviewVideoRowLongAuthor() {
    SorensonTheme {
        VideoRow(
            item =
                previewItem.copy(
                    id = 5386411,
                    authorName = "A studio with an unusually long author name that must not wrap",
                    formattedDuration = "12:04",
                    resolutionLabel = "2160x4096",
                    aspectRatioLabel = "135:256",
                    renditionCount = 7,
                ),
            onClick = {},
        )
    }
}

@Preview(name = "Badge", showBackground = true)
@Composable
private fun PreviewBadge() {
    SorensonTheme { Badge(text = "0:07") }
}

@Preview(name = "Meta chip", showBackground = true)
@Composable
private fun PreviewMetaChip() {
    SorensonTheme { MetaChip(text = "1080x1920") }
}
