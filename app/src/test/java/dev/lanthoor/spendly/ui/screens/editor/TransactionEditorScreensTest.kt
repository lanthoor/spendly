package dev.lanthoor.spendly.ui.screens.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.espresso.Espresso
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.ui.format.formatDate
import dev.lanthoor.spendly.core.ui.format.formatLongDay
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Receipt
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakeReceipts
import dev.lanthoor.spendly.testing.NEW_ID
import dev.lanthoor.spendly.testing.RoomyStorage
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.testing.afterRestart
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.smsExpense
import dev.lanthoor.spendly.ui.components.HiddenWhile
import dev.lanthoor.spendly.utils.BudgetNotificationService
import dev.lanthoor.spendly.utils.ReceiptStore
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

@Config(shadows = [RoomyStorage::class])
class TransactionEditorScreensTest : ScreenTest() {
    private val today = LocalDate.now()
    private val expenses = FakeExpenses(
        expense(1, 400).copy(description = "Swiggy"),
        smsExpense(2).copy(description = "Coffee"),
        expense(3, 90, categoryId = 2).copy(description = "Bus")
    )
    private val incomes = FakeIncomes(income(5, 9_000, categoryId = Category.PREDEFINED.first { it.name == "Refund" }.id))
    private val card = Account.PREDEFINED.single().copy(id = 2, name = "Travel card")
    private val accounts = FakeAccounts(Account.PREDEFINED.single(), card)
    private val receipts = FakeReceipts(
        Receipt(1, expenseId = 1, "receipts/bill.pdf", "PDF", 10, false),
        Receipt(2, expenseId = 1, "receipts/bill.jpg", "JPG", 10, false)
    )
    private val appScope = CoroutineScope(SupervisorJob())
    private var closed = 0

    @After
    fun stop() = appScope.cancel()

    private fun editor(
        vararg route: Pair<String, Any>,
        budgets: FakeBudgets = FakeBudgets(),
        saved: SavedStateHandle = SavedStateHandle(route.toMap())
    ) =
        TransactionEditorViewModel(
            savedState = saved,
            expenseRepository = expenses,
            incomeRepository = incomes,
            receiptRepository = receipts,
            receiptStore = ReceiptStore(phone, receipts),
            budgetNotificationService = BudgetNotificationService(phone, FakeBudgets(), expenses, incomes, FakeCategories()),
            appScope = appScope,
            categoryRepository = FakeCategories(),
            accountRepository = accounts,
            budgetRepository = budgets
        )

    // They load off the main thread and move things about, so a tap before they arrive can miss
    private fun waitForCategories() = sees("Travel")

    private fun openNew(budgets: FakeBudgets = FakeBudgets()) {
        val viewModel = editor(budgets = budgets)
        show { AddTransactionScreen({ closed++ }, viewModel) }
        waitForCategories()
    }

    private fun openExpense(id: Long) {
        val viewModel = editor(TransactionEditorViewModel.ARG_EXPENSE_ID to id)
        show { EditTransactionScreen(TransactionType.EXPENSE, { closed++ }, viewModel) }
    }

    private fun openIncome() {
        val viewModel = editor(TransactionEditorViewModel.ARG_INCOME_ID to 5L)
        show { EditTransactionScreen(TransactionType.INCOME, { closed++ }, viewModel) }
    }

    private fun budget(rupees: Long) = FakeBudgets(Budget(1, 1, rupees * 100, today.monthValue, today.year))

    @Test
    fun aNewExpense_isTypedOnTheKeypadAndSaved() {
        openNew()
        button(text(R.string.button_enter_amount)).assertIsNotEnabled()
        listOf("1", "2", "0", "5").forEach(::tap)
        tap(text(R.string.cd_delete_digit))
        tap(text(R.string.cd_decimal_point))
        tap("5")
        sees("₹120.5")
        tap("Travel")
        button("Travel").assertIsSelected()
        tap("My Account")
        tap("Travel card")
        type(text(R.string.label_note), "Metro")
        assertFieldSpeaks(text(R.string.label_note), "Metro")
        tap(text(R.string.button_save_amount, "₹120.50"))

        sees(text(R.string.notification_expense_added))
        val saved = expenses.table.all.last()
        assertEquals(listOf(12_050L, 2L, 2L), listOf(saved.amount, saved.categoryId, saved.accountId))
        assertEquals("Metro", saved.description)
        assertEquals(1, closed)
    }

