package dev.lanthoor.spendly.ui.viewmodels

import dev.lanthoor.spendly.domain.model.IntegrityVerdict
import dev.lanthoor.spendly.domain.repository.IntegrityUnavailableException
import dev.lanthoor.spendly.domain.repository.PlayIntegrityRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IntegrityViewModelTest {

    private val repository = FakeRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `check that cannot reach Google does not block the app`() {
        // Start from a block, so that the change to Unknown shows the retry has finished
        repository.result = { IntegrityVerdict.Red("Device integrity check failed") }
        val viewModel = IntegrityViewModel(repository)
        viewModel.await(IntegrityVerdict.Red("Device integrity check failed"))

        repository.result = { throw IntegrityUnavailableException() }
        viewModel.checkIntegrity()

        viewModel.await(IntegrityVerdict.Unknown)
    }

    @Test
    fun `failed check still blocks the app`() {
        repository.result = { IntegrityVerdict.Red("App not recognized by Play Store") }

        IntegrityViewModel(repository).await(IntegrityVerdict.Red("App not recognized by Play Store"))
    }

    @Test
    fun `any other error still blocks the app`() {
        repository.result = { throw IllegalStateException("Play Store not found") }

        IntegrityViewModel(repository).await(IntegrityVerdict.Red("Play Store not found"))
    }

    private fun IntegrityViewModel.await(expected: IntegrityVerdict) = runBlocking {
        withTimeout(5_000) { verdict.first { it == expected } }
        Unit
    }

    private class FakeRepository : PlayIntegrityRepository {
        @Volatile
        var result: () -> IntegrityVerdict = { IntegrityVerdict.Green }

        override suspend fun checkIntegrity(): IntegrityVerdict = result()
    }
}
