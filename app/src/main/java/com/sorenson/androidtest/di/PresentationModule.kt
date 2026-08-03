package com.sorenson.androidtest.di

import com.sorenson.androidtest.domain.usecase.SelectPlaybackFile
import com.sorenson.androidtest.ui.screens.catalog.CatalogViewModel
import com.sorenson.androidtest.ui.screens.detail.DetailViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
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
        viewModelOf(::CatalogViewModel)
        viewModel { parameters ->
            DetailViewModel(videoId = parameters.get(), repository = get(), selectPlaybackFile = get())
        }
    }
