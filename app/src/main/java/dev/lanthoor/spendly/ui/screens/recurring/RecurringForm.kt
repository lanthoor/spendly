package dev.lanthoor.spendly.ui.screens.recurring

import androidx.lifecycle.SavedStateHandle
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
import dev.lanthoor.spendly.ui.components.SavedSheet
import dev.lanthoor.spendly.ui.components.keep
import dev.lanthoor.spendly.ui.components.kept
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

    /** Keeps the open sheet in [state]: which recurring transaction, and the fields that were changed. */
    fun keepIn(state: SavedStateHandle) {
        val start = original?.let(::of) ?: RecurringForm()
        state[KEY_OPEN] = true
        state[KEY_ID] = original?.id
        state.keep(KEY_TYPE, type.name, start.type.name)
        state.keep(KEY_AMOUNT, amount, start.amount)
        state.keep(KEY_CATEGORY, categoryId, start.categoryId)
        state.keep(KEY_ACCOUNT, accountId, start.accountId)
        state.keep(KEY_NOTE, note, start.note)
        state.keep(KEY_FREQUENCY, frequency.name, start.frequency.name)
        state.keep(KEY_DATE, pickedDate, start.pickedDate)
    }

    /** This form with the fields kept in [state] put back. */
    fun withKept(state: SavedStateHandle) = copy(
        type = TransactionType.fromStringOrDefault(state.kept(KEY_TYPE, type.name)),
        amount = state.kept(KEY_AMOUNT, amount),
        categoryId = state.kept(KEY_CATEGORY, categoryId),
        accountId = state.kept(KEY_ACCOUNT, accountId),
        note = state.kept(KEY_NOTE, note),
        frequency = RecurringFrequency.fromStringOrDefault(state.kept(KEY_FREQUENCY, frequency.name)),
        pickedDate = state.kept(KEY_DATE, pickedDate)
    )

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

private const val KEY_TYPE = "recurring.type"
private const val KEY_AMOUNT = "recurring.amount"
private const val KEY_CATEGORY = "recurring.category"
private const val KEY_ACCOUNT = "recurring.account"
private const val KEY_NOTE = "recurring.note"
private const val KEY_FREQUENCY = "recurring.frequency"
private const val KEY_DATE = "recurring.date"
private const val KEY_OPEN = "recurring.open"
private const val KEY_ID = "recurring.id"
internal val RECURRING_SHEET = SavedSheet(
    KEY_OPEN,
    KEY_ID,
    listOf(KEY_TYPE, KEY_AMOUNT, KEY_CATEGORY, KEY_ACCOUNT, KEY_NOTE, KEY_FREQUENCY, KEY_DATE)
)

/** Recurring transactions by the month they come next, soonest first. */
internal fun List<RecurringTransaction>.byMonth(): Map<YearMonth, List<RecurringTransaction>> =
    sortedBy { it.nextDate }.groupBy { YearMonth.from(it.nextDate.toLocalDate()) }
