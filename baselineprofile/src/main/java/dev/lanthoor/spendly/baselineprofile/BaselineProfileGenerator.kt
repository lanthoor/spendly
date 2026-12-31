package dev.lanthoor.spendly.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Writes the profile of what Android should compile ahead of time, into app/src/release/generated.
 * Run with `./gradlew :app:generateReleaseBaselineProfile` on a throwaway emulator.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    /** Start-up is listed on its own, so that its classes are packed together in the app. */
    @Test
    fun startUp() = rule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
        pressHome()
        startApp()
    }

    @Test
    fun mainScreens() = rule.collect(packageName = PACKAGE) {
        pressHome()
        startApp()
        lookAround()
    }
}
