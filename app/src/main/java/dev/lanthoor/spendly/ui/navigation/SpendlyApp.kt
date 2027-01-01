package dev.lanthoor.spendly.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.lanthoor.spendly.ui.components.FloatingNavigationBar
import dev.lanthoor.spendly.ui.components.LocalToaster
import dev.lanthoor.spendly.ui.components.MainDestination
import dev.lanthoor.spendly.ui.components.ToastHost
import dev.lanthoor.spendly.ui.components.Toaster
import dev.lanthoor.spendly.ui.viewmodels.OpenRequestedScreens
import java.time.YearMonth

private val MainDestination.screen: Screen
    get() = when (this) {
        MainDestination.DASHBOARD -> Screen.Dashboard
        MainDestination.TRANSACTIONS -> Screen.AllTransactions
        MainDestination.ANALYTICS -> Screen.Analytics
        MainDestination.SETTINGS -> Screen.Settings
    }

private fun NavDestination.isEditor() =
    hasRoute(Screen.AddTransaction::class) || hasRoute(Screen.EditExpense::class) || hasRoute(Screen.EditIncome::class)

/** The screens, with the floating bar over the four main ones and messages above everything. */
@Composable
fun SpendlyApp(navController: NavHostController = rememberNavController()) {
    val entry by navController.currentBackStackEntryAsState()
    val current = MainDestination.entries.firstOrNull { entry?.destination?.hasRoute(it.screen::class) == true }
    val toaster = remember { Toaster() }
    // The floating bar, or the save button an editor keeps in its place
    val isBottomTaken = current != null || entry?.destination?.isEditor() == true
    val openAdd = { month: YearMonth? ->
        navController.navigate(Screen.AddTransaction.from(month)) { launchSingleTop = true }
    }

    // On top of what is open, so that Back returns to it and nothing typed there is lost
    OpenRequestedScreens(hiltViewModel()) { navController.navigate(it) { launchSingleTop = true } }

    CompositionLocalProvider(LocalToaster provides toaster) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            SpendlyNavHost(
                navController = navController,
                onAddTransaction = openAdd,
                modifier = Modifier.fillMaxSize()
            )
            if (current != null) {
                FloatingNavigationBar(
                    current = current,
                    onSelect = { navController.openMain(it.screen) },
                    onAdd = { openAdd(null) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
            ToastHost(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = if (isBottomTaken) 82.dp else 16.dp)
            )
        }
    }
}
