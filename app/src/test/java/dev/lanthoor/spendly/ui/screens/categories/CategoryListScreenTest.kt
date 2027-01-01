package dev.lanthoor.spendly.ui.screens.categories

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakeRecurring
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.recurring
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryListScreenTest : ScreenTest() {
    private val pets = Category(200, "Pets", "pets", CATEGORY_COLORS[4], isCustom = true, sortOrder = 20)
    private val hobby = Category(201, "Hobby", "game", CATEGORY_COLORS[1], isCustom = true, sortOrder = 21)
    private val categories = FakeCategories().apply {
        table.add(pets)
        table.add(hobby)
    }
    private val savedState = SavedStateHandle()
    private var closed = 0

    private fun viewModel(state: SavedStateHandle = savedState) = CategoryViewModel(
        state,
        categories,
        FakeExpenses(expense(1, 10, categoryId = 200), expense(2, 20, categoryId = 200)),
        FakeIncomes(income(1, 30).copy(categoryId = 200)),
        FakeRecurring(recurring(1).copy(categoryId = 200)),
        FakeBudgets(Budget(1, 200, 50_000, 1, 2027), Budget(2, 200, 60_000, 2, 2027), Budget(3, 202, 10_000, 1, 2027))
    )

    private fun open(viewModel: CategoryViewModel = viewModel()) = show { CategoryListScreen({ closed++ }, viewModel) }

    @Test
    fun yourCategoriesAreListedApartFromTheBuiltInOnes() {
        open()

        sees(text(R.string.section_your_categories), "Pets", plural(R.plurals.transaction_count, 3, 3), "Hobby")
        sees(text(R.string.section_built_in_categories), "Food")
        tap(text(R.string.cd_navigate_back))
        assertEquals(1, closed)
    }

    @Test
    fun aCategoryCanBeAdded_withItsIconAndColour() {
        open()
        tap(text(R.string.cd_add_category))
        button(text(R.string.button_enter_name)).assertIsNotEnabled()

        type(text(R.string.label_name), "food")
        tap(text(R.string.icon_paw))
        button(text(R.string.icon_paw)).assertIsSelected()
        tap("Gold")
        tap(text(R.string.title_add_category))
        sees(text(R.string.error_category_name_taken))

        type(text(R.string.label_name), " Garden ")
        tap(text(R.string.title_add_category))
        sees(text(R.string.msg_category_added), "Garden")
        val added = categories.table.all.last()
        assertEquals(
            Category(added.id, "Garden", "pets", CATEGORY_COLORS[3], isCustom = true, sortOrder = 22),
            added
        )
    }

    @Test
    fun aCategoryCanBeRenamed_andKeepsItsOwnName() {
        open()
        tap("Pets")
        type(text(R.string.label_name), "pets")
        tap(text(R.string.button_save))

        sees(text(R.string.msg_category_updated), "pets")
        assertEquals(20, categories.table.all.first { it.id == 200L }.sortOrder)
    }

    @Test
    fun deletingACategory_saysWhatMoves_andCombinesItsBudgetsUnlessToldNotTo() {
        open()
        tap("Pets")
        tap(text(R.string.cd_delete_category))

        sees(text(R.string.title_delete_named, "Pets"))
        seesPart(plural(R.plurals.msg_category_transactions_move, 3, 3))
        seesPart(plural(R.plurals.msg_category_recurring_move, 1, 1))
        sees(plural(R.plurals.category_budget_months, 2, 2))
        tap(text(R.string.button_delete))
        sees(text(R.string.msg_category_deleted))
        assertEquals(Triple(200L, Category.OTHERS_CATEGORY_ID, true), categories.deleted)
    }

    @Test
    fun theBudgetsCanBeDeletedInstead() {
        open()
        tap("Pets")
        tap(text(R.string.cd_delete_category))
        tap(text(R.string.option_delete_budget))
        tap(text(R.string.button_delete))

        sees(text(R.string.msg_category_deleted))
        assertEquals(Triple(200L, Category.OTHERS_CATEGORY_ID, false), categories.deleted)
    }

    @Test
    fun anEmptyCategoryHasNoBudgetQuestion() {
        open()
        tap("Hobby")
        tap(text(R.string.cd_delete_category))

        sees(text(R.string.msg_account_no_transactions))
        doesNotSee(text(R.string.option_delete_budget))
    }

    @Test
    fun aCategoryWithOnlyABudgetDoesNotSayThatNothingChanges() {
        categories.table.add(Category(202, "Plants", "category", CATEGORY_COLORS[2], isCustom = true, sortOrder = 19))
        open()
        tap("Plants")
        tap(text(R.string.cd_delete_category))

        sees(text(R.string.msg_category_only_budget), plural(R.plurals.category_budget_months, 1, 1))
    }

    @Test
    fun theOpenSheetComesBackAfterAndroidClosesTheApp() {
        val first = viewModel()
        first.open(pets)
        first.update { it.copy(name = "Cats") }

        open(viewModel(savedState))

        sees(text(R.string.title_edit_category), "Cats")
    }

    @Test
    fun whatCannotBeReadIsSaid() {
        categories.table.isBroken = true
        open()

        sees(text(R.string.error_load_categories))
    }
}
