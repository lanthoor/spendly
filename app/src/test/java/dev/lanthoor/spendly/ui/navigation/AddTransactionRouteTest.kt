package dev.lanthoor.spendly.ui.navigation

import dev.lanthoor.spendly.ui.screens.editor.TransactionEditorViewModel
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.serialization.ExperimentalSerializationApi
import org.junit.Assert.assertEquals
import org.junit.Test

class AddTransactionRouteTest {
    private val today = LocalDate.of(2026, 12, 28)

    @Test
    fun `a month that is over opens Add on its last day`() {
        assertEquals(
            Screen.AddTransaction(LocalDate.of(2026, 5, 31).toEpochDay()),
            Screen.AddTransaction.from(YearMonth.of(2026, 5), today)
        )
    }

    @Test
    fun `this month, a later one or none opens Add on today`() {
        assertEquals(Screen.AddTransaction(Screen.AddTransaction.NO_DAY), Screen.AddTransaction.from())
        listOf(YearMonth.of(2026, 12), YearMonth.of(2027, 1), null).forEach {
            assertEquals(Screen.AddTransaction(), Screen.AddTransaction.from(it, today))
        }
    }

    /** The editor reads what a route carries by these names. */
    @OptIn(ExperimentalSerializationApi::class)
    @Test
    fun `routes carry their values under the names the editor reads`() {
        val names = listOf(
            Screen.AddTransaction.serializer(), Screen.EditExpense.serializer(), Screen.EditIncome.serializer()
        ).map { it.descriptor.getElementName(0) }

        assertEquals(
            listOf(
                TransactionEditorViewModel.ARG_DAY,
                TransactionEditorViewModel.ARG_EXPENSE_ID,
                TransactionEditorViewModel.ARG_INCOME_ID
            ),
            names
        )
    }
}
