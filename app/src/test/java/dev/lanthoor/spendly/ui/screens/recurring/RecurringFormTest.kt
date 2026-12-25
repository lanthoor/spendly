package dev.lanthoor.spendly.ui.screens.recurring

import dev.lanthoor.spendly.core.model.finance.RecurringFrequency
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.RecurringTransaction
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RecurringFormTest {
    private val today = LocalDate.of(2026, 1, 31)
    private val now = today.startMillis() + 1
    private val rent = RecurringTransaction(
        id = 7, transactionType = "EXPENSE", amount = 1_400_000, categoryId = 8, accountId = 2,
        description = "House rent", frequency = "MONTHLY", nextDate = LocalDate.of(2026, 2, 1).startMillis(),
        lastProcessed = 4, createdAt = 3, modifiedAt = 3
    )

    @Test
    fun `starts one period from today until a day is picked`() {
        val form = RecurringForm()
        assertEquals(LocalDate.of(2026, 2, 28).startMillis(), form.nextDate(today))
        assertEquals(
            LocalDate.of(2026, 2, 7).startMillis(),
            form.copy(frequency = RecurringFrequency.WEEKLY).nextDate(today)
        )
        assertEquals(
            LocalDate.of(2026, 2, 1).startMillis(),
            form.copy(frequency = RecurringFrequency.DAILY).nextDate(today)
        )
        assertEquals(5L, form.copy(pickedDate = 5).nextDate(today))
    }

    @Test
    fun `saving without changes keeps everything`() {
        assertEquals(rent.copy(modifiedAt = now), RecurringForm.of(rent).toRecurring(Category.PREDEFINED, now))
    }

    @Test
    fun `a new schedule forgets when it last ran`() {
        val form = RecurringForm.of(rent)
        assertNull(form.copy(frequency = RecurringFrequency.WEEKLY).toRecurring(emptyList(), now)?.lastProcessed)
        assertNull(form.copy(pickedDate = 9).toRecurring(emptyList(), now)?.lastProcessed)
    }

    @Test
    fun `the day of the month is kept until the schedule changes`() {
        val onThe31st = rent.copy(nextDate = LocalDate.of(2026, 2, 28).startMillis(), dayOfMonth = 31)
        val form = RecurringForm.of(onThe31st)
        assertEquals(31, form.copy(note = "Flat").toRecurring(emptyList(), now)?.dayOfMonth)
        val moved = form.copy(pickedDate = LocalDate.of(2026, 3, 5).startMillis())
        assertEquals(5, moved.toRecurring(emptyList(), now)?.dayOfMonth)
    }

    @Test
    fun `without a note it is named after its category`() {
        val saved = RecurringForm(amount = "85000", type = TransactionType.INCOME).toRecurring(Category.PREDEFINED, now)
        assertEquals("Salary", saved?.description)
        assertEquals(8_500_000L, saved?.amount)
        assertEquals(28, saved?.dayOfMonth)
        assertNull(RecurringForm().toRecurring(Category.PREDEFINED, now))
    }

    @Test
    fun `switching between spent and received starts with that side's category`() {
        val form = RecurringForm(categoryId = 8)
        assertEquals(Category.SALARY_CATEGORY_ID, form.withType(TransactionType.INCOME).categoryId)
        assertEquals(8L, form.withType(TransactionType.EXPENSE).categoryId)
    }

    @Test
    fun `lists by the month that comes next`() {
        val later = rent.copy(id = 8, nextDate = LocalDate.of(2027, 1, 1).startMillis())
        val months = listOf(later, rent).byMonth()
        assertEquals(listOf(YearMonth.of(2026, 2), YearMonth.of(2027, 1)), months.keys.toList())
    }

    @Test
    fun `is changed only while something differs from how it opened`() {
        val blank = RecurringForm()
        val opened = RecurringForm.of(rent)
        assertFalse(blank.isChanged(today))
        assertFalse(opened.isChanged(today))
        assertFalse(opened.copy(amount = "14000.00", note = " House rent ").isChanged(today))
        // Picking the day it would have had anyway changes nothing
        assertFalse(blank.copy(pickedDate = blank.nextDate(today) + 1).isChanged(today))

        val changes = listOf(
            blank.withType(TransactionType.INCOME),
            blank.copy(amount = "5"),
            blank.copy(categoryId = 2),
            blank.copy(accountId = 2),
            blank.copy(note = "Milk"),
            blank.copy(frequency = RecurringFrequency.DAILY),
            blank.copy(pickedDate = LocalDate.of(2026, 3, 9).startMillis()),
            opened.copy(amount = "14001")
        )
        changes.forEach { assertTrue(it.toString(), it.isChanged(today)) }
        assertFalse(opened.copy(amount = "1", isBusy = true).isChanged(today))
    }
}
