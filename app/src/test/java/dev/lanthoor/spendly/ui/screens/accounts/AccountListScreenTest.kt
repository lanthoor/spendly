package dev.lanthoor.spendly.ui.screens.accounts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.SavedStateHandle
import androidx.test.espresso.Espresso
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.AccountType
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakeRecurring
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.recurring
import org.junit.Assert.assertEquals
import org.junit.Test

private const val SWIPE_PIXELS = 2_000f
private const val SWIPE_MILLIS = 100L

class AccountListScreenTest : ScreenTest() {
    private fun account(id: Long, name: String, type: AccountType) = Account(
        id = id, name = name, type = type, icon = "bank", color = ACCOUNT_COLORS[1], isCustom = true,
        sortOrder = id.toInt(), createdAt = 1, modifiedAt = 1
    )

    private val main = Account.PREDEFINED.single()
    private val card = account(2, "Travel card", AccountType.CARD)
    private val wallet = account(3, "Paytm", AccountType.WALLET)
    private val loan = account(4, "Car", AccountType.LOAN)
    private val accounts = FakeAccounts(main, card, wallet, loan)
    private var closed = 0

    private fun open(accounts: FakeAccounts = this.accounts) {
        val viewModel = AccountViewModel(
            SavedStateHandle(),
            accounts,
            FakeExpenses(expense(1, 10, accountId = 2), expense(2, 20, accountId = 2)),
            FakeIncomes(income(1, 30, accountId = 2)),
            FakeRecurring(recurring(1, accountId = 2), recurring(2, accountId = 3))
        )
        show { AccountListScreen({ closed++ }, viewModel) }
    }

    @Test
    fun accountsAreGroupedByType() {
        open()

        sees(text(R.string.account_group_bank), "My Account", plural(R.plurals.transaction_count, 0, 0), text(R.string.label_default))
        sees(text(R.string.account_group_card), "Travel card", plural(R.plurals.transaction_count, 3, 3))
        sees(text(R.string.account_group_wallet), text(R.string.account_group_loan))
        tap(text(R.string.cd_navigate_back))
        assertEquals(1, closed)
    }

    @Test
    fun anAccountCanBeAdded_withItsTypeAndColour() {
        open()
        tap(text(R.string.cd_add_account))
        button(text(R.string.button_enter_name)).assertIsNotEnabled()

        type(text(R.string.label_name), "Paytm")
        tap(text(R.string.account_type_bank))
        tap(text(R.string.account_type_cash))
        tap("Gold")
        button("Gold").assertIsSelected()
        tap(text(R.string.title_add_account))
        sees(text(R.string.error_account_name_taken))
        button(text(R.string.button_change_name)).assertIsNotEnabled()

        type(text(R.string.label_name), "Purse")
        tap(text(R.string.title_add_account))
        sees(text(R.string.msg_account_added), "Purse")
        val added = accounts.table.all.last()
        assertEquals(AccountType.CASH to ACCOUNT_COLORS[3], added.type to added.color)
    }

    @Test
    fun deletingAnAccount_movesWhatItHolds() {
        open()
        tap("Travel card")
        tap(text(R.string.cd_delete_account))
        sees(text(R.string.title_delete_named, "Travel card"))
        sees(
            plural(
                R.plurals.msg_account_transactions_and_recurring, 3, 3, plural(R.plurals.expense_count, 2, 2), 1
            )
        )

        tap(text(R.string.label_move_transactions_to))
        tap("Paytm")
        tap(text(R.string.button_delete))
        sees(text(R.string.msg_account_deleted))
        doesNotSee("Travel card")
        assertEquals(2L to 3L, accounts.deletedInto)
    }

    @Test
    fun theQuestionBeforeDeleting_fitsWhatTheAccountHolds() {
        open()
        tap("Paytm")
        tap(text(R.string.cd_delete_account))
        sees(plural(R.plurals.msg_account_recurring_only, 1, 1))
        tap(text(R.string.button_cancel))
        tap(text(R.string.button_cancel))

        tap("Car")
        tap(text(R.string.cd_delete_account))
        sees(text(R.string.msg_account_no_transactions))
    }

    @Test
    fun theDefaultAccount_canBeRenamedButNotDeleted() {
        open()
        tap("My Account")
        sees(text(R.string.title_edit_account))
        doesNotSee(text(R.string.cd_delete_account))
        type(text(R.string.label_name), "Savings")
        tap(text(R.string.button_save))
        sees(text(R.string.msg_account_updated), "Savings")
    }

    @Test
    fun aFailedChange_canBeTriedAgain() {
        open()
        tap("Car")
        type(text(R.string.label_name), "Bike")
        accounts.table.isBroken = true
        tap(text(R.string.button_save))
        sees(text(R.string.error_save_changes))
        accounts.table.isBroken = false
        tap(text(R.string.button_try_again))
        sees(text(R.string.msg_account_updated), "Bike")
    }

    @Test
    fun withoutAccounts_oneCanBeAdded() {
        open(FakeAccounts(*emptyArray()))
        sees(text(R.string.label_no_accounts_yet))
        tap(text(R.string.button_add_an_account))
        sees(text(R.string.title_add_account))
    }

    @Test
    fun aFailureToLoad_canBeTriedAgain() {
        accounts.table.isBroken = true
        open()
        sees(text(R.string.error_load_accounts))
        accounts.table.isBroken = false
        tap(text(R.string.button_try_again))
        sees("Travel card")
    }

    @Test
    fun aHalfFilledAccount_isNotDroppedByCancelBackOrASwipe() {
        open()
        tap(text(R.string.title_add_account))
        type(text(R.string.label_name), "Savings jar")

        tap(text(R.string.button_cancel))
        sees(text(R.string.title_confirm_discard))
        tap(text(R.string.button_keep_editing))

        Espresso.pressBack()
        sees(text(R.string.title_confirm_discard))
        tap(text(R.string.button_keep_editing))

        compose.onNodeWithText(text(R.string.label_colour)).performTouchInput {
            swipe(center, center + Offset(0f, SWIPE_PIXELS), SWIPE_MILLIS)
        }
        sees(text(R.string.title_confirm_discard))
        tap(text(R.string.button_keep_editing))
        sees("Savings jar")

        Espresso.pressBack()
        tap(text(R.string.button_discard))
        doesNotSee("Savings jar", text(R.string.label_colour))
    }

    @Test
    fun anUntouchedAccount_closesOnBackWithoutAsking() {
        open()
        tap("Paytm")
        sees(text(R.string.title_edit_account))
        Espresso.pressBack()
        doesNotSee(text(R.string.title_edit_account), text(R.string.title_confirm_discard))
    }
}
