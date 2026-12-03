package com.vendofacil.app.data.repo

import com.vendofacil.app.BuildConfig

import com.vendofacil.app.core.AccessLevel
import com.vendofacil.app.core.AccessPolicy
import com.vendofacil.app.core.AccessSnapshot
import com.vendofacil.app.data.local.AccessEntity
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.remote.AccessStatusDto
import com.vendofacil.app.data.remote.ApiException
import com.vendofacil.app.data.remote.SupabaseApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.time.OffsetDateTime

sealed interface VerifyOutcome {
    data object Ok : VerifyOutcome
    data class Error(val code: String?, val message: String) : VerifyOutcome
}

/** Estado de la suscripción visto por la app (RF-SUS-10..18). */
class AccessRepository(private val db: AppDatabase, private val api: SupabaseApi, private val json: Json) {
    fun observe(): Flow<AccessEntity?> = db.access().observe()

    private val minuteTicker: Flow<Long> = flow { while (true) { emit(System.currentTimeMillis()); delay(60_000) } }

    /** Se reevalúa cada minuto para que el vencimiento sin conexión se aplique solo. */
        fun observeLevel(): Flow<AccessLevel> = combine(observe(), minuteTicker) { a, now ->
        if (BuildConfig.DEV_UNLOCK) AccessLevel.FULL else AccessPolicy.level(a?.toSnapshot(), now)
    }

    private fun parse(s: String?) = s?.let { OffsetDateTime.parse(it).toInstant().toEpochMilli() }

    private fun AccessEntity.toSnapshot() = AccessSnapshot(state, isEntitled, entitledUntil, verifiedAt, offlineGraceDays)

    /** Consulta al servidor y guarda el último estado verificado. */
    suspend fun refresh(): AccessEntity {
        val dto = json.decodeFromJsonElement(AccessStatusDto.serializer(), api.rpc("get_access_status"))
        val entity = AccessEntity(
            state = dto.state, isEntitled = dto.isEntitled, expiresAt = parse(dto.expiresAt),
            entitledUntil = parse(dto.entitledUntil), autoRenewing = dto.autoRenewing,
            verifiedAt = parse(dto.serverTime) ?: System.currentTimeMillis(),
            offlineGraceDays = dto.offlineGraceDays, minAppVersionCode = dto.minAppVersionCode, maintenance = dto.maintenance,
        )
        db.access().upsert(entity)
        return entity
    }

    /** El servidor verifica la compra con Google y la confirma (RF-SUS-07/08). */
    suspend fun verify(purchaseToken: String, force: Boolean = false): VerifyOutcome = try {
        api.function("verify-purchase", buildJsonObject { put("purchaseToken", purchaseToken); put("force", force) })
        refresh()
        VerifyOutcome.Ok
    } catch (e: ApiException) {
        VerifyOutcome.Error(e.code, e.message ?: "Error")
    }
}
