package dev.lanthoor.spendly.workers

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import dagger.hilt.android.AndroidEntryPoint
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.repository.ExportProgress
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val PROGRESS_ID = 3100

/**
 * Holds the app in the foreground while [BackupRunner] works, so that Android does not pause or
 * end it when someone switches to another app.
 */
@AndroidEntryPoint
class BackupService : Service() {
    @Inject
    lateinit var runner: BackupRunner

    private val scope = MainScope()
    private var waiting: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val title = if (runner.exportProgress.value != ExportProgress.Idle) {
            R.string.title_exporting_data
        } else {
            R.string.title_importing_data
        }
        try {
            ServiceCompat.startForeground(
                this,
                PROGRESS_ID,
                backupNotification(this, getString(title)).setOngoing(true).setProgress(0, 0, true).build(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } catch (e: Exception) {
            // The work goes on without it, for as long as Android lets the app run
            Log.w("BackupService", "Couldn't move to the foreground", e)
        }
        waiting?.cancel()
        waiting = scope.launch {
            runner.isRunning.first { !it }
            ServiceCompat.stopForeground(this@BackupService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }
        // A run that Android ended is not picked up again: the next start says it did not finish
        return START_NOT_STICKY
    }

    /** Android allows this kind of work a limited time each day. */
    override fun onTimeout(startId: Int, fgsType: Int) = stopSelf()

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
