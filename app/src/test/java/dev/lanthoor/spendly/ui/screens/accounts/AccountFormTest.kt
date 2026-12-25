package dev.lanthoor.spendly.ui.screens.accounts

import dev.lanthoor.spendly.core.model.finance.AccountType
import dev.lanthoor.spendly.domain.model.Account
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountFormTest {
    private val predefined = Account.PREDEFINED.first().copy(createdAt = 5, modifiedAt = 5)

    @Test
    fun `a new account gets the icon of its type and a trimmed name`() {
        val account = AccountForm(name = "  Paytm ", type = AccountType.WALLET).toAccount(now = 9)
        assertEquals("Paytm", account.name)
        assertEquals("wallet", account.icon)
        assertEquals(ACCOUNT_COLORS.first(), account.color)
        assertTrue(account.isCustom)
        assertEquals(9L, account.createdAt)
    }

    @Test
    fun `editing keeps what the form does not show`() {
        val saved = AccountForm(predefined).copy(name = "Savings").toAccount(now = 9)
        assertEquals(predefined.copy(name = "Savings", modifiedAt = 9), saved)
    }

    @Test
    fun `a new type brings its icon`() {
        assertEquals("creditcard", AccountForm(predefined).copy(type = AccountType.CARD).toAccount(9).icon)
    }

    @Test
    fun `needs a name nobody else uses`() {
        assertFalse(AccountForm(name = " ").canSave)
        assertFalse(AccountForm(name = "Cash", isNameTaken = true).canSave)
        assertTrue(AccountForm(name = "Cash").canSave)
    }

    @Test
    fun `the default account and new ones can't be deleted`() {
        assertFalse(AccountForm(predefined).canDelete)
        assertFalse(AccountForm().canDelete)
        assertTrue(AccountForm(predefined.copy(id = 2)).canDelete)
    }

    @Test
    fun `accounts are grouped in the order of types`() {
        val cash = AccountSummary(predefined.copy(id = 2, type = AccountType.CASH))
        val bank = AccountSummary(predefined, recurringCount = 1)
        assertEquals(listOf(AccountType.BANK, AccountType.CASH), listOf(cash, bank).byType().keys.toList())
        assertTrue(bank.isUsed)
        assertFalse(cash.isUsed)
    }

    @Test
    fun `is changed only while something differs from how it opened`() {
        assertFalse(AccountForm().isChanged)
        assertFalse(AccountForm(predefined).isChanged)
        assertFalse(AccountForm().copy(name = "  ").isChanged)

        assertTrue(AccountForm().copy(name = "Cash").isChanged)
        assertTrue(AccountForm().copy(type = AccountType.CARD).isChanged)
        assertTrue(AccountForm().copy(color = ACCOUNT_COLORS.last()).isChanged)
        val renamed = AccountForm(predefined).copy(name = "Savings")
        assertTrue(renamed.isChanged)
        assertFalse(renamed.copy(name = predefined.name).isChanged)
        assertFalse(renamed.copy(isBusy = true).isChanged)
    }
}
