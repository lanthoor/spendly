package dev.lanthoor.spendly

import android.os.StrictMode

/**
 * In a debug build, writes slow work on the main thread and leaked resources to the log, without
 * stopping the app. It stands apart from the application class so that a release build drops it.
 */
internal fun reportStrictModeViolations(debugBuild: Boolean) {
    if (!debugBuild) return
    StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
    StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectAll().penaltyLog().build())
}
