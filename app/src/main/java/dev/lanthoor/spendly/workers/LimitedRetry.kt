package dev.lanthoor.spendly.workers

import android.util.Log
import androidx.work.ListenableWorker.Result
import kotlin.coroutines.cancellation.CancellationException

/** How often a job is run before it gives up. With WorkManager's waiting times that is about 8 minutes. */
internal const val MAX_ATTEMPTS = 5

/**
 * Runs a job, asking for it to be run again while it fails, up to [MAX_ATTEMPTS] times in all.
 * A repeating job that has given up still runs at its next scheduled time.
 *
 * @param attempt how often the job has run before, as WorkManager counts it
 */
internal suspend fun retryingAFewTimes(
    attempt: Int,
    tag: String,
    problem: String,
    job: suspend () -> Result
): Result = try {
    job()
} catch (e: CancellationException) {
    throw e // The job was stopped, which is not a failure
} catch (e: Exception) {
    Log.e(tag, problem, e)
    if (attempt + 1 < MAX_ATTEMPTS) Result.retry() else Result.failure()
}
