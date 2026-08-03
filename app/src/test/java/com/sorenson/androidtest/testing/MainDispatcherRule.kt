package com.sorenson.androidtest.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Swaps `Dispatchers.Main` for a [StandardTestDispatcher] around each test.
 *
 * ViewModels launch their work on `viewModelScope`, which is bound to `Dispatchers.Main`; without
 * this rule that dispatcher is missing on a plain JVM run. `StandardTestDispatcher` (rather than
 * `UnconfinedTestDispatcher`) is deliberate: work only runs when the test yields, which is what
 * makes "the state is still `Loading` while the request is in flight" observable.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val testDispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
