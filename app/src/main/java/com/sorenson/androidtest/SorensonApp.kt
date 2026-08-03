package com.sorenson.androidtest

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.sorenson.androidtest.di.appModules
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.mp.KoinPlatform

class SorensonApp :
    Application(),
    SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger()
            androidContext(this@SorensonApp)
            modules(appModules)
        }
    }

    /**
     * Thumbnail loading reuses the app's own [OkHttpClient] rather than letting Coil build a second
     * one, so both stacks share a connection pool and the same logging.
     *
     * The client resolved here is the unauthenticated one: the Pexels key is added by
     * `PexelsApi.create` on a derived client, so it never travels to the image CDN.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { KoinPlatform.getKoin().get<OkHttpClient>() }))
            }.crossfade(true)
            .build()
}
