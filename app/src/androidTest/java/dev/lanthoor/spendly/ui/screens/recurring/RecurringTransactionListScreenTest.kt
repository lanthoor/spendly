package dev.lanthoor.spendly.ui.screens.recurring

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatDate
import dev.lanthoor.spendly.core.ui.format.formatDayMonth
import dev.lanthoor.spendly.core.ui.format.formatLongDay
import dev.lanthoor.spendly.core.ui.format.formatMonthName
import dev.lanthoor.spendly.core.ui.format.formatMonthYear
import dev.lanthoor.spendly.core.ui.format.formatWeekdayDate
import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeRecurring
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.testing.recurring
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringTransactionListScreenTest : ScreenTest() {
    private val today = LocalDate.now()
    private val rent = recurring(1)
    private val pay = recurring(2).copy(
        transactionType = "INCOME", description = "Pay", frequency = "WEEKLY", categoryId = 101,
        nextDate = today.plusMonths(1).startMillis()
    )
    private val fee = recurring(3).copy(
        description = "Fee", frequency = "DAILY", nextDate = today.plusYears(1).startMillis()
    )
    private val table = FakeRecurring(rent, pay, fee)

    private fun open(repository: FakeRecurring = table) {
        val viewModel = RecurringTransactionViewModel(SavedStateHandle(), repository, FakeCategories(), FakeAccounts())
        show { RecurringTransactionListScreen({}, viewModel) }
    }

    @Test
    fun theyAreGroupedByTheMonthTheyComeNext() {
        open()

        sees(text(R.string.label_this_month), text(R.string.every_month_next, formatWeekdayDate(today)))
        val nextMonth = today.plusMonths(1)
        sees(formatMonthName(YearMonth.from(nextMonth)), text(R.string.every_week_next, formatWeekdayDate(nextMonth)))
        sees(text(R.string.amount_received, "₹500"))
        val nextYear = today.plusYears(1)
        sees(formatMonthYear(YearMonth.from(nextYear)), text(R.string.every_day_next, formatWeekdayDate(nextYear)))
    }

    @Test
    fun oneCanBeAdded_withEverythingChosen() {
        open()
        tap(text(R.string.cd_add_recurring_transaction))
        button(text(R.string.button_enter_amount)).assertIsNotEnabled()
        type(text(R.string.label_amount), "899")
        type(text(R.string.label_note), "Broadband")
        tap(text(R.string.label_category))
        tap("Utilities")
        tap(text(R.string.label_account))
        tap(text(R.string.label_default))
        tap(text(R.string.frequency_weekly))
        tap(text(R.string.label_next_on))
        // The calendar opens on the month of the date a week from now, which may be next month
        val day = YearMonth.from(LocalDate.now().plusWeeks(1)).plusMonths(1).atDay(14)
        tap(text(R.string.cd_next_month))
        tap(formatLongDay(day))
        tap(text(R.string.button_ok))
        sees(formatDate(day))
        tap(text(R.string.button_add))
        sees(text(R.string.msg_recurring_added_success), "Broadband")

        val added = table.table.all.last()
        assertEquals(89_900L, added.amount)
        assertEquals(4L, added.categoryId)
        assertEquals("WEEKLY", added.frequency)
        assertEquals(day, added.nextDate.toLocalDate())
    }

    @Test
    fun oneCanBeChangedToIncome() {
        open()
        tap("Rent")
        sees(text(R.string.title_edit_recurring))
        tap(text(R.string.label_received))
        tap(text(R.string.button_save))
        sees(text(R.string.msg_recurring_updated_success))
        assertEquals("INCOME", table.table.all.first { it.id == 1L }.transactionType)
    }

    @Test
    fun deletingAsksFirst() {
        open()
        tap("Rent")
        tap(text(R.string.cd_delete_recurring))
        sees(text(R.string.title_delete_named, "Rent"), text(R.string.msg_delete_recurring, formatDayMonth(today)))
        tap(text(R.string.button_delete))
        sees(text(R.string.msg_recurring_deleted_success))
        doesNotSee("Rent")
        assertEquals(listOf(2L, 3L), table.table.all.map { it.id })
    }

    @Test
    fun withoutAny_oneCanBeAdded() {
        open(FakeRecurring())
        sees(text(R.string.title_no_recurring))
        tap(text(R.string.button_add_a_recurring))
        sees(text(R.string.title_add_recurring))
    }

    @Test
    fun aFailureToLoad_canBeTriedAgain() {
        table.table.isBroken = true
        open()
        sees(text(R.string.error_load_recurring))
        table.table.isBroken = false
        tap(text(R.string.button_try_again))
        sees("Rent")
    }

    @Test
    fun aHalfFilledRecurringTransaction_asksBeforeItIsDropped() {
        open()
        tap(text(R.string.title_add_recurring))
        type(text(R.string.label_note), "Milk")
        tap(text(R.string.button_cancel))
        sees(text(R.string.title_confirm_discard))
        tap(text(R.string.button_discard))
        doesNotSee(text(R.string.label_repeats))
    }
}
