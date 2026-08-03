package com.sorenson.androidtest.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.state.rememberPresentationState
import com.sorenson.androidtest.R
import com.sorenson.androidtest.domain.model.VideoDimensions
import com.sorenson.androidtest.domain.model.VideoFile

/**
 * Plays a video inside the app on a Compose-native Media3 surface.
 *
 * @param renditions every playable rendition, best first. Drives both the quality menu and the
 *   automatic downgrade ladder.
 * @param initialIndex the rendition to start on, already filtered against this device's decoder.
 * @param declaredAspectRatio ratio taken from the video metadata, used until the decoded stream
 *   reports its own. **Never a hardcoded 16:9** — Pexels videos are mostly portrait, and forcing
 *   them into a landscape box is exactly what stretched them in spec 001.
 * @param fillAvailableSpace `true` in landscape, where the player owns the whole window.
 *
 * Design notes:
 * - The player is owned here and released in a `DisposableEffect`, never held by a ViewModel, which
 *   is what keeps the ViewModels pure JVM test targets.
 * - Position and chosen rendition live in `rememberSaveable`, so rotation resumes instead of
 *   restarting.
 * - A decoder failure walks one step down the ladder automatically before giving up. That turns the
 *   observed emulator dead end — `c2.goldfish.h264.decoder` refusing 1080p while reporting
 *   `format_supported=YES` — into playback that actually works.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(
    renditions: List<VideoFile>,
    initialIndex: Int,
    declaredAspectRatio: Float,
    modifier: Modifier = Modifier,
    fillAvailableSpace: Boolean = false,
) {
    if (LocalInspectionMode.current || renditions.isEmpty()) {
        PlayerPreviewPlaceholder(modifier.aspectRatio(ratioSafe(declaredAspectRatio)))
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var renditionIndex by rememberSaveable { mutableIntStateOf(initialIndex.coerceIn(renditions.indices)) }
    var positionMs by rememberSaveable { mutableLongStateOf(0L) }
    var playbackFailed by remember { mutableStateOf(false) }
    var downgraded by remember { mutableStateOf(false) }
    var streamAspectRatio by remember { mutableStateOf<Float?>(null) }
    var menuOpen by remember { mutableStateOf(false) }

    val current = renditions[renditionIndex.coerceIn(renditions.indices)]

    val player =
        remember(current.link) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(current.link))
                seekTo(positionMs)
                prepare()
                playWhenReady = true
            }
        }

    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    // Walk one step down the ladder before surfacing a failure: a decoder that
                    // cannot manage 1080p very often handles 720p perfectly well.
                    val next = renditionIndex + 1
                    if (next in renditions.indices) {
                        positionMs = 0L
                        renditionIndex = next
                        downgraded = true
                    } else {
                        playbackFailed = true
                    }
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    // The decoded stream is authoritative; applied without recreating the player.
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        streamAspectRatio = VideoDimensions.aspectRatio(videoSize.width, videoSize.height)
                    }
                }
            }
        player.addListener(listener)
        onDispose {
            positionMs = player.currentPosition
            player.removeListener(listener)
            player.release()
        }
    }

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
    val ratio = ratioSafe(streamAspectRatio ?: declaredAspectRatio)

    Box(
        modifier = modifier.then(if (fillAvailableSpace) Modifier.fillMaxSize() else Modifier).background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        // The surface always keeps the video's true ratio and is letterboxed inside whatever box
        // the caller sized. `matchHeightConstraintsFirst` matters for portrait video: fitting width
        // first would make a 9:16 clip ~2000dp tall and push every metadata field off the screen,
        // which is exactly what the instrumented test caught.
        PlayerSurface(
            player = player,
            modifier = Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = true),
        )

        when {
            playbackFailed ->
                PlaybackErrorOverlay(
                    onRetry = {
                        playbackFailed = false
                        renditionIndex = initialIndex.coerceIn(renditions.indices)
                        positionMs = 0L
                    },
                )

            presentationState.coverSurface ->
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
        }

        if (!playbackFailed && renditions.size > 1) {
            QualityControl(
                renditions = renditions,
                currentIndex = renditionIndex,
                downgraded = downgraded,
                expanded = menuOpen,
                onExpandedChange = { menuOpen = it },
                onSelect = { index ->
                    positionMs = player.currentPosition
                    renditionIndex = index
                    downgraded = false
                    menuOpen = false
                },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            )
        }
    }
}

/** Guards `Modifier.aspectRatio`, which throws on a non-positive or non-finite ratio. */
private fun ratioSafe(ratio: Float): Float =
    if (ratio > 0f && ratio.isFinite()) ratio else VideoDimensions.FALLBACK_ASPECT_RATIO

/** Quality menu, plus the notice shown when the player downgraded on its own. */
@Composable
private fun BoxScope.QualityControl(
    renditions: List<VideoFile>,
    currentIndex: Int,
    downgraded: Boolean,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        if (downgraded) {
            Text(
                text = stringResource(R.string.player_quality_reduced),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier =
                    Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Box {
            IconButton(onClick = { onExpandedChange(true) }) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.player_quality_menu),
                    tint = Color.White,
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
                renditions.forEachIndexed { index, file ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text =
                                    stringResource(
                                        R.string.player_quality_option,
                                        file.qualityLabel,
                                        file.resolutionLabel,
                                    ),
                                style =
                                    if (index == currentIndex) {
                                        MaterialTheme.typography.titleSmall
                                    } else {
                                        MaterialTheme.typography.bodyMedium
                                    },
                            )
                        },
                        onClick = { onSelect(index) },
                    )
                }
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
