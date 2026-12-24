package dev.lanthoor.spendly.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import org.junit.rules.ExternalResource

/**
 * Runs view models without an Android main thread. Create them inside a test or `by lazy`: a field is
 * set before this rule starts, and its view model would work on a background thread instead.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainThreadRule : ExternalResource() {
    // Not reset afterwards: work that a test leaves on a background thread may still come back to the main
    // thread, and without one it would fail whichever test runs next
    override fun before() = Dispatchers.setMain(UnconfinedTestDispatcher())
}
