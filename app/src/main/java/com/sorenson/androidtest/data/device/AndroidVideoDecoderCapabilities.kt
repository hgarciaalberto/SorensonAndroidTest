package com.sorenson.androidtest.data.device

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import com.sorenson.androidtest.domain.usecase.DecoderSize
import com.sorenson.androidtest.domain.usecase.VideoDecoderCapabilities

/**
 * Asks the platform what the H.264 decoders on this device can actually handle.
 *
 * This exists because of a concrete failure: on the emulator, `c2.goldfish.h264.decoder` rejects a
 * 1080p stream while ExoPlayer's own `format_supported` check reports `YES`. The format is
 * supported; the decoder cannot keep up with that frame size. Reading
 * `CodecCapabilities.getVideoCapabilities()` answers the real question before playback is attempted.
 *
 * Any failure returns `null` rather than throwing, and the caller falls back to the default rule —
 * an uninterrogable device must still attempt playback.
 */
class AndroidVideoDecoderCapabilities : VideoDecoderCapabilities {
    override fun maxDecodableSize(): DecoderSize? =
        runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS)
                .codecInfos
                .asSequence()
                .filterNot { it.isEncoder }
                .filter { MIME_AVC in it.supportedTypes.map(String::lowercase) }
                .mapNotNull { info -> info.videoCapabilitiesOrNull() }
                // Several decoders usually exist; the best of them is what ExoPlayer will pick.
                .maxByOrNull { it.width.toLong() * it.height.toLong() }
        }.getOrNull()

    private fun MediaCodecInfo.videoCapabilitiesOrNull(): DecoderSize? =
        runCatching {
            val video = getCapabilitiesForType(MIME_AVC).videoCapabilities ?: return null
            DecoderSize(
                width = video.supportedWidths.upper,
                height = video.supportedHeights.upper,
            )
        }.getOrNull()

    private companion object {
        val MIME_AVC: String = MediaFormat.MIMETYPE_VIDEO_AVC
    }
}
