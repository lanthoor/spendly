package dev.lanthoor.spendly.ui.screens.datamanagement

import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.repository.BackupProblem
import dev.lanthoor.spendly.domain.repository.ExportProgress
import dev.lanthoor.spendly.domain.repository.ImportProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupStepTest {
    @Test
    fun `export moves forward through its steps`() {
        val percents = listOf(
            ExportProgress.QueryingData(), ExportProgress.ProcessingReceipts(1, 2), ExportProgress.Building(),
            ExportProgress.Serializing(), ExportProgress.Writing()
        ).map { it.step()!!.percent }
        assertEquals(percents.sorted(), percents)
        assertEquals(40, percents[1])
    }

    @Test
    fun `import moves forward through its steps`() {
        val percents = listOf(
            ImportProgress.Parsing(), ImportProgress.Validating(), ImportProgress.ClearingData(),
            ImportProgress.ImportingMasterData(), ImportProgress.ImportingExpenses(1, 1),
            ImportProgress.ImportingReceipts(1, 1), ImportProgress.ImportingIncome(1, 1),
            ImportProgress.ImportingBudgets(), ImportProgress.ImportingRecurring(), ImportProgress.Finalizing()
        ).map { it.step()!!.percent }
        assertEquals(percents.sorted(), percents)
        assertTrue(percents.all { it in 0..100 })
    }

    @Test
    fun `there is no progress before or after the work`() {
        assertNull(ExportProgress.Idle.step())
        assertNull(ExportProgress.Success(1, 1).step())
        assertNull(ExportProgress.Error("").step())
        assertNull(ImportProgress.Cancelled.step())
        assertNull(ImportProgress.Success(emptyMap()).step())
    }

    @Test
    fun `problems are explained`() {
        assertEquals(R.string.error_export_no_space, BackupProblem.NO_SPACE.exportText())
        assertEquals(R.string.error_export_too_large, BackupProblem.TOO_LARGE.exportText())
        assertEquals(R.string.error_export_other, BackupProblem.CANNOT_OPEN.exportText())
        assertEquals(BackupProblem.entries.size - 1, BackupProblem.entries.map { it.importText() }.toSet().size)
    }
}
