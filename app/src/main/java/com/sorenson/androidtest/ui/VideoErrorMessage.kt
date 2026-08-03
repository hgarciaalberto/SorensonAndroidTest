package com.sorenson.androidtest.ui

import androidx.annotation.StringRes
import com.sorenson.androidtest.domain.util.VideoError

/**
 * Maps a [VideoError] onto the string resource that explains it to the user.
 *
 * This is the only place in the app that knows both about [VideoError] and about `R`. Keeping the
 * mapping here is what allows `domain` to stay a pure Kotlin layer with no Android dependency, and
 * what makes "every variant has its own message" a compile-time exhaustive `when`.
 */
@StringRes
fun videoErrorMessage(error: VideoError): Int = TODO("T7 — implemented in the /implement phase")
