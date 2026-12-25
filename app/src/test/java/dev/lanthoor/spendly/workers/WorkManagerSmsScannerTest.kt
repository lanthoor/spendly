// WorkManager keeps its constructor to itself, and a test needs a stand-in for it
@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER", "CANNOT_OVERRIDE_INVISIBLE_MEMBER")

package dev.lanthoor.spendly.workers

import android.app.PendingIntent
import androidx.lifecycle.LiveData
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.Operation
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkContinuation
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import androidx.work.WorkRequest
import com.google.common.util.concurrent.ListenableFuture
import dev.lanthoor.spendly.testing.unused
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkManagerSmsScannerTest {
    private var states = emptyList<WorkInfo.State>()
    private val enqueued = mutableListOf<Triple<String, ExistingWorkPolicy, Set<String>>>()
    private val asked = mutableListOf<String>()
    private val scanner = WorkManagerSmsScanner { FakeWorkManager() }

    private fun isScanning(vararg found: WorkInfo.State) = runBlocking {
        states = found.toList()
        scanner.isScanning.first()
    }

    @Test
    fun `a scan counts as running from the start until it ends`() {
        assertEquals(true, isScanning(WorkInfo.State.ENQUEUED))
        assertEquals(true, isScanning(WorkInfo.State.RUNNING))
        assertEquals(true, isScanning(WorkInfo.State.BLOCKED))
    }

    @Test
    fun `no scan, and one that ended in any way, leave the button free`() {
        assertEquals(false, isScanning())
        assertEquals(false, isScanning(WorkInfo.State.SUCCEEDED))
        assertEquals(false, isScanning(WorkInfo.State.FAILED))
        assertEquals(false, isScanning(WorkInfo.State.CANCELLED))
    }

    @Test
    fun `every start is the same unique work, which leaves a running scan alone`() {
        isScanning()
        scanner.start()
        scanner.start()

        val (name, policy, tags) = enqueued.first()
        assertEquals(listOf(name, name), enqueued.map { it.first })
        assertEquals(listOf(name), asked)
        assertEquals(ExistingWorkPolicy.KEEP, policy)
        assertEquals(true, HistoricalSmsScanWorker.WORK_TAG in tags)
    }

    private inner class FakeWorkManager : WorkManager() {
        override val configuration: Configuration get() = error("Not used")

        override fun enqueueUniqueWork(
            uniqueWorkName: String,
            existingWorkPolicy: ExistingWorkPolicy,
            request: List<OneTimeWorkRequest>
        ): Operation {
            enqueued += Triple(uniqueWorkName, existingWorkPolicy, request.single().tags)
            return unused()
        }

        override fun getWorkInfosForUniqueWorkFlow(uniqueWorkName: String): Flow<List<WorkInfo>> {
            asked += uniqueWorkName
            return flowOf(states.map { WorkInfo(UUID.randomUUID(), it, emptySet()) })
        }

        override fun enqueue(requests: List<WorkRequest>): Operation =
            error("Not used")
        override fun beginWith(work: List<OneTimeWorkRequest>): WorkContinuation =
            error("Not used")
        override fun beginUniqueWork(name: String, policy: ExistingWorkPolicy, work: List<OneTimeWorkRequest>): WorkContinuation =
            error("Not used")
        override fun enqueueUniquePeriodicWork(name: String, policy: ExistingPeriodicWorkPolicy, request: PeriodicWorkRequest): Operation =
            error("Not used")
        override fun cancelWorkById(id: UUID): Operation =
            error("Not used")
        override fun cancelAllWorkByTag(tag: String): Operation =
            error("Not used")
        override fun cancelUniqueWork(name: String): Operation =
            error("Not used")
        override fun cancelAllWork(): Operation =
            error("Not used")
        override fun createCancelPendingIntent(id: UUID): PendingIntent =
            error("Not used")
        override fun pruneWork(): Operation =
            error("Not used")
        override fun getLastCancelAllTimeMillisLiveData(): LiveData<Long> =
            error("Not used")
        override fun getLastCancelAllTimeMillis(): ListenableFuture<Long> =
            error("Not used")
        override fun getWorkInfoByIdLiveData(id: UUID): LiveData<WorkInfo?> =
            error("Not used")
        override fun getWorkInfoByIdFlow(id: UUID): Flow<WorkInfo?> =
            error("Not used")
        override fun getWorkInfoById(id: UUID): ListenableFuture<WorkInfo?> =
            error("Not used")
        override fun getWorkInfosByTagLiveData(tag: String): LiveData<List<WorkInfo>> =
            error("Not used")
        override fun getWorkInfosByTagFlow(tag: String): Flow<List<WorkInfo>> =
            error("Not used")
        override fun getWorkInfosByTag(tag: String): ListenableFuture<List<WorkInfo>> =
            error("Not used")
        override fun getWorkInfosForUniqueWorkLiveData(name: String): LiveData<List<WorkInfo>> =
            error("Not used")
        override fun getWorkInfosForUniqueWork(name: String): ListenableFuture<List<WorkInfo>> =
            error("Not used")
        override fun getWorkInfosLiveData(workQuery: WorkQuery): LiveData<List<WorkInfo>> =
            error("Not used")
        override fun getWorkInfosFlow(workQuery: WorkQuery): Flow<List<WorkInfo>> =
            error("Not used")
        override fun getWorkInfos(workQuery: WorkQuery): ListenableFuture<List<WorkInfo>> =
            error("Not used")
        override fun updateWork(request: WorkRequest): ListenableFuture<WorkManager.UpdateResult> =
            error("Not used")
    }
}
