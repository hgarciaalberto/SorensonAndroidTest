package com.sorenson.androidtest.data.remote

import com.sorenson.androidtest.data.remote.dto.PexelsPageDto
import com.sorenson.androidtest.data.remote.dto.VideoDto
import okhttp3.OkHttpClient
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * The two Pexels endpoints this feature needs.
 *
 * Note the doubled `videos` segment on the detail call: `/v1/videos/videos/{id}` is the real,
 * documented path and returns 200. It is not a typo.
 */
interface PexelsApi {
    /** Popular videos, wrapped in paging metadata. */
    @GET("videos/popular")
    suspend fun popular(
        @Query("page") page: Int,
        @Query("per_page") perPage: Int,
    ): PexelsPageDto

    /** A single video, returned as a **bare object** with no wrapper. */
    @GET("videos/videos/{id}")
    suspend fun video(
        @Path("id") id: Int,
    ): VideoDto

    companion object {
        /**
         * Builds the client this feature talks to.
         *
         * This is the single place that owns the two configuration decisions the acceptance criteria
         * pin down: the [ApiKeyInterceptor] that puts the key on the `Authorization` header of every
         * request (AC-13), and the lenient JSON that tolerates fields the app does not model
         * (AC-12). The DI module passes the app-wide [OkHttpClient] — the one Coil also uses — so
         * the auth header is layered on a copy rather than on the shared image-loading stack.
         *
         * @param baseUrl root URL, e.g. `BuildConfig.PEXELS_BASE_URL`.
         * @param apiKey key sent on the `Authorization` header, e.g. `BuildConfig.PEXELS_API_KEY`.
         * @param client base client to derive from; a plain one is built when none is supplied.
         */
        fun create(
            baseUrl: String,
            apiKey: String,
            client: OkHttpClient = OkHttpClient(),
        ): PexelsApi = TODO("T3/T4 — implemented in the /implement phase")
    }
}
