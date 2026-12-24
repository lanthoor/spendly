package dev.lanthoor.spendly.ui.viewmodels

import android.app.UiModeManager
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "AppLookViewModel"

/** The longest the first frame waits for the saved look. */
internal const val MAX_LOOK_WAIT_MILLIS = 1_000L

/** How the whole app is drawn. The defaults are used when nothing is saved. */
data class AppLook(
    val theme: AppTheme = AppTheme.SYSTEM,
    val colorScheme: AppColorScheme = AppColorScheme.DEFAULT
)

/** Reads the saved look as soon as the app starts, so that the first frame can already have it. */
@HiltViewModel
class AppLookViewModel @Inject constructor(preferences: PreferencesRepository) : ViewModel() {
    private val _look = MutableStateFlow<AppLook?>(null)

    /** Null until the saved look is known. A slow or failed read gives the default look instead. */
    val look: StateFlow<AppLook?> = _look.asStateFlow()

    init {
        viewModelScope.launch {
            combine(preferences.getTheme(), preferences.getColorScheme(), ::AppLook)
                .catch { error ->
                    Log.e(TAG, "Couldn't read the saved look", error)
                    useDefaultIfUnknown()
                }
                .collect { _look.value = it }
        }
        viewModelScope.launch {
            delay(MAX_LOOK_WAIT_MILLIS)
            useDefaultIfUnknown()
        }
    }

    private fun useDefaultIfUnknown() {
        _look.compareAndSet(null, AppLook())
    }
}

/** What Android should use for the window it shows before the app has started. */
fun AppTheme.toNightMode(): Int = when (this) {
    AppTheme.LIGHT -> UiModeManager.MODE_NIGHT_NO
    AppTheme.DARK -> UiModeManager.MODE_NIGHT_YES
    // For a single app, this means the same as the phone
    AppTheme.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
}
