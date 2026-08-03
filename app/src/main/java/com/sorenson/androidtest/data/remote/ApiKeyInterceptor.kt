package com.sorenson.androidtest.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Puts the Pexels key on the `Authorization` header of every outgoing request.
 *
 * The key is injected rather than read from `BuildConfig` here, so this class stays free of
 * generated Android types and the value never appears in a source file.
 */
class ApiKeyInterceptor(
    private val apiKey: String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val authorized =
            chain
                .request()
                .newBuilder()
                .header("Authorization", apiKey)
                .build()
        return chain.proceed(authorized)
    }
}
