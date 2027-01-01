package dev.lanthoor.spendly.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Regular
import com.adamglin.phosphoricons.regular.Airplane
import com.adamglin.phosphoricons.regular.Baby
import com.adamglin.phosphoricons.regular.Bank
import com.adamglin.phosphoricons.regular.Barbell
import com.adamglin.phosphoricons.regular.Briefcase
import com.adamglin.phosphoricons.regular.Car
import com.adamglin.phosphoricons.regular.Coffee
import com.adamglin.phosphoricons.regular.CreditCard
import com.adamglin.phosphoricons.regular.CurrencyDollar
import com.adamglin.phosphoricons.regular.DeviceMobile
import com.adamglin.phosphoricons.regular.DotsThree
import com.adamglin.phosphoricons.regular.FilmSlate
import com.adamglin.phosphoricons.regular.FirstAid
import com.adamglin.phosphoricons.regular.ForkKnife
import com.adamglin.phosphoricons.regular.GameController
import com.adamglin.phosphoricons.regular.GasPump
import com.adamglin.phosphoricons.regular.Gift
import com.adamglin.phosphoricons.regular.GraduationCap
import com.adamglin.phosphoricons.regular.Heart
import com.adamglin.phosphoricons.regular.House
import com.adamglin.phosphoricons.regular.Laptop
import com.adamglin.phosphoricons.regular.Lightbulb
import com.adamglin.phosphoricons.regular.Money
import com.adamglin.phosphoricons.regular.PawPrint
import com.adamglin.phosphoricons.regular.Question
import com.adamglin.phosphoricons.regular.Receipt
import com.adamglin.phosphoricons.regular.ShoppingBag
import com.adamglin.phosphoricons.regular.ShoppingCart
import com.adamglin.phosphoricons.regular.Storefront
import com.adamglin.phosphoricons.regular.Tag
import com.adamglin.phosphoricons.regular.TrendUp
import com.adamglin.phosphoricons.regular.Wallet
import com.adamglin.phosphoricons.regular.Wrench

/**
 * Maps icon name strings to Phosphor Icon ImageVectors.
 * Used to resolve category icons stored as string names in the database.
 */
object IconMapper {
    private val icons: Map<String, ImageVector> = mapOf(
        // Food & Dining
        "restaurant" to PhosphorIcons.Regular.ForkKnife,

        // Travel
        "flight" to PhosphorIcons.Regular.Airplane,

        // Home/Rent
        "home" to PhosphorIcons.Regular.House,

        // Utilities
        "lightbulb" to PhosphorIcons.Regular.Lightbulb,

        // Services
        "build" to PhosphorIcons.Regular.Wrench,

        // Shopping
        "shopping_cart" to PhosphorIcons.Regular.ShoppingCart,

        // Entertainment
        "movie" to PhosphorIcons.Regular.FilmSlate,

        // Healthcare
        "local_hospital" to PhosphorIcons.Regular.FirstAid,

        // Gifts
        "card_giftcard" to PhosphorIcons.Regular.Gift,

        // Education
        "school" to PhosphorIcons.Regular.GraduationCap,

        // Investments
        "trending_up" to PhosphorIcons.Regular.TrendUp,

        // Groceries
        "local_grocery_store" to PhosphorIcons.Regular.ShoppingBag,

        // Others
        "more_horiz" to PhosphorIcons.Regular.DotsThree,

        // Others (default)
        "category" to PhosphorIcons.Regular.Tag,

        // Income/Money icon
        "attach_money" to PhosphorIcons.Regular.CurrencyDollar,

        // Income category icons
        "briefcase" to PhosphorIcons.Regular.Briefcase,
        "laptop" to PhosphorIcons.Regular.Laptop,
        "storefront" to PhosphorIcons.Regular.Storefront,
        "bank" to PhosphorIcons.Regular.Bank,
        "receipt" to PhosphorIcons.Regular.Receipt,
        "gift" to PhosphorIcons.Regular.Gift,

        // Account type icons
        "creditcard" to PhosphorIcons.Regular.CreditCard,
        "wallet" to PhosphorIcons.Regular.Wallet,
        "money" to PhosphorIcons.Regular.Money,
        "trendingup" to PhosphorIcons.Regular.TrendUp,

        // For the user's own categories
        "car" to PhosphorIcons.Regular.Car,
        "fuel" to PhosphorIcons.Regular.GasPump,
        "coffee" to PhosphorIcons.Regular.Coffee,
        "phone" to PhosphorIcons.Regular.DeviceMobile,
        "game" to PhosphorIcons.Regular.GameController,
        "fitness" to PhosphorIcons.Regular.Barbell,
        "heart" to PhosphorIcons.Regular.Heart,
        "child" to PhosphorIcons.Regular.Baby,
        "pets" to PhosphorIcons.Regular.PawPrint
    )

    @Composable
    fun getIcon(iconName: String): ImageVector = icons[iconName.lowercase()] ?: PhosphorIcons.Regular.Question
}
