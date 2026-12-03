package com.vendofacil.app.data.repo

import androidx.room.withTransaction
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.local.SettingsEntity
import com.vendofacil.app.data.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Preferencias (RF-CFG): se aplican al instante y se sincronizan (RF-CFG-04/06). */
class SettingsRepository(private val db: AppDatabase, private val sync: SyncScheduler) {
    fun observe(): Flow<SettingsEntity> = db.settings().observe().map { it ?: SettingsEntity() }

    suspend fun current(): SettingsEntity = db.settings().get() ?: SettingsEntity()

    suspend fun update(transform: (SettingsEntity) -> SettingsEntity) {
        db.withTransaction {
            val before = db.settings().get() ?: SettingsEntity()
            val after = transform(before)
            if (after == before) return@withTransaction
            db.settings().upsert(after)
            // tutorialSeen es solo local: no viaja a la nube.
            if (after.copy(tutorialSeen = before.tutorialSeen) != before) db.outbox().enqueue(Entities.SETTINGS, Entities.SINGLETON_ID)
        }
        sync.requestSoon()
    }
}
