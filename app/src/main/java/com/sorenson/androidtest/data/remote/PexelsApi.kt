package com.sorenson.androidtest.data.remote

import com.sorenson.androidtest.data.remote.dto.PexelsPageDto
import com.sorenson.androidtest.data.remote.dto.VideoDto
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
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

    /**
     * Search results, in the **same** paginated wrapper as [popular].
     *
     * `perPage` is not optional in practice: omitting it yields 15 results here but 20 on
     * [popular], which would make the paging arithmetic drift between the two endpoints.
     */
    @GET("videos/search")
    suspend fun search(
        @Query("query") query: String,
        @Query("page") page: Int,
        @Query("per_page") perPage: Int,
    ): PexelsPageDto

    /** A single video, returned as a **bare object** with no wrapper. */
    @GET("videos/videos/{id}")
    suspend fun video(
        @Path("id") id: Long,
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
        ): PexelsApi {
            val authorized =
                client
                    .newBuilder()
                    .addInterceptor(ApiKeyInterceptor(apiKey))
                    .build()
            return Retrofit
                .Builder()
                .baseUrl(baseUrl)
                .client(authorized)
                .addConverterFactory(json.asConverterFactory(JSON_MEDIA_TYPE))
                .build()
                .create(PexelsApi::class.java)
        }

        /**
         * Lenient on purpose: Pexels adds fields over time, and an unmodelled one must not turn a
         * healthy 200 into a decoding failure.
         */
        private val json = Json { ignoreUnknownKeys = true }

        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
