package com.sorenson.androidtest.di

import com.sorenson.androidtest.data.repository.VideoRepositoryImpl
import com.sorenson.androidtest.domain.repository.VideoRepository
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

/**
 * Repository bindings.
 *
 * The implementation is bound to the `domain` interface, so everything above depends on the
 * abstraction and can be handed a fake in a test.
 */
val dataModule =
    module {
        singleOf(::VideoRepositoryImpl) { bind<VideoRepository>() }
    }
