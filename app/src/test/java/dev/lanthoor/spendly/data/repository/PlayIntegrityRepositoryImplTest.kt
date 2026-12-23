package dev.lanthoor.spendly.data.repository

import com.google.android.play.core.integrity.model.IntegrityErrorCode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayIntegrityRepositoryImplTest {

    @Test
    fun `failures to reach Google count as unreachable`() {
        listOf(
            IntegrityErrorCode.NETWORK_ERROR,
            IntegrityErrorCode.GOOGLE_SERVER_UNAVAILABLE,
            IntegrityErrorCode.CLIENT_TRANSIENT_ERROR
        ).forEach { errorCode ->
            assertTrue("Error $errorCode should not block", isIntegrityServiceUnreachable(errorCode))
        }
    }

    @Test
    fun `other exceptions are passed on unchanged`() {
        val exception = IllegalStateException("Integrity check failed")

        assertSame(exception, toIntegrityFailure(exception))
    }

    @Test
    fun `device and app problems still block`() {
        listOf(
            IntegrityErrorCode.API_NOT_AVAILABLE,
            IntegrityErrorCode.PLAY_STORE_NOT_FOUND,
            IntegrityErrorCode.PLAY_SERVICES_NOT_FOUND,
            IntegrityErrorCode.APP_NOT_INSTALLED,
            IntegrityErrorCode.APP_UID_MISMATCH,
            IntegrityErrorCode.CLOUD_PROJECT_NUMBER_IS_INVALID,
            IntegrityErrorCode.INTERNAL_ERROR
        ).forEach { errorCode ->
            assertFalse("Error $errorCode should block", isIntegrityServiceUnreachable(errorCode))
        }
    }
}
