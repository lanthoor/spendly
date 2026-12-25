package dev.lanthoor.spendly.workers

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.lanthoor.spendly.domain.repository.SmsScanner
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val UNIQUE_NAME = "historical_sms_scan"

/**
 * Runs the scan as one piece of unique work. [workManager] is asked for when needed; unit tests pass
 * their own, because the real one only works on a device.
 */
class WorkManagerSmsScanner(private val workManager: () -> WorkManager) : SmsScanner {

    @Inject
    constructor(@ApplicationContext context: Context) : this({ WorkManager.getInstance(context) })

    override val isScanning: Flow<Boolean>
        get() = workManager().getWorkInfosForUniqueWorkFlow(UNIQUE_NAME)
            .map { work -> work.any { !it.state.isFinished } }

    // KEEP leaves a scan that is waiting or running alone, and replaces one that has ended
    override fun start() {
        workManager().enqueueUniqueWork(
            UNIQUE_NAME,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<HistoricalSmsScanWorker>().addTag(HistoricalSmsScanWorker.WORK_TAG).build()
        )
    }
}
