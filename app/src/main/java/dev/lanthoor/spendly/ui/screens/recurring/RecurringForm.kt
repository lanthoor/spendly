package dev.lanthoor.spendly.ui.screens.recurring

import dev.lanthoor.spendly.core.model.finance.RecurringFrequency
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.ui.format.amountInputText
import dev.lanthoor.spendly.core.ui.format.isSameAmount
import dev.lanthoor.spendly.core.ui.format.parseAmountInput
import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.RecurringTransaction
import java.time.LocalDate
import java.time.YearMonth

internal const val MAX_NOTE_LENGTH = 200

/** A recurring transaction being added, or [original] being changed. */
data class RecurringForm(
    val original: RecurringTransaction? = null,
    val type: TransactionType = TransactionType.EXPENSE,
    val amount: String = "",
    val categoryId: Long = Category.defaultIdFor(type),
    val accountId: Long = Account.DEFAULT_ACCOUNT_ID,
    val note: String = "",
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    /** The day picked, or null to start one day, week or month from now. */
    val pickedDate: Long? = null,
    val isBusy: Boolean = false
) {
    val amountInPaise: Long? get() = parseAmountInput(amount)
    val canSave: Boolean get() = amountInPaise != null && !isBusy

    fun nextDate(today: LocalDate): Long = pickedDate ?: when (frequency) {
        RecurringFrequency.DAILY -> today.plusDays(1)
        RecurringFrequency.WEEKLY -> today.plusWeeks(1)
        RecurringFrequency.MONTHLY -> today.plusMonths(1)
    }.startMillis()

    /** True when closing now would lose something. Not while saving, which carries on either way. */
    fun isChanged(today: LocalDate): Boolean {
        val start = original?.let(::of) ?: RecurringForm()
        return !isBusy && (
            type != start.type ||
                !isSameAmount(amount, start.amount) ||
                categoryId != start.categoryId ||
                accountId != start.accountId ||
                note.trim() != start.note.trim() ||
                frequency != start.frequency ||
                nextDate(today).toLocalDate() != start.nextDate(today).toLocalDate()
            )
    }

    fun withType(newType: TransactionType): RecurringForm =
        if (newType == type) this else copy(type = newType, categoryId = Category.defaultIdFor(newType))

    /** What to save, or null without a valid amount. Without a note it is named after its category. */
    fun toRecurring(categories: List<Category>, now: Long): RecurringTransaction? {
        val paise = amountInPaise ?: return null
        val next = nextDate(now.toLocalDate())
        val keepsSchedule = original != null && original.nextDate == next && original.frequency == frequency.name
        return RecurringTransaction(
            id = original?.id ?: 0,
            transactionType = type.name,
            amount = paise,
            categoryId = categoryId,
            accountId = accountId,
            description = note.trim().ifEmpty { categories.find { it.id == categoryId }?.name.orEmpty() },
            frequency = frequency.name,
            nextDate = next,
            dayOfMonth = if (keepsSchedule) original.dayOfMonth else next.toLocalDate().dayOfMonth,
            // Missed days are filled in from here, so a new schedule starts afresh
            lastProcessed = if (keepsSchedule) original.lastProcessed else null,
            createdAt = original?.createdAt ?: now,
            modifiedAt = now
        )
    }

    companion object {
        fun of(recurring: RecurringTransaction) = RecurringForm(
            original = recurring,
            type = TransactionType.fromStringOrDefault(recurring.transactionType),
            amount = amountInputText(recurring.amount),
            categoryId = recurring.categoryId,
            accountId = recurring.accountId,
            note = recurring.description,
            frequency = RecurringFrequency.fromStringOrDefault(recurring.frequency),
            pickedDate = recurring.nextDate
        )
    }
}

/** Recurring transactions by the month they come next, soonest first. */
internal fun List<RecurringTransaction>.byMonth(): Map<YearMonth, List<RecurringTransaction>> =
    sortedBy { it.nextDate }.groupBy { YearMonth.from(it.nextDate.toLocalDate()) }
