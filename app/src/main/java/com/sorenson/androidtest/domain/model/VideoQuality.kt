package com.sorenson.androidtest.domain.model

/**
 * Quality tier of a downloadable video file.
 *
 * [tier] gives the ordering the playback selector ranks on: an unrecognised `quality` string maps to
 * [UNKNOWN] and therefore ranks *below* [SD], so a file we cannot classify never wins over one we
 * can. The API repeats the same `quality` value at different resolutions, so the tier alone is never
 * enough to pick a file — see `SelectPlaybackFile`.
 */
enum class VideoQuality(
    val tier: Int,
) {
    UNKNOWN(0),
    SD(1),
    HD(2),
    UHD(3),
    ;

    companion object {
        /** Maps the raw `quality` string of the API onto a tier, defaulting to [UNKNOWN]. */
        fun fromApiValue(raw: String?): VideoQuality =
            when (raw?.trim()?.lowercase()) {
                "sd" -> SD
                "hd" -> HD
                "uhd" -> UHD
                else -> UNKNOWN
            }
    }
}
