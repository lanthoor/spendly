package dev.lanthoor.spendly.ui.screens.categories

import androidx.annotation.StringRes
import dev.lanthoor.spendly.R

/** An icon to choose for a category: the [key] that is saved, and what a screen reader calls it. */
internal data class CategoryIcon(val key: String, @param:StringRes val label: Int)

internal val CATEGORY_ICONS = listOf(
    CategoryIcon("category", R.string.icon_tag),
    CategoryIcon("restaurant", R.string.icon_cutlery),
    CategoryIcon("coffee", R.string.icon_coffee),
    CategoryIcon("local_grocery_store", R.string.icon_bag),
    CategoryIcon("shopping_cart", R.string.icon_cart),
    CategoryIcon("card_giftcard", R.string.icon_gift),
    CategoryIcon("flight", R.string.icon_plane),
    CategoryIcon("car", R.string.icon_car),
    CategoryIcon("fuel", R.string.icon_fuel),
    CategoryIcon("home", R.string.icon_house),
    CategoryIcon("lightbulb", R.string.icon_bulb),
    CategoryIcon("build", R.string.icon_wrench),
    CategoryIcon("phone", R.string.icon_phone),
    CategoryIcon("movie", R.string.icon_film),
    CategoryIcon("game", R.string.icon_game),
    CategoryIcon("local_hospital", R.string.icon_first_aid),
    CategoryIcon("fitness", R.string.icon_dumbbell),
    CategoryIcon("heart", R.string.icon_heart),
    CategoryIcon("child", R.string.icon_baby),
    CategoryIcon("pets", R.string.icon_paw),
    CategoryIcon("school", R.string.icon_cap),
    CategoryIcon("briefcase", R.string.icon_briefcase),
    CategoryIcon("trending_up", R.string.icon_trend),
    CategoryIcon("bank", R.string.icon_bank)
)