    @Test
    fun theTypedAmount_isSpokenOnlyAfterAPause() {
        openNew()
        sees("₹0")
        compose.mainClock.autoAdvance = false

        listOf("2", "5", "0").forEach { key ->
            button(key).performClick()
            compose.mainClock.advanceTimeBy(300)
        }
        compose.onNodeWithContentDescription("₹0").assertExists()
        compose.onNodeWithContentDescription("₹250").assertDoesNotExist()

        compose.mainClock.advanceTimeBy(1_100)
        compose.onNodeWithContentDescription("₹250").assertExists()
    }

    /** Add as it would be in this much room with text this large, whatever the test device is. */
    private fun openNewIn(width: Int, height: Int, fontScale: Float) {
        val viewModel = editor()
        show {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, height.dp)) then
                    DeviceConfigurationOverride.FontScale(fontScale)
            ) { AddTransactionScreen({ closed++ }, viewModel) }
        }
        waitForCategories()
    }

    @Test
    fun inSplitScreen_theHeaderGoesAcrossBothHalves() {
        openNewIn(width = 411, height = 390, fontScale = 1f)
        // Both halves of the screen are under the header, so it is wider than one of them
        val header = compose.onNodeWithText(text(R.string.label_received), useUnmergedTree = true).fetchSemanticsNode()
        assertTrue(header.positionInRoot.x > compose.onRoot().fetchSemanticsNode().size.width / 2)
        addAnExpense()
    }

    private fun addAnExpense() {
        tap("7")
        sees("₹7")
        tap("Travel")
        tap("My Account")
        tap("Travel card")
        type(text(R.string.label_note), "Metro")
        tap(text(R.string.button_save_amount, "₹7"))

        sees(text(R.string.notification_expense_added))
        val saved = expenses.table.all.last()
        assertEquals(listOf(700L, 2L, 2L), listOf(saved.amount, saved.categoryId, saved.accountId))
        assertEquals("Metro", saved.description)
    }

    @Test
    fun theCategoryAlreadyChosen_isNamedUnderTheAmount() {
        openNew()
        sees(text(R.string.hint_category, "Others"))
        tap("Food")
        sees(text(R.string.hint_category, "Food"))
    }

    @Test
    fun onItsSide_anExpenseCanBeAdded() {
        openNewIn(width = 640, height = 320, fontScale = 1f)
        addAnExpense()
    }

    @Test
    fun withVeryLargeTextOnASmallScreen_anExpenseCanBeAdded() {
        openNewIn(width = 320, height = 520, fontScale = 2f)
        addAnExpense()
    }

    @Test
    fun aNewExpense_canBeForAnotherDay() {
        openNew()
        val day = today.minusMonths(1).withDayOfMonth(9)
        tap(text(R.string.label_today))
        tap(text(R.string.cd_previous_month))
        tap(formatLongDay(day))
        tap(text(R.string.button_ok))
        tap("7")
        tap(text(R.string.button_save_amount, "₹7"))
        sees(text(R.string.notification_expense_added))
        assertEquals(day, expenses.table.all.last().date.toLocalDate())
    }

    @Test
    fun income_hasItsOwnCategoriesAndNoReceipt() {
        openNew()
        sees(text(R.string.label_receipt), "Groceries")
        tap(text(R.string.label_received))
        doesNotSee(text(R.string.label_receipt), "Groceries")
        sees("Salary", "Others")
        tap("9")
        tap(text(R.string.button_save_amount, "₹9"))
        sees(text(R.string.notification_income_added))
        assertEquals(900L, incomes.table.all.last().amount)
    }

    @Test
    fun theHint_saysWhatIsLeftOfTheBudget() {
        openNew(budget(rupees = 1_000))
        tap("Food")
        sees(text(R.string.hint_budget_left, "₹590", "Food"))
        tap("Travel")
        doesNotSee(text(R.string.hint_budget_left, "₹590", "Food"))
    }

    @Test
    fun theHint_saysHowFarOverTheBudgetIs() {
        openNew(budget(rupees = 300))
        tap("Food")
        sees(text(R.string.hint_budget_over, "Food", "₹110"))
    }

    @Test
    fun aFailedSave_keepsTheScreenOpenAndCanBeTriedAgain() {
        openNew()
        tap("8")
        sees("Food")
        expenses.table.isBroken = true
        tap(text(R.string.button_save_amount, "₹8"))
        sees(text(R.string.error_save_changes))
        assertEquals(0, closed)
        expenses.table.isBroken = false
        tap(text(R.string.button_try_again))
        sees(text(R.string.notification_expense_added))
        assertEquals(1, closed)
        tap(text(R.string.cd_close))
        assertEquals(2, closed)
    }

    @Test
    fun aChosenReceipt_isAttachedOnceTheExpenseIsSaved() {
        phone.pickedFile = Uri.fromFile(receiptFile())
        openNew()
        tap(text(R.string.label_receipt))
        tap(text(R.string.choose_from_files))
        tap(plural(R.plurals.receipt_count, 1, 1))
        tap(text(R.string.button_remove_receipts))
        sees(plural(R.plurals.title_remove_chosen_receipts, 1, 1), plural(R.plurals.msg_remove_chosen_receipts, 1))
        tap(text(R.string.button_cancel))
        sees(text(R.string.cd_open_receipt, 1, 1))
        tap(text(R.string.button_remove_receipts))
        tap(text(R.string.button_remove))
        tap(text(R.string.label_receipt))
        tap(text(R.string.choose_from_files))
        sees(plural(R.plurals.receipt_count, 1, 1))

        tap("6")
        tap(text(R.string.button_save_amount, "₹6"))
        sees(text(R.string.notification_expense_added))
        val receipt = receipts.table.all.last()
        assertEquals(NEW_ID to "PDF", receipt.expenseId to receipt.fileType)
        assertTrue(File(phone.filesDir, receipt.filePath).exists())
    }

    @Test
    fun aReceiptThatCannotBeRead_doesNotLoseTheExpense() {
        phone.pickedFile = Uri.fromFile(File(folder.root, "gone.pdf"))
        openNew()
        tap(text(R.string.label_receipt))
        tap(text(R.string.choose_from_files))
        tap("6")
        tap(text(R.string.button_save_amount, "₹6"))
        sees(text(R.string.error_add_receipt))
        assertEquals(600L, expenses.table.all.last().amount)
        assertEquals(1, closed)
    }

    @Test
    fun withoutTheCameraPermission_itSaysHowToAllowIt() {
        openNew()
        tap(text(R.string.label_receipt))
        tap(text(R.string.take_photo))
        sees(text(R.string.error_camera_permission))
        assertEquals(listOf<Any?>(android.Manifest.permission.CAMERA), phone.asked)
    }

    @Test
    fun aSavedExpense_canBeChanged() {
        openExpense(1)
        sees(
            text(R.string.screen_edit_expense_title),
            text(R.string.label_pdf),
            text(R.string.cd_open_receipt, 2, 2)
        )
        type(text(R.string.label_amount_spent), "")
        sees(text(R.string.error_enter_amount))
        button(text(R.string.button_enter_amount)).assertIsNotEnabled()

        type(text(R.string.label_amount_spent), "450")
        type(text(R.string.label_note), "Swiggy dinner")
        assertFieldSpeaks(text(R.string.label_note), "Swiggy dinner")
        tap(text(R.string.label_category))
        tap("Groceries")
        tap(text(R.string.label_account))
        tap("Travel card")
        button(text(R.string.button_save_changes)).assertIsEnabled()
        tap(text(R.string.button_save_changes))

        sees(text(R.string.msg_expense_updated))
        val saved = expenses.table.all.first { it.id == 1L }
        assertEquals(listOf(45_000L, 12L, 2L), listOf(saved.amount, saved.categoryId, saved.accountId))
        assertEquals("Swiggy dinner", saved.description)
    }

    @Test
    fun theTimeOfAnExpense_canBeChanged() {
        openExpense(1)
        sees(formatDate(today))
        tap(text(R.string.label_time))
        sees(text(R.string.title_choose_time))
        tap("PM")
        tap(text(R.string.button_ok))
        sees("12:00 PM")
    }

    @Test
    fun anExpenseFromAnSms_showsTheMessage() {
        openExpense(2)
        sees(text(R.string.label_created_from_sms), "Rs.10 spent")
    }

    @Test
    fun deletingAnExpense_namesItsReceipts() {
        openExpense(1)
        tap(text(R.string.cd_delete_expense))
        sees(
            text(R.string.title_delete_expense),
            plural(R.plurals.msg_delete_with_receipts, 2, "Swiggy", "₹400", 2)
        )
        expenses.table.isBroken = true
        tap(text(R.string.button_delete))
        sees(text(R.string.error_delete_expense))
        expenses.table.isBroken = false
        tap(text(R.string.button_try_again))
        sees(text(R.string.msg_expense_deleted))
        assertEquals(listOf(2L, 3L), expenses.table.all.map { it.id })
        assertEquals(1, closed)
    }

    @Test
    fun receiptsOfASavedExpense_areAddedAndRemovedAtOnce() {
        openExpense(3)
        phone.pickedFile = Uri.fromFile(receiptFile())
        tap(text(R.string.button_add))
        tap(text(R.string.choose_from_files))
        sees(text(R.string.label_pdf))
        receipts.table.isBroken = true
        tap(text(R.string.cd_delete_receipt, 1, 1))
        tap(text(R.string.button_delete))
        sees(text(R.string.error_delete_receipt))
        receipts.table.isBroken = false
        tap(text(R.string.cd_delete_receipt, 1, 1))
        sees(text(R.string.title_delete_receipt), text(R.string.msg_delete_receipt, 1, 1))
        tap(text(R.string.button_cancel))
        sees(text(R.string.label_pdf))
        tap(text(R.string.cd_delete_receipt, 1, 1))
        tap(text(R.string.button_delete))
        doesNotSee(text(R.string.label_pdf))

        phone.pickedFile = Uri.fromFile(File(folder.root, "gone.pdf"))
        tap(text(R.string.button_add))
        tap(text(R.string.choose_from_files))
        sees(text(R.string.error_add_receipt))
    }

    @Test
    fun aWebpReceipt_isShownAsAPicture() {
        phone.pickedFile = Uri.fromFile(
            folder.newFile("bill.webp").apply {
                outputStream().use {
                    Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
                        .compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, it)
                }
            }
        )
        openExpense(3)
        tap(text(R.string.button_add))
        tap(text(R.string.choose_from_files))
        sees(text(R.string.cd_open_receipt, 1, 1))
        doesNotSee(text(R.string.label_pdf))
        val receipt = receipts.table.all.last()
        assertEquals("WEBP", receipt.fileType)
        assertNotNull(BitmapFactory.decodeFile(File(phone.filesDir, receipt.filePath).path))
    }

    @Test
    fun aRemovedCameraPhoto_isDeletedFromThePhone() {
        val photo = picture(File(phone.cacheDir, "receipt_removed_test.jpg"))
        phone.pickedFile = Uri.fromFile(photo)
        openNew()
        tap(text(R.string.label_receipt))
        tap(text(R.string.choose_from_files))
        tap(plural(R.plurals.receipt_count, 1, 1))
        tap(text(R.string.button_remove_receipts))
        tap(text(R.string.button_remove))

        compose.waitUntil(5_000) { !photo.exists() }
    }

    /** A photo as the camera leaves it: in the cache, waiting to be attached. */
    private fun cameraPhoto() = File(phone.cacheDir, "receipt_camera_test.jpg").apply {
        parentFile?.mkdirs()
        outputStream().use {
            Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it)
        }
        phone.pickedFile = Uri.fromFile(this)
    }

    private fun chooseReceipt() {
        tap(text(R.string.label_receipt))
        tap(text(R.string.choose_from_files))
    }

    @Test
    fun aCameraPhoto_isDeletedOnceItsExpenseIsSaved() {
        val photo = cameraPhoto()
        openNew()
        chooseReceipt()
        tap("6")
        tap(text(R.string.button_save_amount, "₹6"))
        sees(text(R.string.notification_expense_added))

        compose.waitUntil(5_000) { !photo.exists() }
        assertTrue(File(phone.filesDir, receipts.table.all.last().filePath).exists())
    }

    @Test
    fun aCameraPhoto_addedToASavedExpense_isDeletedOnceAttached() {
        val photo = cameraPhoto()
        openExpense(3)
        tap(text(R.string.button_add))
        tap(text(R.string.choose_from_files))
        sees(text(R.string.cd_open_receipt, 1, 1))

        compose.waitUntil(5_000) { !photo.exists() }
    }

    @Test
    fun aCameraPhotoThatCannotBeAttached_isNotLeftBehind() {
        val photo = cameraPhoto().apply { writeText("not a picture") }
        openExpense(3)
        tap(text(R.string.button_add))
        tap(text(R.string.choose_from_files))
        sees(text(R.string.error_add_receipt))

        compose.waitUntil(5_000) { !photo.exists() }
    }

    @Test
    fun aDiscardedExpense_takesItsCameraPhotoWithIt() {
        val photo = cameraPhoto()
        openNew()
        chooseReceipt()
        sees(plural(R.plurals.receipt_count, 1, 1))
        tap(text(R.string.cd_close))
        tap(text(R.string.button_keep_editing))
        assertTrue(photo.exists())

        tap(text(R.string.cd_close))
        tap(text(R.string.button_discard))

        assertEquals(1, closed)
        compose.waitUntil(5_000) { !photo.exists() }
    }

    @Test
    fun aCameraPhoto_isKeptWhileItsExpenseCannotBeSaved() {
        val photo = cameraPhoto()
        openNew()
        chooseReceipt()
        tap("6")
        expenses.table.isBroken = true
        tap(text(R.string.button_save_amount, "₹6"))
        sees(text(R.string.error_save_changes))

        assertTrue(photo.exists())
    }

    private fun picture(file: File) = file.apply {
        parentFile?.mkdirs()
        outputStream().use {
            Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun aSavedPicture_opensFullScreenAndZooms() {
        picture(File(phone.filesDir, "receipts/bill.jpg"))
        openExpense(1)
        type(text(R.string.label_note), "Dinner")
        tap(text(R.string.cd_open_receipt, 2, 2))
        sees(text(R.string.title_receipt_of, 2, 2), text(R.string.cd_receipt_image))

        tap(text(R.string.cd_zoom_in))
        tap(text(R.string.cd_zoom_out))
        sees(text(R.string.cd_zoom_in))
        tap(text(R.string.cd_close))

        doesNotSee(text(R.string.title_receipt_of, 2, 2))
        sees("Dinner")
    }

    @Test
    fun aMissingReceipt_saysSo() {
        openExpense(1)
        listOf(1, 2).forEach { number ->
            tap(text(R.string.cd_open_receipt, number, 2))
            sees(text(R.string.msg_receipt_unreadable))
            doesNotSee(text(R.string.cd_zoom_in))
            tap(text(R.string.cd_close))
            doesNotSee(text(R.string.msg_receipt_unreadable))
        }
    }

    @Test
    fun aDamagedSavedPdf_saysSo() {
        File(phone.filesDir, "receipts").mkdirs()
        File(phone.filesDir, "receipts/bill.pdf").writeText("%PDF-1.4")
        openExpense(1)
        tap(text(R.string.cd_open_receipt, 1, 2))
        sees(text(R.string.msg_receipt_unreadable))
    }

    @Test
    fun anOpenReceipt_isHiddenWithTheScreenAndComesBackAfter() {
        picture(File(phone.filesDir, "receipts/bill.jpg"))
        val isHidden = mutableStateOf(false)
        val viewModel = editor(TransactionEditorViewModel.ARG_EXPENSE_ID to 1L)
        show { HiddenWhile(isHidden.value) { EditTransactionScreen(TransactionType.EXPENSE, {}, viewModel) } }
        tap(text(R.string.cd_open_receipt, 2, 2))
        sees(text(R.string.title_receipt_of, 2, 2))

        compose.runOnIdle { isHidden.value = true }
        doesNotSee(text(R.string.title_receipt_of, 2, 2))
        compose.runOnIdle { isHidden.value = false }
        sees(text(R.string.title_receipt_of, 2, 2))
    }

    @Test
    fun aRefund_canBeLinkedToItsExpense() {
        openIncome()
        sees(text(R.string.screen_edit_income_title))
        tap(text(R.string.label_no_linked_expense))
        tap("Bus")
        sees(text(R.string.two_details, "Bus", "₹90"))
        tap(text(R.string.button_save_changes))
        sees(text(R.string.msg_income_updated))
        assertEquals(3L, incomes.table.all.single().linkedExpenseId)
    }

    @Test
    fun aRefundWithoutExpenses_canOnlyStayUnlinked() {
        expenses.table.all.forEach { expenses.table.remove(it.id) }
        openIncome()
        tap(text(R.string.label_no_linked_expense))
        sees(text(R.string.msg_no_expenses_available))
        tap(text(R.string.label_no_linked_expense))
        doesNotSee(text(R.string.msg_no_expenses_available))
    }

    @Test
    fun aNewRefund_canBeLinkedWhileItIsAdded() {
        openNew()
        tap(text(R.string.label_received))
        doesNotSee(text(R.string.label_refund_for))
        tap("Refund")
        tap(text(R.string.label_refund_for))
        tap("Bus")
        sees(text(R.string.label_refund_for_named, "Bus"))
        "90".forEach { tap(it.toString()) }
        tap(text(R.string.button_save_amount, "₹90"))
        compose.waitUntil { incomes.table.all.size == 2 }
        assertEquals(3L, incomes.table.all.last().linkedExpenseId)
    }

    @Test
    fun anExpense_showsWhatWasRefunded() {
        incomes.table.add(income(8, 40).copy(description = "Money back", linkedExpenseId = 3))
        incomes.table.add(income(9, 10).copy(description = "Cashback", linkedExpenseId = 3))
        openExpense(3)
        sees(text(R.string.header_refunded, "₹50"))
        sees("Money back", "Cashback")
        tap(text(R.string.cd_delete_expense))
        seesPart(plural(R.plurals.msg_delete_refunds_stay, 2, 2))
    }

    @Test
    fun deletingAnIncome_asksFirst() {
        openIncome()
        tap(text(R.string.cd_delete_income))
        sees(text(R.string.title_delete_income), text(R.string.msg_delete_transaction, "Income 5", "₹9,000"))
        tap(text(R.string.button_cancel))
        doesNotSee(text(R.string.title_delete_income))
        tap(text(R.string.cd_delete_income))
        tap(text(R.string.button_delete))
        sees(text(R.string.msg_income_deleted))
        assertTrue(incomes.table.all.isEmpty())
    }

    @Test
    fun anExpenseThatIsGone_canBeLookedForAgain() {
        openExpense(77)
        sees(text(R.string.error_open_expense))
        expenses.table.add(expense(77, 5))
        tap(text(R.string.button_try_again))
        sees(text(R.string.label_amount_spent))
        doesNotSee(text(R.string.error_open_expense))
    }

    private fun receiptFile() = File(folder.root, "bill.pdf").apply { writeText("%PDF-1.4\n%bill") }

    @Test
    fun leavingAHalfFilledExpense_asksFirst() {
        openNew()
        tap("8")
        Espresso.pressBack()
        sees(text(R.string.title_confirm_discard), text(R.string.msg_confirm_discard))
        tap(text(R.string.button_keep_editing))
        doesNotSee(text(R.string.title_confirm_discard))
        sees("₹8")

        tap(text(R.string.cd_close))
        sees(text(R.string.title_confirm_discard))
        assertEquals(0, closed)
        tap(text(R.string.button_discard))
        assertEquals(1, closed)
    }

    @Test
    fun anUntouchedNewExpense_closesWithoutAsking() {
        openNew()
        tap("8")
        tap(text(R.string.cd_delete_digit))
        tap(text(R.string.cd_close))
        assertEquals(1, closed)
        doesNotSee(text(R.string.title_confirm_discard))
    }

    @Test
    fun anEdit_asksOnlyWhileItDiffers() {
        openExpense(1)
        type(text(R.string.label_note), "Lunch")
        Espresso.pressBack()
        sees(text(R.string.title_confirm_discard))
        tap(text(R.string.button_keep_editing))

        type(text(R.string.label_note), "Swiggy")
        tap(text(R.string.cd_navigate_back))
        assertEquals(1, closed)
        doesNotSee(text(R.string.title_confirm_discard))
    }

    @Test
    fun aHalfFilledExpense_comesBackWithItsReceipt_afterAndroidClosedTheApp() {
        val saved = SavedStateHandle()
        val receipt = Uri.parse("content://files/receipt/1")
        val viewModel = editor(saved = saved)
        viewModel.update { it.copy(amount = "42", note = "Lunch") }
        viewModel.addReceipt(receipt)

        val restored = editor(saved = saved.afterRestart())

        assertEquals(viewModel.form.value, restored.form.value)
        assertEquals(listOf(receipt), restored.pendingReceipts.value)
        show { AddTransactionScreen({ closed++ }, restored) }
        sees("₹42", plural(R.plurals.receipt_count, 1, 1))
        tap(text(R.string.cd_close))
        sees(text(R.string.title_confirm_discard))
    }

    @Test
    fun anOpenDatePicker_staysOpenWhenThePhoneTurns() {
        val restoration = StateRestorationTester(compose)
        val viewModel = editor()
        show(setContent = restoration::setContent) { AddTransactionScreen({ closed++ }, viewModel) }
        waitForCategories()
        tap(text(R.string.label_today))
        tap(text(R.string.cd_previous_month))
        val day = today.minusMonths(1).withDayOfMonth(9)
        tap(formatLongDay(day))

        restoration.emulateSavedInstanceStateRestore()

        tap(text(R.string.button_ok))
        assertEquals(day, viewModel.form.value.date.toLocalDate())
    }
}
