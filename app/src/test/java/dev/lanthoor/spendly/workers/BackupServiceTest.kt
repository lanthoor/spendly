package dev.lanthoor.spendly.workers

import android.app.Service
import dev.lanthoor.spendly.domain.repository.ExportImportRepository
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.testing.unused
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BackupServiceTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the service is not started again by Android, and can be ended`() {
        val service = BackupService()
        service.runner = BackupRunner(
            unused<ExportImportRepository>(),
            EnrichSmsTransactionsUseCase(
                unused(), unused(), unused(), unused(), unused(), unused(), AiEnrichmentEngine()
            ),
            object : BackupPhone by unused() {
                override var note: BackupNote? = null
            },
            CoroutineScope(SupervisorJob())
        )

        assertEquals(Service.START_NOT_STICKY, service.onStartCommand(null, 0, 1))
        assertEquals(Service.START_NOT_STICKY, service.onStartCommand(null, 0, 2))
        assertNull(service.onBind(null))
        service.onTimeout(2, 0)
        service.onDestroy()
    }
}
