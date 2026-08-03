package com.sorenson.androidtest.domain.usecase

import com.sorenson.androidtest.domain.model.VideoFile

/**
 * Largest decodable frame size this device reports for H.264, in pixels.
 *
 * A `fun interface` in `domain` so the selection rule stays a pure JVM test target; the Android
 * implementation that talks to `MediaCodecList` lives in the `data` layer.
 */
fun interface VideoDecoderCapabilities {
    /** `null` when the device cannot be interrogated — callers then fall back to the default rule. */
    fun maxDecodableSize(): DecoderSize?
}

/** Maximum frame the decoder accepts. Orientation-agnostic: a decoder that does 1920x1080 also does 1080x1920. */
data class DecoderSize(
    val width: Int,
    val height: Int,
) {
    private val longEdge get() = maxOf(width, height)
    private val shortEdge get() = minOf(width, height)

    fun canDecode(
        fileWidth: Int,
        fileHeight: Int,
    ): Boolean = maxOf(fileWidth, fileHeight) <= longEdge && minOf(fileWidth, fileHeight) <= shortEdge
}

/**
 * Chooses the rendition playback should *start* on, refusing anything this device cannot decode.
 *
 * Spec 001 picked a stream and, if the decoder rejected it, playback simply died — which is exactly
 * what happened on the emulator, whose software decoder cannot handle 1080p even though
 * `format_supported` reported `YES`. Asking the platform first turns that dead end into a stream
 * that plays.
 *
 * When capabilities are unknown the spec 001 rule is used unchanged, so an uninterrogable device
 * still attempts playback rather than being blocked.
 */
class SelectInitialRendition(
    private val buildPlaybackOptions: BuildPlaybackOptions = BuildPlaybackOptions(),
    private val selectPlaybackFile: SelectPlaybackFile = SelectPlaybackFile(),
) {
    operator fun invoke(
        files: List<VideoFile>,
        capabilities: VideoDecoderCapabilities,
    ): VideoFile? {
        val fallback = selectPlaybackFile(files)
        val limit = capabilities.maxDecodableSize() ?: return fallback

        val decodable = buildPlaybackOptions(files).filter { limit.canDecode(it.width, it.height) }
        // Everything is beyond this decoder: try the smallest rather than refusing outright, since
        // the reported limit is a hint and the smallest stream is the likeliest to work.
        if (decodable.isEmpty()) return buildPlaybackOptions(files).lastOrNull()

        // Prefer the default rule when the device can actually decode its choice, so the hd cap of
        // spec 001 still applies; otherwise take the best decodable stream.
        return fallback?.takeIf { limit.canDecode(it.width, it.height) } ?: decodable.first()
    }
}
