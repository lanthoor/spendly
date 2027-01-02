package dev.lanthoor.spendly.ui.screens.transactions

import dev.lanthoor.spendly.core.model.finance.IncomeSource
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class TransactionFilteringTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    private fun millis(time: String) = LocalDateTime.parse(time).atZone(zone).toInstant().toEpochMilli()

    private fun spent(
        id: Long,
        time: String,
        amount: Long,
        note: String,
        category: Long? = 1,
        sms: String? = null,
        reviewed: Boolean = true
    ) = RecentTransaction.ExpenseTransaction(
        Expense(
            id = id, amount = amount, categoryId = category, date = millis(time), description = note,
            accountId = 1, createdAt = 0, modifiedAt = 0, smsBody = sms, smsReviewed = reviewed
        )
    )

    private fun received(id: Long, time: String, amount: Long, note: String) =
        RecentTransaction.IncomeTransaction(
            Income(
                id = id, amount = amount, categoryId = 101, source = IncomeSource.OTHER, date = millis(time),
                description = note, accountId = 1, isRecurring = false, createdAt = 0, modifiedAt = 0
            )
        )

    private val swiggy = spent(1, "2026-12-23T23:59", 420_00, "Swiggy dinner")
    private val metro = spent(2, "2026-12-23T00:00", 1_340_50, "Metro card", category = 2)
    private val refund = received(1, "2026-12-22T10:00", 799_00, "Myntra refund")
    private val all = listOf(swiggy, metro, refund)

    private fun find(filters: TransactionFilters, titleOf: (RecentTransaction) -> String = { it.note }) =
        TransactionFiltering.filter(all, filters, titleOf, zone)

    @Test
    fun `search looks at notes without minding case`() {
        assertEquals(listOf(swiggy), find(TransactionFilters(query = " swiGGy ")))
        assertEquals(all, find(TransactionFilters(query = "  ")))
        assertTrue(find(TransactionFilters(query = "rent")).isEmpty())
    }

    @Test
    fun `search finds the category and account`() {
        val accounts = Account.PREDEFINED.map { it.copy(name = "Cedar Bank") }
        val namesOf = TransactionFiltering.categoryAndAccount(Category.PREDEFINED, accounts)
        val category = Category.PREDEFINED.first { it.id == 2L }.name

        fun search(query: String) =
            TransactionFiltering.filter(all, TransactionFilters(query = query), zone = zone, namesOf = namesOf)

        assertEquals(listOf(metro), search(category.lowercase()))
        assertEquals(all, search("cedar"))
    }

    @Test
    fun `search finds amounts by how they begin`() {
        assertEquals(listOf(metro), find(TransactionFilters(query = "1,340")))
        assertEquals(listOf(metro), find(TransactionFilters(query = "₹1340.5")))
        assertTrue(find(TransactionFilters(query = "340")).isEmpty())
    }

    @Test
    fun `search finds the improved name that the list shows`() {
        val found = find(TransactionFilters(query = "bundl")) { if (it == swiggy) "Bundl Foods" else it.note }
        assertEquals(listOf(swiggy), found)
    }

    @Test
    fun `both ends of a date range count in full`() {
        val day = LocalDate.of(2026, 12, 23)
        assertEquals(listOf(swiggy, metro), find(TransactionFilters(startDate = day, endDate = day)))
        assertEquals(listOf(refund), find(TransactionFilters(endDate = day.minusDays(1))))
    }

    @Test
    fun `type and category narrow it down together`() {
        assertEquals(listOf(refund), find(TransactionFilters(type = TransactionType.INCOME)))
        assertEquals(
            listOf(metro),
            find(TransactionFilters(type = TransactionType.EXPENSE, categories = setOf(2)))
        )
    }

    @Test
    fun `days keep their order and total each kind`() {
        val days = TransactionFiltering.groupByDay(all, zone)
        assertEquals(listOf(23, 22), days.map { it.date.dayOfMonth })
        assertEquals(1_760_50L, days[0].spent)
        assertEquals(0L, days[0].received)
        assertEquals(799_00L, days[1].received)
    }

    @Test
    fun `a day counts a linked refund against its expense, even one shown on another day`() {
        val returned = RecentTransaction.IncomeTransaction(refund.income.copy(linkedExpenseId = swiggy.expense.id))
        val everything = listOf(swiggy, metro, returned)

        val days = TransactionFiltering.groupByDay(everything, zone, TransactionFiltering.countedAmounts(everything))

        assertEquals(1_340_50L, days[0].spent)
        assertEquals(379_00L, days[1].received)
    }

    @Test
    fun `keys tell an expense from an income with the same id`() {
        assertEquals("EXPENSE:1", swiggy.key)
        assertEquals("INCOME:1", refund.key)
    }

    @Test
    fun `only unchecked SMS transactions need a look`() {
        assertFalse(swiggy.needsReview)
        assertTrue(spent(3, "2026-12-23T10:00", 1, "x", sms = "Rs 1", reviewed = false).needsReview)
        assertFalse(spent(3, "2026-12-23T10:00", 1, "x", sms = "Rs 1").needsReview)
    }

    @Test
    fun `the filter dot ignores the search text`() {
        assertFalse(TransactionFilters(query = "a").hasSheetFilters)
        assertTrue(TransactionFilters(query = "a").isActive)
        assertTrue(TransactionFilters(categories = setOf(1)).hasSheetFilters)
        assertFalse(TransactionFilters().isActive)
    }

    @Test
    fun `the category, account and origin come from either kind`() {
        assertEquals(listOf<Long?>(1, 2, 101), all.map { it.categoryId })
        assertEquals(listOf<Long?>(1, 1, 1), all.map { it.accountId })
        val fromSms = spent(5, "2026-12-23T10:00", 100, "Tea", sms = "Rs.1 spent", reviewed = false)
        assertEquals(listOf(true, false, false), listOf(fromSms, swiggy, refund).map { it.isFromSms })
        assertEquals(listOf(true, false, false), listOf(fromSms, swiggy, refund).map { it.needsReview })
    }

    @Test
    fun `the filter button is marked for anything set in the sheet, not for a search`() {
        val day = LocalDate.of(2026, 12, 23)
        listOf(
            TransactionFilters(startDate = day),
            TransactionFilters(endDate = day),
            TransactionFilters(type = TransactionType.INCOME),
            TransactionFilters(categories = setOf(1))
        ).forEach { assertTrue("$it", it.hasSheetFilters && it.isActive) }
        val search = TransactionFilters(query = "rent")
        assertFalse(search.hasSheetFilters)
        assertTrue(search.isActive)
        assertFalse(TransactionFilters(query = " ").isActive)
    }

    @Test
    fun `only an SMS transaction nobody checked needs a look`() {
        assertTrue(spent(3, "2026-12-23T10:00", 100, "Cafe", sms = "Rs.1 spent", reviewed = false).needsReview)
        assertFalse(spent(3, "2026-12-23T10:00", 100, "Cafe", sms = "Rs.1 spent").needsReview)
        assertFalse(refund.needsReview)
        val salary = refund.income.copy(smsBody = "Rs.799 credited", smsReviewed = false)
        assertTrue(RecentTransaction.IncomeTransaction(salary).needsReview)
        assertFalse(RecentTransaction.IncomeTransaction(salary.copy(smsReviewed = true)).needsReview)
    }

    @Test
    fun `a lone rupee sign is searched as text, not as an amount`() {
        assertTrue(find(TransactionFilters(query = "₹")).isEmpty())
    }
}
