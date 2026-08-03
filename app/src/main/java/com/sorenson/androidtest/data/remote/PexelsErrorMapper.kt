package com.sorenson.androidtest.data.remote

import com.sorenson.androidtest.domain.util.VideoError
import kotlinx.serialization.json.Json

/**
 * Turns whatever the network layer throws into a [VideoError].
 *
 * This is the only class in the app that knows about HTTP status codes. It reads the Pexels error
 * body to recover the `code` of a 400, and the `x-ratelimit-reset` response header to recover the
 * reset instant of a 429.
 */
class PexelsErrorMapper(
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    fun map(throwable: Throwable): VideoError = TODO("T4 — implemented in the /implement phase")
}
