package dev.lanthoor.spendly

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.lanthoor.spendly.domain.model.IntegrityVerdict
import dev.lanthoor.spendly.domain.repository.InitializationState
import dev.lanthoor.spendly.ui.components.LockScreen
import dev.lanthoor.spendly.ui.navigation.SpendlyApp
import dev.lanthoor.spendly.ui.screens.IntegrityBlockScreen
import dev.lanthoor.spendly.ui.screens.SplashScreen
import dev.lanthoor.spendly.ui.screens.settings.SettingsViewModel
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import dev.lanthoor.spendly.ui.theme.isDarkTheme
import dev.lanthoor.spendly.ui.viewmodels.AppLockViewModel
import dev.lanthoor.spendly.ui.viewmodels.InitializationViewModel
import dev.lanthoor.spendly.ui.viewmodels.IntegrityViewModel
import dev.lanthoor.spendly.utils.BiometricAuthManager

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val appLockViewModel: AppLockViewModel by viewModels()
    private val integrityViewModel: IntegrityViewModel by viewModels()
    private val initializationViewModel: InitializationViewModel by viewModels()

    // Notification permission launcher for Android 13+
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        // Permission result handled here
        // User can still use the app even if notification permission is denied
        // Notifications will just not be shown
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Request notification permission on Android 13+ (API 33+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val theme by settingsViewModel.theme.collectAsStateWithLifecycle()
            val colorScheme by settingsViewModel.colorScheme.collectAsStateWithLifecycle()
            val integrityVerdict by integrityViewModel.verdict.collectAsStateWithLifecycle()
            val initializationState by initializationViewModel.initializationState.collectAsStateWithLifecycle()

            val isDark = isDarkTheme(theme)
            LaunchedEffect(isDark) { matchSystemBars(isDark) }

            SpendlyTheme(theme, colorScheme) {
                when (integrityVerdict) {
                    is IntegrityVerdict.Red -> {
                        IntegrityBlockScreen(
                            reason = (integrityVerdict as IntegrityVerdict.Red).reason,
                            onRetry = { integrityViewModel.retry() }
                        )
                    }

                    else -> {
                        when (initializationState) {
                            is InitializationState.Success -> {
                                val isLocked by appLockViewModel.isLocked.collectAsStateWithLifecycle()

                                Box {
                                    SpendlyApp()

                                    if (isLocked) {
                                        LockScreen(
                                            onAuthenticationSuccess = { appLockViewModel.unlock() },
                                            biometricAuthManager = BiometricAuthManager(context = this@MainActivity)
                                        )
                                    }
                                }
                            }

                            else -> SplashScreen(initializationState, onRetry = initializationViewModel::retry)
                        }
                    }
                }
            }
        }
    }

    /** The theme can be set in the app, so the status bar icons follow it rather than the phone. */
    private fun matchSystemBars(isDark: Boolean) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    override fun onResume() {
        super.onResume()
        appLockViewModel.onForeground(System.currentTimeMillis())
    }

    override fun onPause() {
        super.onPause()
        appLockViewModel.onBackground(System.currentTimeMillis())
    }
}

