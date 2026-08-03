package com.sorenson.androidtest.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * One preview frame of a video. Unused by spec 001 — the catalog and detail screens both show the
 * top-level `image` — but modelled so the payload parses without relying on `ignoreUnknownKeys`.
 */
@Serializable
data class VideoPictureDto(
    val id: Long,
    val nr: Int = 0,
    val picture: String,
)
