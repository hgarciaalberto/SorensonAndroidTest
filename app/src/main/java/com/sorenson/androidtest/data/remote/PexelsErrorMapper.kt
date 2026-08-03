package com.sorenson.androidtest.data.remote

import com.sorenson.androidtest.data.remote.dto.PexelsErrorDto
import com.sorenson.androidtest.domain.util.VideoError
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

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
    fun map(throwable: Throwable): VideoError =
        when (throwable) {
            // Ordered before IOException: SocketTimeoutException is one, but retrying a timeout is
            // meaningful in a way that retrying "no connection at all" is not.
            is SocketTimeoutException -> VideoError.Timeout
            is HttpException -> mapHttp(throwable)
            is SerializationException -> VideoError.Serialization
            is IOException -> VideoError.NoInternet
            else -> VideoError.Unknown(throwable.describe())
        }

    private fun mapHttp(exception: HttpException): VideoError =
        when (val code = exception.code()) {
            HTTP_BAD_REQUEST -> VideoError.BadRequest(code = exception.apiErrorCode() ?: "Bad Request")
            HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> VideoError.Unauthorized
            HTTP_NOT_FOUND -> VideoError.NotFound
            HTTP_TOO_MANY_REQUESTS -> VideoError.RateLimited(resetEpochSeconds = exception.rateLimitReset())
            in SERVER_ERROR_RANGE -> VideoError.Server(httpCode = code)
            else -> VideoError.Unknown("HTTP $code")
        }

    /** The `code` field of the Pexels error body, or `null` when the body is absent or unreadable. */
    private fun HttpException.apiErrorCode(): String? =
        runCatching {
            val body = response()?.errorBody()?.string().orEmpty()
            json.decodeFromString<PexelsErrorDto>(body).code
        }.getOrNull()

    /** `x-ratelimit-reset` as an epoch-seconds value, or `null` when absent or not a number. */
    private fun HttpException.rateLimitReset(): Long? =
        response()?.headers()?.get(HEADER_RATE_LIMIT_RESET)?.toLongOrNull()

    private fun Throwable.describe(): String = message?.takeIf { it.isNotBlank() } ?: this::class.java.simpleName

    private companion object {
        const val HTTP_BAD_REQUEST = 400
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_FORBIDDEN = 403
        const val HTTP_NOT_FOUND = 404
        const val HTTP_TOO_MANY_REQUESTS = 429
        val SERVER_ERROR_RANGE = 500..599
        const val HEADER_RATE_LIMIT_RESET = "x-ratelimit-reset"
    }
}
