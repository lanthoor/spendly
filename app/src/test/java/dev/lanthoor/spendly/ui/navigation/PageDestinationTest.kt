package dev.lanthoor.spendly.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.navigation.createGraph
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.testing.ScreenTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config

class PageDestinationTest : ScreenTest() {
    @Test
    fun everyScreenHasADestination() {
        val controller = NavHostController(app)
        controller.navigatorProvider.addNavigator(ComposeNavigator())

        val graph = controller.createGraph(startDestination = Screen.Dashboard.route) {
            spendlyDestinations(controller) {}
        }

        val screens = listOf(
            Screen.Dashboard, Screen.AllTransactions, Screen.AddTransaction, Screen.EditExpense, Screen.EditIncome,
            Screen.Analytics, Screen.Settings, Screen.About, Screen.AccountList, Screen.BudgetList,
            Screen.RecurringTransactionList, Screen.DataManagement
        )
        assertEquals(screens.map { it.route }.toSet(), graph.map { it.route }.toSet())
    }

    @Test
    fun aDestination_isShownByTheApp() {
        var modifier by mutableStateOf<Modifier>(Modifier)
        show { SpendlyNavHost(rememberNavController(), {}, modifier, startDestination = Screen.About.route) }
        sees(text(R.string.title_about))

        modifier = Modifier.fillMaxSize()
        sees(text(R.string.title_about))
    }

    @Test
    fun theApp_canStartOnAnyScreen() {
        show { SpendlyNavHost(rememberNavController(), {}, startDestination = Screen.About.route) }
        sees(text(R.string.title_about))
    }

    private fun open() = show {
        NavHost(rememberNavController(), startDestination = "here") {
            page("here") { Box(Modifier.fillMaxSize().testTag("page")) }
        }
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun aLargeScreen_keepsThePageNarrowAndInTheMiddle() {
        open()
        compose.onNodeWithTag("page").assertWidthIsEqualTo(640.dp).assertLeftPositionInRootIsEqualTo(320.dp)
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp")
    fun aPhoneOnItsSide_usesItsWholeWidth() {
        open()
        compose.onNodeWithTag("page").assertWidthIsEqualTo(800.dp)
    }
}
