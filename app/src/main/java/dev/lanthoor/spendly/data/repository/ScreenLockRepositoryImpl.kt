package dev.lanthoor.spendly.data.repository

import android.app.KeyguardManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.lanthoor.spendly.domain.repository.ScreenLockRepository
import javax.inject.Inject

class ScreenLockRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : ScreenLockRepository {
    /** If the phone can't say, it counts as protected, so that the app stays locked. */
    override fun hasScreenLock(): Boolean =
        (context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceSecure ?: true
}
