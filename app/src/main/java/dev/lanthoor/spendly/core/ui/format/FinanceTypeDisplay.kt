package dev.lanthoor.spendly.core.ui.format

import dev.lanthoor.spendly.core.model.finance.AccountType

fun AccountType.getDefaultIcon(): String {
    return when (this) {
        AccountType.BANK -> "bank"
        AccountType.CARD -> "creditcard"
        AccountType.WALLET -> "wallet"
        AccountType.CASH -> "money"
        AccountType.LOAN -> "receipt"
        AccountType.INVESTMENT -> "trendingup"
    }
}
