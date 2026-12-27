package dev.lanthoor.spendly.ui.viewmodels

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.core.util.Consumer
import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.testing.afterRestart
import dev.lanthoor.spendly.ui.navigation.Screen
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OpenRequestViewModelTest {
    private val savedState = SavedStateHandle()
    private val viewModel = OpenRequestViewModel(savedState)
    private var later: Consumer<Intent>? = null

    private fun intent(open: String?, flags: Int = 0) = object : Intent() {
        override fun getStringExtra(name: String?) = open.takeIf { name == "navigate_to" }
        override fun getFlags() = flags
    }

    private fun watch(first: Intent, restored: Bundle? = null) = viewModel.watch(first, restored) { later = it }

    /** The screens shown from now on, as they are asked for. */
    private fun TestScope.shown(on: OpenRequestViewModel = viewModel): List<String> {
        val routes = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { on.open(routes::add) }
        return routes
    }

    @Test
    fun `a budget alert that opens the app is shown once the app is ready`() = runTest {
        watch(intent("budgets"))

        assertEquals(listOf(Screen.BudgetList.route), shown())
        assertEquals("nothing is left to show again", emptyList<String>(), shown())
    }

    @Test
    fun `each tap while the app is open is shown`() = runTest {
        watch(intent(null))
        val routes = shown()

        later?.accept(intent("budgets"))
        later?.accept(intent("budgets"))

        assertEquals(List(2) { Screen.BudgetList.route }, routes)
    }

    @Test
    fun `other ways of opening the app ask for nothing`() = runTest {
        watch(intent(null))
        later?.accept(intent("somewhere else"))
        later?.accept(intent("budgets", Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY))
        // Brought back by Android, the app still carries what first opened it
        watch(intent("budgets"), Bundle())

        assertEquals(emptyList<String>(), shown())
    }

    @Test
    fun `the app shows what is asked for while it is on screen`() = runTest {
        val routes = mutableListOf<String>()
        val recomposer = Recomposer(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler))
        val composition = Composition(NothingToDraw, recomposer)

        val show: (String) -> Unit = { routes.add(it) }
        // Drawn again, as when the theme changes
        repeat(2) { composition.setContent { OpenRequestedScreens(viewModel, show) } }
        watch(intent("budgets"))
        runCurrent()
        composition.dispose()
        later?.accept(intent("budgets"))
        runCurrent()

        assertEquals(listOf(Screen.BudgetList.route), routes)
    }

    private object NothingToDraw : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
    }

    @Test
    fun `a screen not yet shown is remembered if Android closes the app`() = runTest {
        watch(intent("budgets"))

        val restored = OpenRequestViewModel(savedState.afterRestart())

        assertEquals(listOf(Screen.BudgetList.route), shown(restored))
    }
}
