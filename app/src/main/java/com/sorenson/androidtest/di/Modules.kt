package com.sorenson.androidtest.di

import org.koin.core.module.Module

/**
 * Every Koin module the application starts with.
 *
 * Populated by the feature modules in this package; kept as a single entry point so the
 * `Application` never has to know which modules exist.
 */
val appModules: List<Module> =
    listOf(
        networkModule,
        dataModule,
        presentationModule,
    )
