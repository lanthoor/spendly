package dev.lanthoor.spendly.ui.screens.accounts

import dev.lanthoor.spendly.core.model.finance.AccountType
import dev.lanthoor.spendly.core.ui.format.getDefaultIcon
import dev.lanthoor.spendly.domain.model.Account

internal const val MAX_NAME_LENGTH = 50

/** The colours to choose from. An account made earlier keeps its own until another is picked. */
internal val ACCOUNT_COLORS: List<Int> =
    listOf(0xFF2E3A87, 0xFF23698F, 0xFF2F7345, 0xFF8A6208, 0xFFB4472F, 0xFF8A4A86).map { it.toInt() }

/** An account being added, or [original] being changed. */
data class AccountForm(
    val original: Account? = null,
    val name: String = original?.name.orEmpty(),
    val type: AccountType = original?.type ?: AccountType.BANK,
    val color: Int = original?.color ?: ACCOUNT_COLORS.first(),
    val isNameTaken: Boolean = false,
    val isBusy: Boolean = false
) {
    val canSave: Boolean get() = name.isNotBlank() && !isNameTaken && !isBusy

    /** True when closing now would lose something. Not while saving, which carries on either way. */
    val isChanged: Boolean
        get() {
            val start = AccountForm(original)
            return !isBusy && (name.trim() != start.name.trim() || type != start.type || color != start.color)
        }

    /** The default account always stays. */
    val canDelete: Boolean get() = original != null && original.id != Account.DEFAULT_ACCOUNT_ID

    fun toAccount(now: Long): Account {
        val base = original ?: Account(
            name = "",
            type = type,
            icon = type.getDefaultIcon(),
            color = color,
            isCustom = true,
            sortOrder = 0,
            createdAt = now,
            modifiedAt = now
        )
        return base.copy(
            name = name.trim(),
            type = type,
            icon = if (type == base.type) base.icon else type.getDefaultIcon(),
            color = color,
            modifiedAt = now
        )
    }
}

/** An account with how much is recorded in it. */
data class AccountSummary(
    val account: Account,
    val expenseCount: Int = 0,
    val incomeCount: Int = 0,
    val recurringCount: Int = 0
) {
    val transactionCount: Int get() = expenseCount + incomeCount
    val isUsed: Boolean get() = transactionCount + recurringCount > 0
}

/** Accounts by type, in the order the types are declared. */
internal fun List<AccountSummary>.byType(): Map<AccountType, List<AccountSummary>> =
    groupBy { it.account.type }.toSortedMap()
