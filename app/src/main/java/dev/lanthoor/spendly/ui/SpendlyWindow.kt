package dev.lanthoor.spendly.ui

import android.app.UiModeManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import dev.lanthoor.spendly.ui.theme.isDarkTheme
import dev.lanthoor.spendly.ui.viewmodels.AppLook
import dev.lanthoor.spendly.ui.viewmodels.toNightMode

/**
 * Shows [content] in the saved [look]. While that is null, nothing is drawn, so Android's launch window
 * stays up and no other look shows first. [onTheme] gets the theme at the start and when it changes.
 */
@Composable
fun SpendlyWindow(look: AppLook?, onTheme: (AppTheme) -> Unit, content: @Composable () -> Unit) {
    if (look == null) {
        HoldDrawing()
        return
    }
    LaunchedEffect(look.theme) { onTheme(look.theme) }
    MatchSystemBars(isDarkTheme(look.theme))
    SpendlyTheme(look.theme, look.colorScheme, content)
}

@Composable
private fun HoldDrawing() {
    val view = LocalView.current
    DisposableEffect(view) {
        val hold = ViewTreeObserver.OnPreDrawListener { false }
        view.viewTreeObserver.addOnPreDrawListener(hold)
        onDispose { view.viewTreeObserver.removeOnPreDrawListener(hold) }
    }
}

/** The theme can be set in the app, so the status bar icons follow it rather than the phone. */
@Composable
private fun MatchSystemBars(isDark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity
    DisposableEffect(activity, isDark) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark }
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose {}
    }
}

/** Android 12 and newer remember this, so the next launch window has the app's theme, not the phone's. */
fun Context.matchLaunchWindow(theme: AppTheme) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService(UiModeManager::class.java).setApplicationNightMode(theme.toNightMode())
    }
}
