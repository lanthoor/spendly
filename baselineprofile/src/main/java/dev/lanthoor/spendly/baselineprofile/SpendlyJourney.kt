package dev.lanthoor.spendly.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

const val PACKAGE = "dev.lanthoor.spendly"

private const val WAIT_MILLIS = 15_000L

/** Starts the app, without the question about notifications in the way. */
fun MacrobenchmarkScope.startApp() {
    device.executeShellCommand("pm grant $PACKAGE android.permission.POST_NOTIFICATIONS")
    startActivityAndWait()
}

/** What most visits do: look through the main screens and start adding something. */
fun MacrobenchmarkScope.lookAround() {
    check(device.wait(Until.hasObject(By.desc("Settings")), WAIT_MILLIS)) { "The Dashboard did not appear" }
    listOf("Transactions", "Analytics", "Settings", "Dashboard").forEach { tap(it) }
    tap("Add a transaction")
    device.wait(Until.hasObject(By.desc("Close")), WAIT_MILLIS)
    device.pressBack()
    device.waitForIdle()
}

private fun MacrobenchmarkScope.tap(description: String) {
    val found = device.wait(Until.findObject(By.desc(description)), WAIT_MILLIS)
    checkNotNull(found) { "Nothing called $description" }.click()
    device.waitForIdle()
}
