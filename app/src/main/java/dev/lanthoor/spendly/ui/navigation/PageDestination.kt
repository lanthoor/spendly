package dev.lanthoor.spendly.ui.navigation

import androidx.annotation.DimenRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.lanthoor.spendly.R

/** A destination that is kept from stretching across a large screen, in the middle of it. */
internal inline fun <reified T : Any> NavGraphBuilder.page(
    @DimenRes width: Int = R.dimen.page_width,
    noinline content: @Composable (NavBackStackEntry) -> Unit
) = composable<T> { entry ->
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .widthIn(max = dimensionResource(width))
                .fillMaxSize(),
            propagateMinConstraints = true
        ) { content(entry) }
    }
}
