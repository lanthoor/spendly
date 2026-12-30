package dev.lanthoor.spendly.ui.navigation

import androidx.annotation.DimenRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.lanthoor.spendly.R

/** A destination that is kept from stretching across a large screen, in the middle of it. */
internal fun NavGraphBuilder.page(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    @DimenRes width: Int = R.dimen.page_width,
    content: @Composable (NavBackStackEntry) -> Unit
) = composable(route, arguments) { entry ->
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .widthIn(max = dimensionResource(width))
                .fillMaxSize(),
            propagateMinConstraints = true
        ) { content(entry) }
    }
}
