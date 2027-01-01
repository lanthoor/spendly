package dev.lanthoor.spendly.ui.screens.categories

import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.components.SavedSheet
import dev.lanthoor.spendly.ui.components.keep
import dev.lanthoor.spendly.ui.components.kept

internal const val MAX_CATEGORY_NAME_LENGTH = 30

/** The colours to choose from. */
internal val CATEGORY_COLORS: List<Int> =
    listOf(0xFF2E3A87, 0xFF23698F, 0xFF2F7345, 0xFF8A6208, 0xFFB4472F, 0xFF8A4A86).map { it.toInt() }

/** A category being added, or [original] being changed. */
data class CategoryForm(
    val original: Category? = null,
    val name: String = original?.name.orEmpty(),
    val icon: String = original?.icon ?: CATEGORY_ICONS.first().key,
    val color: Int = original?.color ?: CATEGORY_COLORS.first(),
    val isNameTaken: Boolean = false,
    val isBusy: Boolean = false
) {
    val canSave: Boolean get() = name.isNotBlank() && !isNameTaken && !isBusy

    /** True when closing now would lose something. Not while saving, which carries on either way. */
    val isChanged: Boolean
        get() {
            val start = CategoryForm(original)
            return !isBusy && (name.trim() != start.name.trim() || icon != start.icon || color != start.color)
        }

    /** Keeps the open sheet in [state]: which category, and the fields that were changed. */
    fun keepIn(state: SavedStateHandle) {
        val start = CategoryForm(original)
        state[KEY_OPEN] = true
        state[KEY_ID] = original?.id
        state.keep(KEY_NAME, name, start.name)
        state.keep(KEY_ICON, icon, start.icon)
        state.keep(KEY_COLOR, color, start.color)
    }

    /** This form with the fields kept in [state] put back. */
    fun withKept(state: SavedStateHandle) = copy(
        name = state.kept(KEY_NAME, name),
        icon = state.kept(KEY_ICON, icon),
        color = state.kept(KEY_COLOR, color)
    )

    /** The category to save. A new one goes after [lastSortOrder]. */
    fun toCategory(lastSortOrder: Int): Category {
        val base = original ?: Category(
            name = "",
            icon = icon,
            color = color,
            isCustom = true,
            sortOrder = lastSortOrder + 1
        )
        return base.copy(name = name.trim(), icon = icon, color = color)
    }
}

private const val KEY_NAME = "category.name"
private const val KEY_ICON = "category.icon"
private const val KEY_COLOR = "category.color"
private const val KEY_OPEN = "category.open"
private const val KEY_ID = "category.id"
internal val CATEGORY_SHEET = SavedSheet(KEY_OPEN, KEY_ID, listOf(KEY_NAME, KEY_ICON, KEY_COLOR))

/** A category with how much is recorded in it. */
data class CategorySummary(
    val category: Category,
    val transactionCount: Int = 0,
    val recurringCount: Int = 0,
    val budgetCount: Int = 0
)
