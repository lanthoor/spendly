package dev.lanthoor.spendly.ui.components

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.utils.BiometricAuthManager

/**
 * Covers the app until its owner unlocks it, asking for that at once. It has a window of its own, so that
 * it also covers sheets and popups that were open.
 */
@Composable
fun LockScreen(onAuthenticationSuccess: () -> Unit, biometricAuthManager: BiometricAuthManager) {
    val activity = LocalActivity.current as? FragmentActivity
    val unavailable = stringResource(R.string.msg_auth_not_available)
    var error by remember { mutableStateOf(if (activity == null) unavailable else null) }
    fun unlock() {
        val owner = activity ?: return
        error = null
        biometricAuthManager.authenticate(
            activity = owner,
            onSuccess = onAuthenticationSuccess,
            onError = { error = it },
            onCancelled = { error = null }
        )
    }
    LaunchedEffect(Unit) { unlock() }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        MatchDialogSystemBars()
        FullScreenMessage(
            icon = SpendlyIcons.Lock,
            title = stringResource(R.string.title_locked),
            message = stringResource(R.string.label_unlock_to_continue),
            buttonText = if (activity != null) stringResource(R.string.button_authenticate) else null,
            onClick = ::unlock,
            footnote = error
        )
    }
}
