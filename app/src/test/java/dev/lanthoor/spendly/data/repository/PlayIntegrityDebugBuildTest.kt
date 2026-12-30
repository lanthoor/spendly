package dev.lanthoor.spendly.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dagger.Lazy
import dev.lanthoor.spendly.BuildConfig
import dev.lanthoor.spendly.domain.model.IntegrityVerdict
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlayIntegrityDebugBuildTest {

    @Test
    fun aDebugBuild_passes_withoutAskingPlayOrTheServer() = runTest {
        assumeTrue(BuildConfig.DEBUG)
        val repository = PlayIntegrityRepositoryImpl(
            ApplicationProvider.getApplicationContext<Context>(),
            Lazy { error("The server is not to be asked") }
        )

        assertEquals(IntegrityVerdict.Green, repository.checkIntegrity())
    }
}
