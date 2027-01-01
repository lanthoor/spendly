package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.AccountType
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.theme.isDark
import dev.lanthoor.spendly.ui.theme.readableOn
import dev.lanthoor.spendly.ui.theme.tileOn

private const val TILE_CORNER = 0.3f
private const val TILE_ICON = 0.52f

/** Launchers show the middle 72 of an icon's 108 units, so the full image is 1.5 times the visible part. */
private const val ICON_BLEED = 1.5f

private enum class Tint(val light: Long, val dark: Long, val lightTile: Long) {
    RED(0xFFB4472F, 0xFFF3A08C, 0xFFFBE6E0),
    GREEN(0xFF2F7345, 0xFF84D29F, 0xFFDFF1E4),
    BLUE(0xFF23698F, 0xFF86C5E8, 0xFFDDEDF6),
    AMBER(0xFF8A6208, 0xFFE6BE58, 0xFFFAEFD0),
    PLUM(0xFF8A4A86, 0xFFDDA3DA, 0xFFF4E4F3)
}

/** The design's colours for built-in categories; the rest use the theme's main colour. */
private val categoryTints: Map<Long, Tint> = mapOf(
    1L to Tint.RED, // Food
    2L to Tint.BLUE, // Travel
    4L to Tint.AMBER, // Utilities
    5L to Tint.BLUE, // Services
    6L to Tint.PLUM, // Shopping
    7L to Tint.PLUM, // Media
    8L to Tint.RED, // Healthcare
    9L to Tint.PLUM, // Gifts
    10L to Tint.BLUE, // Education
    11L to Tint.GREEN, // Investments
    12L to Tint.GREEN, // Groceries
    101L to Tint.GREEN, // Salary
    102L to Tint.GREEN, // Freelance
    103L to Tint.BLUE, // Business
    106L to Tint.AMBER, // Interest
    108L to Tint.GREEN, // Refund
    109L to Tint.AMBER // Bonus
)

private val defaultCategoryColors = Category.PREDEFINED.associate { it.id to it.color }
private val defaultAccountColors = Account.PREDEFINED.associate { it.id to it.color }

/** The colour of a category's icon and bar: its own colour if it was changed, else the design's. */
@Composable
fun categoryColor(category: Category?): Color {
    val scheme = MaterialTheme.colorScheme
    if (category == null) return scheme.primary
    val isOwnColor = category.isCustom || defaultCategoryColors[category.id] != category.color
    if (isOwnColor) return Color(category.color).readableOn(scheme.surface)
    val tint = categoryTints[category.id] ?: return scheme.primary
    return Color(if (scheme.isDark) tint.dark else tint.light)
}

@Composable
private fun categoryTileColor(category: Category?): Color {
    val scheme = MaterialTheme.colorScheme
    if (category == null) return scheme.primaryContainer
    val isOwnColor = category.isCustom || defaultCategoryColors[category.id] != category.color
    val tint = categoryTints[category.id]
    return when {
        isOwnColor -> Color(category.color).tileOn(scheme.surface)
        tint == null -> scheme.primaryContainer
        scheme.isDark -> Color(tint.dark).tileOn(scheme.surface)
        else -> Color(tint.lightTile)
    }
}

@Composable
fun accountColor(account: Account): Color {
    val scheme = MaterialTheme.colorScheme
    return if (defaultAccountColors[account.id] == account.color) {
        scheme.primary
    } else {
        Color(account.color).readableOn(scheme.surface)
    }
}

/** A rounded square holding one icon. Decorative: the text beside it carries the meaning. */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = MaterialTheme.colorScheme.primary,
    background: Color = MaterialTheme.colorScheme.primaryContainer
) {
    Box(
        modifier = modifier
            .size(size)
            .background(background, RoundedCornerShape(size * TILE_CORNER)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * TILE_ICON)
        )
    }
}

/** The app icon as a launcher shows it. Decorative: screens show the app's name below it. */
@Composable
fun AppLogo(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * TILE_CORNER)),
        contentAlignment = Alignment.Center
    ) {
        val fullImage = Modifier.requiredSize(size * ICON_BLEED)
        Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, modifier = fullImage)
        Image(painterResource(R.drawable.logo_pig), contentDescription = null, modifier = fullImage)
    }
}

@Composable
fun CategoryTile(category: Category?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val background = categoryTileColor(category)
    IconTile(
        icon = IconMapper.getIcon(category?.icon ?: "category"),
        modifier = modifier,
        size = size,
        // The tile is tinted with the same colour, so it has to be readable on that, not on the screen
        tint = categoryColor(category).readableOn(background),
        background = background
    )
}

@Composable
fun AccountTile(account: Account, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val color = accountColor(account)
    val background = color.tileOn(MaterialTheme.colorScheme.surface)
    IconTile(
        icon = account.type.icon(),
        modifier = modifier,
        size = size,
        tint = color.readableOn(background),
        background = background
    )
}

fun AccountType.icon(): ImageVector = when (this) {
    AccountType.BANK -> SpendlyIcons.Bank
    AccountType.CARD -> SpendlyIcons.Card
    AccountType.WALLET -> SpendlyIcons.Wallet
    AccountType.CASH -> SpendlyIcons.Cash
    AccountType.LOAN -> SpendlyIcons.Loan
    AccountType.INVESTMENT -> SpendlyIcons.Investment
}
