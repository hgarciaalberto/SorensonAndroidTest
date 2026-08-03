package com.sorenson.androidtest.domain.util

/**
 * Every failure the feature can surface, as a closed set.
 *
 * A `Throwable` never crosses the repository boundary: `data` maps transport and HTTP failures onto
 * one of these variants, and `ui` maps each variant onto a string resource. That keeps `domain` free
 * of both `java.io` plumbing and `R`, and makes the failure table of AC-11 exhaustively checkable by
 * the compiler.
 */
sealed interface VideoError {
    /** The device could not reach the host at all (DNS failure, refused connection, airplane mode). */
    data object NoInternet : VideoError

    /** The request was accepted by the socket layer but no response arrived in time. */
    data object Timeout : VideoError

    /** HTTP 401 or 403 — the API key is missing, rejected or not allowed to perform the call. */
    data object Unauthorized : VideoError

    /** HTTP 404 — the requested video does not exist. */
    data object NotFound : VideoError

    /** HTTP 400. Carries the `code` field of the Pexels error body verbatim. */
    data class BadRequest(
        val code: String,
    ) : VideoError

    /**
     * HTTP 429. [resetEpochSeconds] mirrors the `x-ratelimit-reset` header when it is present and
     * parseable, and is `null` otherwise. The value is carried even though this spec only renders a
     * plain message, so surfacing the wait time later is a `ui`-only change.
     */
    data class RateLimited(
        val resetEpochSeconds: Long?,
    ) : VideoError

    /** Any 5xx. Carries the status code so the message can stay generic without losing the detail. */
    data class Server(
        val httpCode: Int,
    ) : VideoError

    /** The payload could not be decoded: malformed, truncated, or contractually different. */
    data object Serialization : VideoError

    /** Anything the mapper could not classify. [description] is never `null` in practice. */
    data class Unknown(
        val description: String?,
    ) : VideoError
}
