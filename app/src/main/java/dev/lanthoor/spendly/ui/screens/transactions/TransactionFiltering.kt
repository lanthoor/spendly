package dev.lanthoor.spendly.ui.screens.transactions

import dev.lanthoor.spendly.domain.usecase.spending.netOfRefunds
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.core.ui.format.amountInputText
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Category
import java.io.Serializable
import java.time.LocalDate
import java.time.ZoneId

/** What the list is narrowed down to. Both dates are included. */
data class TransactionFilters(
    val query: String = "",
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val type: TransactionType = TransactionType.ALL,
    val categories: Set<Long> = emptySet()
) : Serializable {
    /** True when the filter sheet, rather than the search box, hides something. */
    val hasSheetFilters: Boolean
        get() = startDate != null || endDate != null || type != TransactionType.ALL || categories.isNotEmpty()

    val isActive: Boolean get() = hasSheetFilters || query.isNotBlank()
}

/** The transactions of one day, newest first, with what was spent and received that day. */
data class TransactionDay(
    val date: LocalDate,
    val transactions: List<RecentTransaction>,
    val spent: Long,
    val received: Long
)

val RecentTransaction.id: Long
    get() = when (this) {
        is RecentTransaction.ExpenseTransaction -> expense.id
        is RecentTransaction.IncomeTransaction -> income.id
    }

val RecentTransaction.isIncome: Boolean get() = this is RecentTransaction.IncomeTransaction

/** Matches the key AI details are stored under, and is unique across both kinds. */
val RecentTransaction.key: String
    get() = (if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE).name + ":" + id

val RecentTransaction.date: Long
    get() = when (this) {
        is RecentTransaction.ExpenseTransaction -> expense.date
        is RecentTransaction.IncomeTransaction -> income.date
    }

val RecentTransaction.amount: Long
    get() = when (this) {
        is RecentTransaction.ExpenseTransaction -> expense.amount
        is RecentTransaction.IncomeTransaction -> income.amount
    }

val RecentTransaction.categoryId: Long?
    get() = when (this) {
        is RecentTransaction.ExpenseTransaction -> expense.categoryId
        is RecentTransaction.IncomeTransaction -> income.categoryId
    }

val RecentTransaction.accountId: Long
    get() = when (this) {
        is RecentTransaction.ExpenseTransaction -> expense.accountId
        is RecentTransaction.IncomeTransaction -> income.accountId
    }

val RecentTransaction.note: String
    get() = when (this) {
        is RecentTransaction.ExpenseTransaction -> expense.description
        is RecentTransaction.IncomeTransaction -> income.description
    }

val RecentTransaction.isFromSms: Boolean
    get() = when (this) {
        is RecentTransaction.ExpenseTransaction -> expense.isFromSms
        is RecentTransaction.IncomeTransaction -> income.isFromSms
    }

/** True for a transaction read from an SMS that nobody has checked yet. */
val RecentTransaction.needsReview: Boolean
    get() = when (this) {
        is RecentTransaction.ExpenseTransaction -> expense.isFromSms && !expense.smsReviewed
        is RecentTransaction.IncomeTransaction -> income.isFromSms && !income.smsReviewed
    }

object TransactionFiltering {

    /**
     * Keeps what matches every filter. [titleOf] gives the name shown in the list, which can be an
     * AI-improved one, so people can search for what they see as well as for the note itself.
     * [namesOf] gives the category and account, which can be searched for too.
     */
    fun filter(
        transactions: List<RecentTransaction>,
        filters: TransactionFilters,
        titleOf: (RecentTransaction) -> String = { it.note },
        zone: ZoneId = ZoneId.systemDefault(),
        namesOf: (RecentTransaction) -> List<String> = { emptyList() }
    ): List<RecentTransaction> = transactions.filter { transaction ->
        matchesType(transaction, filters.type) &&
            matchesDate(transaction.date.toLocalDate(zone), filters) &&
            (filters.categories.isEmpty() || transaction.categoryId in filters.categories) &&
            matchesQuery(transaction, filters.query) { namesOf(transaction) + titleOf(transaction) }
    }

    /** The category and account of a transaction, by their names. */
    fun categoryAndAccount(
        categories: List<Category>,
        accounts: List<Account>
    ): (RecentTransaction) -> List<String> {
        val categoryNames = categories.associate { it.id to it.name }
        val accountNames = accounts.associate { it.id to it.name }
        return { listOfNotNull(categoryNames[it.categoryId], accountNames[it.accountId]) }
    }

    /**
     * What each transaction adds to its day's total, by key: a linked refund comes off its
     * expense instead of counting as received.
     */
    fun countedAmounts(transactions: List<RecentTransaction>): Map<String, Long> {
        val expenses = transactions.filterIsInstance<RecentTransaction.ExpenseTransaction>()
        val incomes = transactions.filterIsInstance<RecentTransaction.IncomeTransaction>()
        val net = netOfRefunds(expenses.map { it.expense }, incomes.map { it.income })
        val counted = net.expenses.map { RecentTransaction.ExpenseTransaction(it) } +
            net.incomes.map { RecentTransaction.IncomeTransaction(it) }
        return transactions.associate { it.key to 0L } + counted.associate { it.key to it.amount }
    }

    /** Groups an already sorted list by day, totalling [counted] where a transaction is in it. */
    fun groupByDay(
        transactions: List<RecentTransaction>,
        zone: ZoneId = ZoneId.systemDefault(),
        counted: Map<String, Long> = emptyMap()
    ): List<TransactionDay> = transactions
        .groupBy { it.date.toLocalDate(zone) }
        .map { (day, ofDay) ->
            TransactionDay(
                date = day,
                transactions = ofDay,
                spent = ofDay.filterNot { it.isIncome }.sumOf { counted[it.key] ?: it.amount },
                received = ofDay.filter { it.isIncome }.sumOf { counted[it.key] ?: it.amount }
            )
        }

    private fun matchesType(transaction: RecentTransaction, type: TransactionType) = when (type) {
        TransactionType.ALL -> true
        TransactionType.EXPENSE -> !transaction.isIncome
        TransactionType.INCOME -> transaction.isIncome
    }

    private fun matchesDate(day: LocalDate, filters: TransactionFilters): Boolean =
        (filters.startDate == null || day >= filters.startDate) &&
            (filters.endDate == null || day <= filters.endDate)

    /**
     * Finds text anywhere in the note or one of the names, and amounts by how they begin:
     * "1,3" finds ₹1,340.
     */
    private fun matchesQuery(transaction: RecentTransaction, query: String, names: () -> List<String>): Boolean {
        val text = query.trim()
        if (text.isEmpty()) return true
        val number = text.removePrefix("₹").replace(",", "").trim()
        val isAmount = number.isNotEmpty() && number.all { it.isDigit() || it == '.' }
        return transaction.note.contains(text, ignoreCase = true) ||
            names().any { it.contains(text, ignoreCase = true) } ||
            (isAmount && amountInputText(transaction.amount).startsWith(number))
    }
}
