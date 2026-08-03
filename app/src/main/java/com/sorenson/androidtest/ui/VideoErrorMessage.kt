package com.sorenson.androidtest.ui

import androidx.annotation.StringRes
import com.sorenson.androidtest.R
import com.sorenson.androidtest.domain.util.VideoError

/**
 * Maps a [VideoError] onto the string resource that explains it to the user.
 *
 * This is the only place in the app that knows both about [VideoError] and about `R`. Keeping the
 * mapping here is what allows `domain` to stay a pure Kotlin layer with no Android dependency, and
 * what makes "every variant has its own message" a compile-time exhaustive `when`.
 */
@StringRes
fun videoErrorMessage(error: VideoError): Int =
    // Exhaustive by construction: adding a variant to the sealed interface breaks this `when` at
    // compile time, so a new failure can never silently reach the user with no message.
    when (error) {
        VideoError.NoInternet -> R.string.error_no_internet
        VideoError.Timeout -> R.string.error_timeout
        VideoError.Unauthorized -> R.string.error_unauthorized
        VideoError.NotFound -> R.string.error_not_found
        is VideoError.BadRequest -> R.string.error_bad_request
        is VideoError.RateLimited -> R.string.error_rate_limited
        is VideoError.Server -> R.string.error_server
        VideoError.Serialization -> R.string.error_serialization
        is VideoError.Unknown -> R.string.error_unknown
    }
