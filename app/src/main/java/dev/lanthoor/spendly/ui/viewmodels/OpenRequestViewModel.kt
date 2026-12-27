package dev.lanthoor.spendly.ui.viewmodels

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.core.util.Consumer
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.ui.navigation.Screen
import kotlinx.coroutines.flow.filterNotNull
import javax.inject.Inject

private const val EXTRA_OPEN = "navigate_to"
private const val OPEN_BUDGETS = "budgets"
private const val KEY_ROUTE = "route_to_open"

/**
 * The screen a tapped notification asks for, kept until the app can show it: it may still be starting,
 * or be locked.
 */
@HiltViewModel
class OpenRequestViewModel @Inject constructor(private val savedState: SavedStateHandle) : ViewModel() {

    /**
     * Takes note of what [first] asks for, and of what later ones ask for while the app is running.
     *
     * @param first what the app was opened with
     * @param restored what Android kept, when it is only bringing the app back
     */
    fun watch(first: Intent, restored: Bundle?, listen: (Consumer<Intent>) -> Unit) {
        if (restored == null) take(first)
        listen(Consumer(::take))
    }

    private fun take(intent: Intent) {
        // Opened again from the list of recent apps, Android repeats what the app was first opened with
        val isRepeat = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!isRepeat && intent.getStringExtra(EXTRA_OPEN) == OPEN_BUDGETS) {
            savedState[KEY_ROUTE] = Screen.BudgetList.route
        }
    }

    /** Passes each screen asked for to [show], once. */
    suspend fun open(show: (route: String) -> Unit) {
        savedState.getStateFlow<String?>(KEY_ROUTE, null).filterNotNull().collect { route ->
            savedState[KEY_ROUTE] = null
            show(route)
        }
    }
}

/** Passes the screens a notification asks for to [show], while this is part of the app. */
@Composable
@NonRestartableComposable
fun OpenRequestedScreens(requests: OpenRequestViewModel, show: (route: String) -> Unit) {
    LaunchedEffect(requests) { requests.open(show) }
}
