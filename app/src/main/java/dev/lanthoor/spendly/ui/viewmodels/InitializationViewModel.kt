package dev.lanthoor.spendly.ui.viewmodels

import dev.lanthoor.spendly.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.domain.repository.InitializationRepository
import dev.lanthoor.spendly.domain.repository.InitializationState
import dev.lanthoor.spendly.utils.LeftoverReceiptCleaner
import dev.lanthoor.spendly.domain.usecase.recurring.RecurringTransactionProcessor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for managing app initialization state.
 * Orchestrates the initialization flow and exposes state to the UI.
 *
 * Initialization starts automatically when the ViewModel is created.
 * After successful initialization, processes recurring transactions and removes leftover receipt
 * files in the background. Photos left in the cache are removed too, unless Android is bringing the app
 * back and a form may still need one.
 */
@HiltViewModel
class InitializationViewModel @Inject constructor(
    private val initializationRepository: InitializationRepository,
    private val recurringTransactionProcessor: RecurringTransactionProcessor,
    private val leftoverReceiptCleaner: LeftoverReceiptCleaner,
    savedState: SavedStateHandle,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    companion object {
        private const val TAG = "InitializationViewModel"
        private const val KEY_STARTED = "started"
    }

    private val _initializationState = MutableStateFlow<InitializationState>(InitializationState.Loading)

    /** Loading while the app starts, then Success or Error. */
    val initializationState: StateFlow<InitializationState> = _initializationState.asStateFlow()

    private val isBroughtBack = savedState.contains(KEY_STARTED)

    init {
        savedState[KEY_STARTED] = true
        start()
    }

    /** Starts again after a failure. Does nothing while a start is still running or has worked. */
    fun retry() {
        if (_initializationState.value is InitializationState.Error) start()
    }

    private fun start() {
        _initializationState.value = InitializationState.Loading
        viewModelScope.launch {
            initializationRepository.initialize().collect { state ->
                _initializationState.value = state
                if (state is InitializationState.Success) {
                    processRecurringTransactions()
                    removeLeftoverReceipts()
                }
            }
        }
    }

    /** Runs in the background too: whatever is left is tried again at the next start. */
    private fun removeLeftoverReceipts() {
        viewModelScope.launch(ioDispatcher) {
            try {
                leftoverReceiptCleaner.clean()
                if (!isBroughtBack) leftoverReceiptCleaner.removeCachedPhotos()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to remove leftover receipts", e)
            }
        }
    }

    /** Runs in the background: the app is usable without it, so a failure is only logged. */
    private fun processRecurringTransactions() {
        viewModelScope.launch(ioDispatcher) {
            try {
                recurringTransactionProcessor.processRecurringTransactions()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process recurring transactions during initialization", e)
            }
        }
    }
}
