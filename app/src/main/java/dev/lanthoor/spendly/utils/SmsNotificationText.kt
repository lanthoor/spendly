package dev.lanthoor.spendly.utils

import androidx.annotation.StringRes
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.ui.format.formatRupees

@StringRes
internal fun smsNotificationTitle(type: TransactionType): Int = when (type) {
    TransactionType.EXPENSE -> R.string.notification_expense_added
    TransactionType.INCOME -> R.string.notification_income_added
}

/**
 * "₹420 spent at Swiggy". Every case is a whole sentence in strings.xml, because Android drops the
 * spaces at the ends of a string and joined pieces would run together.
 */
internal fun smsNotificationText(
    type: TransactionType,
    amount: Long,
    merchant: String?,
    getString: (id: Int, args: Array<Any>) -> String
): String {
    val isExpense = type == TransactionType.EXPENSE
    val money = formatRupees(amount)
    val name = merchant?.trim().orEmpty()
    return if (name.isEmpty()) {
        getString(if (isExpense) R.string.notification_spent else R.string.notification_received, arrayOf(money))
    } else {
        getString(
            if (isExpense) R.string.notification_spent_at else R.string.notification_received_from,
            arrayOf(money, name)
        )
    }
}
