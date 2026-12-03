package com.vendofacil.app.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

/** Sincronización en segundo plano con WorkManager (RF-SYN-02/03). */
class SyncScheduler(context: Context) {
    private val wm = WorkManager.getInstance(context)
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Tras cada cambio local; si ya hay una en curso, se encadena otra. */
    fun requestSoon(delaySeconds: Long = 3) {
        val req = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(online)
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        wm.enqueueUniqueWork(ONCE, ExistingWorkPolicy.APPEND_OR_REPLACE, req)
    }

    /** Respaldo periódico cada 15 minutos (el mínimo de Android). */
    fun ensurePeriodic() {
        val req = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(online).addTag(TAG).build()
        wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun cancelAll() {
        wm.cancelAllWorkByTag(TAG)
        wm.pruneWork()
    }

    val isRunning: Flow<Boolean> = wm.getWorkInfosByTagFlow(TAG).map { list -> list.any { it.state == WorkInfo.State.RUNNING } }

    companion object {
        const val TAG = "sync"
        const val ONCE = "sync-once"
        const val PERIODIC = "sync-periodic"
    }
}
