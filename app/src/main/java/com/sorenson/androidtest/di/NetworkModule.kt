package com.sorenson.androidtest.di

import com.sorenson.androidtest.BuildConfig
import com.sorenson.androidtest.data.remote.PexelsApi
import com.sorenson.androidtest.data.remote.PexelsErrorMapper
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

/**
 * HTTP stack.
 *
 * The [OkHttpClient] declared here is the *unauthenticated* one, shared with Coil for thumbnail
 * loading. [PexelsApi.create] derives an authenticated copy from it, so the API key rides only on
 * API calls and never leaks onto image requests to a different host.
 */
val networkModule =
    module {
        single {
            HttpLoggingInterceptor().apply {
                level =
                    if (BuildConfig.DEBUG) {
                        HttpLoggingInterceptor.Level.BASIC
                    } else {
                        HttpLoggingInterceptor.Level.NONE
                    }
            }
        }

        single {
            OkHttpClient
                .Builder()
                .addInterceptor(get<HttpLoggingInterceptor>())
                .build()
        }

        single { Json { ignoreUnknownKeys = true } }

        single {
            PexelsApi.create(
                baseUrl = BuildConfig.PEXELS_BASE_URL,
                apiKey = BuildConfig.PEXELS_API_KEY,
                client = get(),
            )
        }

        singleOf(::PexelsErrorMapper)
    }
