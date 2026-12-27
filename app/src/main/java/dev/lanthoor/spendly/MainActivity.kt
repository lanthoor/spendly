package dev.lanthoor.spendly

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.lanthoor.spendly.domain.model.IntegrityVerdict
import dev.lanthoor.spendly.domain.repository.InitializationState
import dev.lanthoor.spendly.ui.HideFromRecentApps
import dev.lanthoor.spendly.ui.SpendlyWindow
import dev.lanthoor.spendly.ui.components.HiddenWhile
import dev.lanthoor.spendly.ui.components.LockScreen
import dev.lanthoor.spendly.ui.matchLaunchWindow
import dev.lanthoor.spendly.ui.navigation.SpendlyApp
import dev.lanthoor.spendly.ui.screens.IntegrityBlockScreen
import dev.lanthoor.spendly.ui.screens.SplashScreen
import dev.lanthoor.spendly.ui.screens.datamanagement.BackupDialogHost
import dev.lanthoor.spendly.ui.screens.datamanagement.DataManagementViewModel
import dev.lanthoor.spendly.ui.viewmodels.AppLockViewModel
import dev.lanthoor.spendly.ui.viewmodels.AppLookViewModel
import dev.lanthoor.spendly.ui.viewmodels.InitializationViewModel
import dev.lanthoor.spendly.ui.viewmodels.IntegrityViewModel
import dev.lanthoor.spendly.ui.viewmodels.OpenRequestViewModel
import dev.lanthoor.spendly.utils.BiometricAuthManager

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private val appLookViewModel: AppLookViewModel by viewModels()
    private val appLockViewModel: AppLockViewModel by viewModels()
    private val integrityViewModel: IntegrityViewModel by viewModels()
    private val initializationViewModel: InitializationViewModel by viewModels()
    private val backupViewModel: DataManagementViewModel by viewModels()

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
        appLookViewModel // Creating it starts reading the saved look while the rest is set up
        enableEdgeToEdge()
        viewModels<OpenRequestViewModel>().value.watch(intent, savedInstanceState, ::addOnNewIntentListener)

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
            val look by appLookViewModel.look.collectAsStateWithLifecycle()
            val integrityVerdict by integrityViewModel.verdict.collectAsStateWithLifecycle()
            val initializationState by initializationViewModel.initializationState.collectAsStateWithLifecycle()

            val hidesContent by appLockViewModel.hidesContent.collectAsStateWithLifecycle()
            HideFromRecentApps(hidesContent)
            SpendlyWindow(look, onTheme = ::matchLaunchWindow) {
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
                                    HiddenWhile(isLocked) { SpendlyApp() }

                                    // Popups are windows of their own, which would sit on top of the lock
                                    if (!isLocked) BackupDialogHost(backupViewModel)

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

    override fun onResume() {
        super.onResume()
        appLockViewModel.onForeground(System.currentTimeMillis())
    }

    override fun onPause() {
        super.onPause()
        appLockViewModel.onBackground(System.currentTimeMillis())
    }
}

