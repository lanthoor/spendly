package dev.lanthoor.spendly.ui.screens.editor

import dev.lanthoor.spendly.core.model.finance.IncomeSource
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.ui.format.amountInputText
import dev.lanthoor.spendly.core.ui.format.isSameAmount
import dev.lanthoor.spendly.core.ui.format.parseAmountInput
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income

internal const val MAX_NOTE_LENGTH = 200
private const val REFUND_ID = 108L
private const val MILLIS_PER_MINUTE = 60_000L

private val sourceByCategory = mapOf(
    Category.SALARY_CATEGORY_ID to IncomeSource.SALARY,
    102L to IncomeSource.FREELANCE,
    103L to IncomeSource.BUSINESS,
    106L to IncomeSource.INTEREST,
    REFUND_ID to IncomeSource.REFUND,
    109L to IncomeSource.BONUS
)

/** What the add and edit screens hold while someone fills them in. */
data class TransactionForm(
    val type: TransactionType = TransactionType.EXPENSE,
    val amount: String = "",
    val categoryId: Long? = Category.defaultIdFor(type),
    val accountId: Long = Account.DEFAULT_ACCOUNT_ID,
    val date: Long = System.currentTimeMillis(),
    val note: String = "",
    val refundForId: Long? = null,
    val smsBody: String? = null
) {
    val amountInPaise: Long? get() = parseAmountInput(amount)

    /**
     * True when the two would not save the same thing. A time counts to the minute, which is all the
     * form shows and lets anyone set.
     */
    fun differsFrom(start: TransactionForm): Boolean =
        type != start.type ||
            !isSameAmount(amount, start.amount) ||
            categoryId != start.categoryId ||
            accountId != start.accountId ||
            date / MILLIS_PER_MINUTE != start.date / MILLIS_PER_MINUTE ||
            note.trim() != start.note.trim() ||
            refundForId != start.refundForId

    /** A refund can point at the expense it pays back. A link made earlier always stays visible. */
    val canLinkExpense: Boolean
        get() = type == TransactionType.INCOME && (categoryId == REFUND_ID || refundForId != null)

    /** Spent and received use different categories, so switching starts from that side's default. */
    fun withType(newType: TransactionType): TransactionForm =
        if (newType == type) {
            this
        } else {
            copy(type = newType, categoryId = Category.defaultIdFor(newType), refundForId = null)
        }

    /** The note is optional. Without one, the list shows the category instead. */
    private fun description(categories: List<Category>): String =
        note.trim().ifEmpty { categories.find { it.id == categoryId }?.name.orEmpty() }

    /**
     * The expense to save, or null without a valid amount. Everything the form doesn't show is kept
     * from [original]. Saving counts as having checked a transaction that came from an SMS.
     */
    fun toExpense(categories: List<Category>, now: Long, original: Expense? = null): Expense? {
        val paise = amountInPaise ?: return null
        val base = original ?: Expense(
            amount = 0,
            categoryId = null,
            date = 0,
            description = "",
            accountId = accountId,
            createdAt = now,
            modifiedAt = now
        )
        return base.copy(
            amount = paise,
            categoryId = categoryId,
            date = date,
            description = description(categories),
            accountId = accountId,
            modifiedAt = now,
            smsReviewed = true
        )
    }

    /** The income to save. See [toExpense]. */
    fun toIncome(categories: List<Category>, now: Long, original: Income? = null): Income? {
        val paise = amountInPaise ?: return null
        val base = original ?: Income(
            amount = 0,
            categoryId = null,
            source = IncomeSource.OTHER,
            date = 0,
            description = "",
            accountId = accountId,
            createdAt = now,
            modifiedAt = now
        )
        val keepsSource = original != null && original.categoryId == categoryId
        return base.copy(
            amount = paise,
            categoryId = categoryId,
            source = if (keepsSource) base.source else sourceByCategory[categoryId] ?: IncomeSource.OTHER,
            date = date,
            description = description(categories),
            accountId = accountId,
            linkedExpenseId = refundForId,
            modifiedAt = now,
            smsReviewed = true
        )
    }

    companion object {
        fun of(expense: Expense) = TransactionForm(
            type = TransactionType.EXPENSE,
            amount = amountInputText(expense.amount),
            categoryId = expense.categoryId,
            accountId = expense.accountId,
            date = expense.date,
            note = expense.description,
            smsBody = expense.smsBody
        )

        fun of(income: Income) = TransactionForm(
            type = TransactionType.INCOME,
            amount = amountInputText(income.amount),
            categoryId = income.categoryId,
            accountId = income.accountId,
            date = income.date,
            note = income.description,
            refundForId = income.linkedExpenseId,
            smsBody = income.smsBody
        )
    }
}
