package dev.lanthoor.spendly.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.ExternalResource

/**
 * Runs view models without an Android main thread. Create them inside a test or `by lazy`: a field is
 * set before this rule starts, and its view model would work on a background thread instead.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainThreadRule : ExternalResource() {
    override fun before() = Dispatchers.setMain(UnconfinedTestDispatcher())
    override fun after() = Dispatchers.resetMain()
}
