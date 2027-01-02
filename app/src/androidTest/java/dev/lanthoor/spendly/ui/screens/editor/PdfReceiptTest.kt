package dev.lanthoor.spendly.ui.screens.editor

import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakeReceipts
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.utils.BudgetNotificationService
import dev.lanthoor.spendly.utils.ReceiptStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Test

/** Stays on the emulator: Robolectric cannot draw the pages of a PDF. */
class PdfReceiptTest : ScreenTest() {
    private val appScope = CoroutineScope(SupervisorJob())

    @After
    fun stop() = appScope.cancel()

    private fun openNew() {
        val receipts = FakeReceipts()
        val expenses = FakeExpenses()
        val viewModel = TransactionEditorViewModel(
            savedState = SavedStateHandle(),
            expenseRepository = expenses,
            incomeRepository = FakeIncomes(),
            receiptRepository = receipts,
            receiptStore = ReceiptStore(phone, receipts),
            budgetNotificationService = BudgetNotificationService(phone, FakeBudgets(), expenses, FakeIncomes(), FakeCategories()),
            appScope = appScope,
            categoryRepository = FakeCategories(),
            accountRepository = FakeAccounts(),
            budgetRepository = FakeBudgets()
        )
        show { AddTransactionScreen({}, viewModel) }
    }

    private fun twoPagePdf(file: File) = file.apply {
        val pdf = PdfDocument()
        repeat(2) { pdf.finishPage(pdf.startPage(PdfDocument.PageInfo.Builder(200, 300, it + 1).create())) }
        outputStream().use(pdf::writeTo)
        pdf.close()
    }

    @Test
    fun aChosenPdf_canBeReadPageByPageBeforeSaving() {
        phone.pickedFile = Uri.fromFile(twoPagePdf(File(folder.root, "two.pdf")))
        openNew()
        tap("6")
        tap(text(R.string.label_receipt))
        tap(text(R.string.choose_from_files))
        tap(plural(R.plurals.receipt_count, 1, 1))
        tap(text(R.string.cd_open_receipt, 1, 1))
        sees(text(R.string.label_page_of, 1, 2), text(R.string.cd_pdf_page, 1))
        button(text(R.string.cd_previous_page)).assertIsNotEnabled()

        tap(text(R.string.cd_next_page))
        sees(text(R.string.label_page_of, 2, 2), text(R.string.cd_pdf_page, 2))
        button(text(R.string.cd_next_page)).assertIsNotEnabled()
        tap(text(R.string.cd_close))

        doesNotSee(text(R.string.label_page_of, 2, 2))
        sees(text(R.string.header_add_receipt), "₹6")
    }
}
