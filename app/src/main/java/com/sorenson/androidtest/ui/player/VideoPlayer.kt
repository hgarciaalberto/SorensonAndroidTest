package com.sorenson.androidtest.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.state.rememberPresentationState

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

    val presentationState = rememberPresentationState(player)

    Box(modifier = modifier.background(Color.Black)) {
        PlayerSurface(player = player, modifier = Modifier.fillMaxSize())

        if (presentationState.coverSurface) {
            // No frame has been rendered yet: show progress rather than a black rectangle.
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}
