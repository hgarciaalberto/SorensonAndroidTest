package com.sorenson.androidtest.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.state.rememberPresentationState
import com.sorenson.androidtest.R

/**
 * Plays [url] inside the app on a Compose-native Media3 surface.
 *
 * Three deliberate choices:
 *
 * 1. **The player is owned by this composable, not by a ViewModel.** It is created and released in a
 *    [DisposableEffect] keyed on [url]. That is what keeps `androidx.media3` out of the ViewModels,
 *    which in turn keeps them constructible in plain JVM tests with no Robolectric.
 * 2. **`PlayerSurface` rather than `AndroidView { PlayerView }`.** Media3 1.10 ships a real Compose
 *    surface, so no interop wrapper is needed.
 * 3. **The surface is covered until the first frame arrives.** `PresentationState.coverSurface` is
 *    true until then, so a placeholder is drawn instead of the black rectangle a raw surface shows
 *    while buffering.
 *
 * Everything in `androidx.media3.ui.compose` is annotated `@UnstableApi`; that is the norm for
 * Media3, where only the `Player` interface itself is stable.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(
    url: String,
    modifier: Modifier = Modifier,
) {
    // The IDE preview renderer has no real MediaCodec, so building an ExoPlayer there throws or
    // hangs and every preview of a screen containing a player renders red. Draw a stand-in instead.
    if (LocalInspectionMode.current) {
        PlayerPreviewPlaceholder(modifier)
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val player =
        remember(url) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(url))
                prepare()
                playWhenReady = true
            }
        }

    // Release on leaving composition or on a new URL: without this the codec would leak and, on a
    // low-end device, a handful of visits would exhaust the decoder pool.
    DisposableEffect(player) {
        onDispose { player.release() }
    }

    // Stop playback when the app goes to the background, and resume when it returns.
    DisposableEffect(lifecycleOwner, player) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> player.pause()
                    Lifecycle.Event.ON_START -> player.playWhenReady = true
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Playback can fail after the media loads fine — a decoder that cannot handle the stream, a
    // network drop mid-play. Without this the surface would sit on a spinner forever with no
    // explanation and no way out, which is exactly the "broken player surface" the spec rules out.
    var playbackError by remember(player) { mutableStateOf<PlaybackException?>(null) }

    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    playbackError = error
                }
            }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    val presentationState = rememberPresentationState(player)

    Box(modifier = modifier.background(Color.Black)) {
        PlayerSurface(player = player, modifier = Modifier.fillMaxSize())

        when {
            playbackError != null ->
                PlaybackErrorOverlay(
                    onRetry = {
                        playbackError = null
                        player.prepare()
                        player.playWhenReady = true
                    },
                )

            presentationState.coverSurface ->
                // No frame has been rendered yet: show progress rather than a black rectangle.
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
        }
    }
}

/** Stand-in drawn instead of a real player when rendering inside the IDE preview. */
@Composable
private fun PlayerPreviewPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.player_preview_placeholder),
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
        )
    }
}

/** Shown over the surface when playback itself fails, as opposed to the metadata request failing. */
@Composable
private fun PlaybackErrorOverlay(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.error_playback),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

@Preview(name = "Playback error overlay", showBackground = true)
@Composable
private fun PreviewPlaybackErrorOverlay() {
    Box(modifier = Modifier.background(Color.Black)) {
        PlaybackErrorOverlay(onRetry = {})
    }
}
