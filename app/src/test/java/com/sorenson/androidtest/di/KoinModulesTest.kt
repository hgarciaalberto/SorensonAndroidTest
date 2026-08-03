package com.sorenson.androidtest.di

import android.content.Context
import com.sorenson.androidtest.data.remote.PexelsApi
import com.sorenson.androidtest.data.remote.PexelsErrorMapper
import com.sorenson.androidtest.domain.repository.VideoRepository
import com.sorenson.androidtest.domain.usecase.SelectPlaybackFile
import io.mockk.mockk
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.koinApplication

/**
 * A missing or mis-scoped Koin binding is a launch-time crash that no other unit test would catch:
 * the ViewModel tests deliberately construct their subjects directly, so they never touch the graph.
 * This is the one place the wiring itself is exercised.
 *
 * `Context` is mocked because `networkModule` is otherwise Android-free — nothing resolved here
 * actually touches it, but `androidContext()` demands one.
 */
class KoinModulesTest {
    @After
    fun tearDown() {
        stopKoin()
    }

    private fun koin() =
        koinApplication {
            androidContext(mockk<Context>(relaxed = true))
            modules(appModules)
        }.koin

    @Test
    fun `every dependency the app starts with can be resolved`() {
        // Given the module list the Application boots with
        val koin = koin()

        // When each declared dependency is requested
        // Then the whole graph resolves, so the app cannot crash on startup for a missing binding
        assertNotNull(koin.get<OkHttpClient>())
        assertNotNull(koin.get<PexelsApi>())
        assertNotNull(koin.get<PexelsErrorMapper>())
        assertNotNull(koin.get<VideoRepository>())
        assertNotNull(koin.get<SelectPlaybackFile>())
    }

    @Test
    fun `the repository is bound to its domain interface, not to the implementation`() {
        // Given the graph
        val koin = koin()

        // When the domain abstraction is requested
        val repository = koin.get<VideoRepository>()

        // Then it resolves, which is what lets every consumer depend on the interface
        assertNotNull(repository)
    }

    @Test
    fun `the http client is a singleton so coil and retrofit share one connection pool`() {
        // Given the graph
        val koin = koin()

        // When the client is requested twice
        val first = koin.get<OkHttpClient>()
        val second = koin.get<OkHttpClient>()

        // Then it is the same instance: two clients would mean two pools and two thread sets
        assertSame(first, second)
    }

    @Test
    fun `starting koin the way the Application does succeeds`() {
        // Given the exact startKoin call SorensonApp makes
        val app =
            startKoin {
                androidContext(mockk<Context>(relaxed = true))
                modules(appModules)
            }

        // Then it starts and the graph is usable
        assertNotNull(app.koin.get<VideoRepository>())
    }
}
