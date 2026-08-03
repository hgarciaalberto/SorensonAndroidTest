package com.sorenson.androidtest.di

import com.sorenson.androidtest.data.device.AndroidVideoDecoderCapabilities
import com.sorenson.androidtest.domain.usecase.BuildPlaybackOptions
import com.sorenson.androidtest.domain.usecase.SelectInitialRendition
import com.sorenson.androidtest.domain.usecase.SelectPlaybackFile
import com.sorenson.androidtest.domain.usecase.VideoDecoderCapabilities
import com.sorenson.androidtest.ui.screens.catalog.CatalogViewModel
import com.sorenson.androidtest.ui.screens.detail.DetailViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * Use cases and ViewModels.
 *
 * [DetailViewModel] takes its `videoId` as an injected parameter rather than reading a
 * `SavedStateHandle`: the destination resolves the id with `toRoute<Route.VideoDetail>()` and passes
 * it in, which keeps the ViewModel free of the navigation runtime and unit testable on the JVM.
 */
val presentationModule =
    module {
        factoryOf(::SelectPlaybackFile)
        factoryOf(::BuildPlaybackOptions)
        factoryOf(::SelectInitialRendition)
        // Android implementation of the domain capability port; asks MediaCodecList what this
        // device's H.264 decoders can actually handle before a stream is chosen.
        single<VideoDecoderCapabilities> { AndroidVideoDecoderCapabilities() }
        // Declared explicitly rather than with viewModelOf: the debounce window and page size are a
        // Long and an Int, which the graph cannot resolve by type. They keep their defaults here and
        // are overridden only by tests.
        viewModel { CatalogViewModel(repository = get(), buildPlaybackOptions = get()) }
        viewModel { parameters ->
            DetailViewModel(
                videoId = parameters.get(),
                repository = get(),
                selectPlaybackFile = get(),
                buildPlaybackOptions = get(),
                selectInitialRendition = get(),
                decoderCapabilities = get(),
            )
        }
    }
