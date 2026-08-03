package com.sorenson.androidtest

import android.app.Application
import com.sorenson.androidtest.di.appModules
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class SorensonApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger()
            androidContext(this@SorensonApp)
            modules(appModules)
        }
    }
}
