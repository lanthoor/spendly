package dev.lanthoor.spendly.data.repository

import dev.lanthoor.spendly.data.local.dao.AccountDao
import dev.lanthoor.spendly.data.local.entities.AccountEntity
import dev.lanthoor.spendly.testing.unused
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AccountRepositoryImplTest {
    private val card = AccountEntity(
        id = 7, name = "Travel card", type = "CARD", icon = "creditcard", color = 0,
        isCustom = true, sortOrder = 0, createdAt = 1, modifiedAt = 1
    )
    private var found: AccountEntity? = card
    private val calls = mutableListOf<String>()
    private val repository = AccountRepositoryImpl(object : AccountDao by unused() {
        override fun getAccountById(accountId: Long) = flowOf(found)
        override suspend fun reassignExpensesToAccount(oldAccountId: Long, newAccountId: Long, timestamp: Long) {
            calls += "expenses $oldAccountId to $newAccountId"
        }
        override suspend fun reassignIncomesToAccount(oldAccountId: Long, newAccountId: Long, timestamp: Long) {
            calls += "income $oldAccountId to $newAccountId"
        }
        override suspend fun reassignRecurringToAccount(oldAccountId: Long, newAccountId: Long, timestamp: Long) {
            calls += "recurring $oldAccountId to $newAccountId"
        }
        override suspend fun delete(account: AccountEntity) {
            calls += "delete ${account.id}"
        }
        // The delegate would otherwise answer for it too
        override suspend fun moveEverythingAndDelete(accountId: Long, replacementAccountId: Long, timestamp: Long) =
            super.moveEverythingAndDelete(accountId, replacementAccountId, timestamp)
    })

    @Test
    fun `everything moves to the other account before the account is deleted`() = runTest {
        repository.deleteAccount(7, 2)
        assertEquals(listOf("expenses 7 to 2", "income 7 to 2", "recurring 7 to 2", "delete 7"), calls)
    }

    @Test
    fun `an account that is already gone is not deleted again`() = runTest {
        found = null
        repository.deleteAccount(7, 2)
        assertEquals(listOf("expenses 7 to 2", "income 7 to 2", "recurring 7 to 2"), calls)
    }

    @Test
    fun `the default account cannot be deleted`() {
        assertThrows(IllegalArgumentException::class.java) { runTest { repository.deleteAccount(1, 2) } }
        assertEquals(emptyList<String>(), calls)
    }
}
