package dev.lanthoor.spendly.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.components.FullScreenMessage
import dev.lanthoor.spendly.ui.components.IconTile
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.domain.repository.InitializationState

/** Shown while the app prepares its data, and when that fails. */
@Composable
fun SplashScreen(state: InitializationState, onRetry: () -> Unit) {
    if (state is InitializationState.Error) {
        FullScreenMessage(
            icon = SpendlyIcons.Warning,
            title = stringResource(R.string.error_initialization_failed),
            message = stringResource(R.string.msg_initialization_failed),
            buttonText = stringResource(R.string.button_try_again),
            onClick = onRetry,
            isError = true
        )
    } else {
        Starting()
    }
}

@Composable
private fun Starting() {
    val scheme = MaterialTheme.colorScheme
    val loading = stringResource(R.string.label_loading)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconTile(SpendlyIcons.Wallet, size = 96.dp, tint = scheme.onPrimary, background = scheme.primary)
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineLarge,
            color = scheme.onBackground,
            modifier = Modifier.padding(top = 22.dp, bottom = 28.dp)
        )
        CircularProgressIndicator(Modifier.semantics { contentDescription = loading })
    }
}
