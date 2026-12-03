package com.vendofacil.app.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vendofacil.app.data.remote.NetworkException
import com.vendofacil.app.data.remote.SessionExpiredException
import com.vendofacil.app.data.repo.AuthRepository
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
    private val engine: SyncEngine by inject()
    private val auth: AuthRepository by inject()

    override suspend fun doWork(): Result {
        if (!auth.isSignedIn()) return Result.success()
        return try {
            val outcome = engine.syncNow()
            if (outcome.needsRetry && runAttemptCount < 10) Result.retry() else Result.success()
        } catch (e: SessionExpiredException) {
            auth.onSessionRevoked()           // RF-AUT-15
            Result.success()
        } catch (e: NetworkException) {
            if (runAttemptCount < 10) Result.retry() else Result.failure()   // RF-SYN-11
        } catch (e: Exception) {
            if (runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }
}
