package com.sorenson.androidtest.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sorenson.androidtest.R
import com.sorenson.androidtest.domain.util.VideoError
import com.sorenson.androidtest.ui.theme.SorensonTheme
import com.sorenson.androidtest.ui.videoErrorMessage

/** Shared full-screen loading state. */
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
    }
}

/**
 * Shared full-screen error state with a retry action.
 *
 * The message comes from [videoErrorMessage], so every [VideoError] variant reads differently and
 * the mapping stays in one place.
 */
@Composable
fun ErrorState(
    error: VideoError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(videoErrorMessage(error)),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

/** Shared empty state, used when a successful response simply carried no videos. */
@Composable
fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.catalog_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(name = "Loading", showBackground = true)
@Composable
private fun PreviewLoadingState() {
    SorensonTheme { LoadingState() }
}

@Preview(name = "Error — no internet", showBackground = true)
@Composable
private fun PreviewErrorState() {
    SorensonTheme { ErrorState(error = VideoError.NoInternet, onRetry = {}) }
}

@Preview(name = "Error — rate limited", showBackground = true)
@Composable
private fun PreviewErrorStateRateLimited() {
    SorensonTheme {
        ErrorState(error = VideoError.RateLimited(resetEpochSeconds = null), onRetry = {})
    }
}

@Preview(name = "Empty", showBackground = true)
@Composable
private fun PreviewEmptyState() {
    SorensonTheme { EmptyState() }
}
