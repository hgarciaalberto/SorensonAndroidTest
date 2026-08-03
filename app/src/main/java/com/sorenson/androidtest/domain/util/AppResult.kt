package com.sorenson.androidtest.domain.util

/**
 * Outcome of an operation that can fail with a [VideoError].
 *
 * The repository returns this instead of throwing, so the only vocabulary the `ui` layer has for
 * failure is [VideoError] — there are no `catch` blocks above `data`.
 */
sealed interface AppResult<out D> {
    data class Success<out D>(
        val data: D,
    ) : AppResult<D>

    data class Failure(
        val error: VideoError,
    ) : AppResult<Nothing>
}
