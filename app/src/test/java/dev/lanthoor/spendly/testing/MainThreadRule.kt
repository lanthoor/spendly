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
class MainThreadRule : ExternalResource() {
    override fun before() = mainThread
}

/**
 * The main thread is replaced once for the whole test process, and never put back. Work that a test
 * leaves on a background thread may still come back to it, and replacing or removing it just then
 * fails whichever test is running.
 */
@OptIn(ExperimentalCoroutinesApi::class)
private val mainThread: Unit by lazy { Dispatchers.setMain(UnconfinedTestDispatcher()) }
