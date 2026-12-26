package dev.lanthoor.spendly.ui

import android.app.ActivityManager.TaskDescription
import android.app.UiModeManager
import android.content.Context
import android.graphics.Color.TRANSPARENT
import android.os.Build
import android.view.ViewTreeObserver
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
    SpendlyTheme(look.theme, look.colorScheme) {
        MatchBlankPicture(MaterialTheme.colorScheme.background)
        // With the phone on its side, the system's buttons and the camera are beside every screen
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            propagateMinConstraints = true
        ) { content() }
    }
}

/**
 * Keeps the app's content out of the picture that Android takes when someone leaves the app. It shows that
 * picture in recent apps, and again for a moment when they come back. Before Android 13 the only way also
 * blocks screenshots.
 */
@Composable
fun HideFromRecentApps(isHidden: Boolean) {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity, isHidden) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.setRecentsScreenshotEnabled(!isHidden)
        } else {
            activity.window.setFlags(if (isHidden) FLAG_SECURE else 0, FLAG_SECURE)
        }
        onDispose {}
    }
}

/** The colour of the page that recent apps show instead of a hidden app. Older versions use the launch theme's. */
@Composable
private fun MatchBlankPicture(background: Color) {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity, background) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.setTaskDescription(TaskDescription.Builder().setBackgroundColor(background.toArgb()).build())
        }
        onDispose {}
    }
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
        val style = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT) { isDark }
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
