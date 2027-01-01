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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.repository.InitializationState
import dev.lanthoor.spendly.ui.components.AppLogo
import dev.lanthoor.spendly.ui.components.FullScreenMessage
import dev.lanthoor.spendly.ui.components.SPOKEN_AFTER_MILLIS
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import kotlinx.coroutines.delay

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
    var isSlow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SPOKEN_AFTER_MILLIS)
        isSlow = true
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AppLogo(size = 120.dp)
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineLarge,
            color = scheme.onBackground,
            modifier = Modifier.padding(top = 22.dp, bottom = 28.dp)
        )
        CircularProgressIndicator(
            Modifier.semantics {
                contentDescription = loading
                if (isSlow) liveRegion = LiveRegionMode.Polite
            }
        )
    }
}
