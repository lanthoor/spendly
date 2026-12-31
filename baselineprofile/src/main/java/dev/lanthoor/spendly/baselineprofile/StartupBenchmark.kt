package dev.lanthoor.spendly.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * How long a cold start takes to draw its first frame, with nothing compiled ahead and with the baseline
 * profile. It does not wait for the Dashboard: Google limits how often the integrity check of a release
 * build may be asked for, and ten starts in a row are more than it allows.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun withoutProfile() = startUp(CompilationMode.None())

    @Test
    fun withProfile() = startUp(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun startUp(mode: CompilationMode) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = 10,
        setupBlock = { pressHome() }
    ) {
        startApp()
    }
}
